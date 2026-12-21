package com.jnu.sam.app;

import com.jnu.sam.common.BizException;
import com.jnu.sam.common.ErrorCode;
import com.jnu.sam.common.TimeUtils;
import com.jnu.sam.domain.Alert;
import com.jnu.sam.domain.AlertStatus;
import com.jnu.sam.domain.AuditReport;
import com.jnu.sam.domain.AuditVerifyResult;
import com.jnu.sam.domain.BlockRecord;
import com.jnu.sam.domain.LogSnapshot;
import com.jnu.sam.domain.MonitorMetric;
import com.jnu.sam.domain.OperationLog;
import com.jnu.sam.domain.Permission;
import com.jnu.sam.domain.ServerNode;
import com.jnu.sam.domain.Severity;
import com.jnu.sam.domain.SysUser;
import com.jnu.sam.service.BlockService;
import com.jnu.sam.service.ReportService;
import com.jnu.sam.util.HashUtils;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Paths;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Web 演示入口。
 *
 * <p>使用 JDK 自带的 {@code com.sun.net.httpserver} 提供本地网页，复用实验六的
 * 全部 Service 与内存仓储，不引入任何第三方运行依赖。支持登录、节点注册、
 * 指标上报、日志基线/校验、告警处置、阻断和报表导出。</p>
 *
 * <p>启动：{@code java -cp build/classes com.jnu.sam.app.WebServer}，然后访问
 * {@code http://localhost:8080}。默认账号：admin / Admin@123、auditor / Audit@123。</p>
 */
public final class WebServer {

    private static final String DEMO_LOG =
            "Dec 07 09:01:22 web-01 sshd[1201]: Accepted password for deploy from 10.0.0.5\n"
            + "Dec 07 09:03:10 web-01 sshd[1215]: Accepted publickey for ops from 10.0.0.8\n"
            + "Dec 07 09:10:44 web-01 sudo: deploy : TTY=pts/0 ; PWD=/opt/app ; COMMAND=/bin/systemctl restart app";
    private static final String TAMPER_SUFFIX =
            "\nDec 07 03:14:07 web-01 sshd[1900]: Accepted password for root from 203.0.113.9";

    private final ApplicationContext context;
    private final HttpServer server;
    private final ExecutorService executor;
    private final Map<String, Session> sessions = new ConcurrentHashMap<String, Session>();

    public WebServer(ApplicationContext context, int port) throws IOException {
        this.context = context;
        this.server = HttpServer.create(new InetSocketAddress(port), 0);
        this.executor = Executors.newSingleThreadExecutor();
        this.server.setExecutor(this.executor);
        this.server.createContext("/", exchange -> handle(exchange));
    }

    public void start() {
        server.start();
    }

    public void stop() {
        server.stop(0);
        executor.shutdownNow();
    }

    public int getPort() {
        return server.getAddress().getPort();
    }

    public static void main(String[] args) throws Exception {
        int port = 8080;
        if (args.length > 0) {
            try {
                port = Integer.parseInt(args[0]);
            } catch (NumberFormatException e) {
                System.err.println("端口必须是数字，默认使用 8080");
                port = 8080;
            }
        }
        final WebServer web = new WebServer(ApplicationContext.bootstrap(), port);
        Runtime.getRuntime().addShutdownHook(new Thread(() -> web.stop()));
        web.start();
        System.out.println("============================================================");
        System.out.println("  Linux 服务器安全监控与审计平台 · Web 演示版已启动");
        System.out.println("  http://localhost:" + web.getPort());
        System.out.println("  管理员：admin / Admin@123    审计员：auditor / Audit@123");
        System.out.println("  按 Ctrl+C 停止服务");
        System.out.println("============================================================");
        new CountDownLatch(1).await();
    }

    // -------------------- HTTP 入口 --------------------

    private void handle(HttpExchange exchange) throws IOException {
        try {
            route(exchange);
        } catch (BizException e) {
            sendError(exchange, 400, e.getMessage());
        } catch (Exception e) {
            sendError(exchange, 500, "服务器内部错误：" + e.getMessage());
        } finally {
            exchange.close();
        }
    }

    private void route(HttpExchange exchange) throws IOException {
        String path = exchange.getRequestURI().getPath();
        String method = exchange.getRequestMethod();
        if ("/favicon.ico".equals(path)) {
            exchange.sendResponseHeaders(204, -1);
            return;
        }
        if ("/login".equals(path)) {
            if ("POST".equalsIgnoreCase(method)) {
                loginPost(exchange);
            } else {
                sendHtml(exchange, 200, loginPage(null));
            }
            return;
        }
        if ("/logout".equals(path)) {
            logout(exchange);
            return;
        }

        Session session = session(exchange);
        SysUser user = session == null ? null : sessionUser(session);
        if (user == null) {
            redirect(exchange, "/login");
            return;
        }

        if ("/".equals(path)) {
            redirect(exchange, "/dashboard");
            return;
        }
        if ("GET".equalsIgnoreCase(method)) {
            if ("/dashboard".equals(path)) {
                sendHtml(exchange, 200, layout(session, user, "安全运营看板", "dashboard", dashboardBody()));
            } else if ("/nodes".equals(path)) {
                sendHtml(exchange, 200, layout(session, user, "节点管理", "nodes", nodesBody()));
            } else if ("/logs".equals(path)) {
                sendHtml(exchange, 200, layout(session, user, "日志审计", "logs", logsBody()));
            } else if ("/alerts".equals(path)) {
                sendHtml(exchange, 200, layout(session, user, "告警中心", "alerts", alertsBody()));
            } else if ("/reports".equals(path)) {
                sendHtml(exchange, 200, layout(session, user, "审计报表", "reports", reportsBody(days(exchange))));
            } else if ("/reports/html".equals(path)) {
                reportHtml(exchange, days(exchange));
            } else if ("/reports/csv".equals(path)) {
                reportCsv(exchange, days(exchange));
            } else if ("/audit".equals(path)) {
                sendHtml(exchange, 200, layout(session, user, "操作日志", "audit", auditBody()));
            } else {
                sendError(exchange, 404, "页面不存在：" + path);
            }
            return;
        }

        if ("POST".equalsIgnoreCase(method)) {
            if ("/nodes/register".equals(path)) {
                registerServer(exchange, session, user);
            } else if ("/nodes/heartbeat".equals(path)) {
                heartbeat(exchange, session);
            } else if ("/nodes/upload".equals(path)) {
                uploadMetric(exchange, session);
            } else if ("/logs".equals(path)) {
                logsPost(exchange, session, user);
            } else if ("/alerts/ack".equals(path)) {
                ackAlert(exchange, session, user);
            } else if ("/alerts/resolve".equals(path)) {
                resolveAlert(exchange, session, user);
            } else if ("/alerts/block".equals(path)) {
                blockAlert(exchange, session, user);
            } else {
                sendError(exchange, 404, "页面不存在：" + path);
            }
            return;
        }

        sendError(exchange, 405, "不支持的请求方法：" + method);
    }

    // -------------------- 登录与会话 --------------------

    private void loginPost(HttpExchange exchange) throws IOException {
        Map<String, String> form = form(exchange);
        try {
            SysUser user = context.getAuthService().login(form.get("username"), form.get("password"), clientIp(exchange));
            String sid = UUID.randomUUID().toString();
            sessions.put(sid, new Session(user.getUsername()));
            exchange.getResponseHeaders().set("Set-Cookie", "SAM_SID=" + sid + "; Path=/; HttpOnly");
            redirect(exchange, "/dashboard");
        } catch (BizException e) {
            sendHtml(exchange, 200, loginPage(e.getMessage()));
        }
    }

    private void logout(HttpExchange exchange) throws IOException {
        Session session = session(exchange);
        if (session != null) {
            sessions.values().remove(session);
        }
        exchange.getResponseHeaders().set("Set-Cookie", "SAM_SID=; Path=/; Max-Age=0; HttpOnly");
        redirect(exchange, "/login");
    }

    private Session session(HttpExchange exchange) {
        String sid = cookie(exchange, "SAM_SID");
        return sid == null ? null : sessions.get(sid);
    }

    private SysUser sessionUser(Session session) {
        return context.getUsers().findByUsername(session.username).orElse(null);
    }

    private static final class Session {
        private final String username;
        private String flash;
        private boolean flashError;

        private Session(String username) {
            this.username = username;
        }
    }

    private void flash(Session session, String message, boolean error) {
        session.flash = message;
        session.flashError = error;
    }

    private String consumeFlash(Session session) {
        if (session.flash == null) {
            return "";
        }
        String cls = session.flashError ? "flash error" : "flash ok";
        String html = "<div class=\"" + cls + "\">" + esc(session.flash) + "</div>";
        session.flash = null;
        return html;
    }

    // -------------------- 页面：登录 --------------------

    private String loginPage(String error) {
        StringBuilder body = new StringBuilder();
        body.append("<div class=\"login-wrap\"><div class=\"login-card\">");
        body.append("<div class=\"login-logo\">SAM</div>");
        body.append("<h1>Linux 服务器安全监控与审计平台</h1>");
        body.append("<p class=\"muted\">Web 演示版 · 日志防篡改 · 告警闭环 · 审计报表</p>");
        if (error != null && !error.isEmpty()) {
            body.append("<div class=\"flash error\">").append(esc(error)).append("</div>");
        }
        body.append("<form method=\"post\" action=\"/login\">");
        body.append("<label>用户名<input name=\"username\" value=\"admin\" autocomplete=\"username\" autofocus></label>");
        body.append("<label>密码<input name=\"password\" type=\"password\" value=\"Admin@123\" autocomplete=\"current-password\"></label>");
        body.append("<button class=\"btn primary block\" type=\"submit\">登录系统</button>");
        body.append("</form>");
        body.append("<div class=\"login-hint\"><b>演示账号</b><br>管理员：<code>admin / Admin@123</code><br>审计员：<code>auditor / Audit@123</code></div>");
        body.append("<p class=\"muted small\">登录 → 菜单栏可切换「节点管理 / 日志审计 / 告警中心 / 报表 / 操作日志」。</p>");
        body.append("</div></div>");
        return "<!DOCTYPE html><html lang=\"zh-CN\"><head><meta charset=\"UTF-8\"><meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">"
                + "<title>登录 · Linux 安全监控与审计平台</title><style>" + CSS + "</style></head><body class=\"login-body\">"
                + body + "</body></html>";
    }

    // -------------------- 页面：看板 --------------------

    private String dashboardBody() {
        int servers = context.getMonitorService().listServers().size();
        int online = 0;
        for (ServerNode node : context.getMonitorService().listServers()) {
            if (node.isOnline()) {
                online++;
            }
        }
        int open = context.getAlertService().countOpen();
        int total = context.getAlertService().countAll();
        int blocked = context.getBlockService().countActive();
        int snapshots = context.getLogAuditService().countSnapshots();
        long ops = context.getOperationLogs().count();

        StringBuilder b = new StringBuilder();
        b.append("<div class=\"hero\"><div><h1>安全运营看板</h1><p>全局态势与演示入口：日志防篡改、告警处置、攻击源阻断、审计报表。</p></div>");
        b.append("<a class=\"btn ghost\" href=\"/dashboard\">刷新</a></div>");
        b.append("<div class=\"stats\">");
        stat(b, "监控节点", String.valueOf(servers), "在线 " + online + " / 未在线 " + (servers - online), "blue");
        stat(b, "未闭环告警", String.valueOf(open), "累计 " + total + " 条", open > 0 ? "warn" : "ok");
        stat(b, "当前阻断 IP", String.valueOf(blocked), "防火墙规则生效中", "red");
        stat(b, "日志快照", String.valueOf(snapshots), "哈希链校验", "violet");
        stat(b, "操作审计", String.valueOf(ops), "关键操作可追溯", "green");
        b.append("</div>");

        b.append("<div class=\"card guide\"><h2>演示路径（一步一步验证系统）</h2>");
        b.append("<ol class=\"steps\">");
        b.append("<li>在 <a href=\"/nodes\">节点管理</a> 注册被监控节点：例如 web-01 / 10.0.0.11 和 db-01 / 10.0.0.21。</li>");
        b.append("<li>在节点管理对 db-01 上报指标：CPU 默认填 93.6%，超过 85% 阈值 → 生成 HIGH 告警。</li>");
        b.append("<li>在 <a href=\"/logs\">日志审计</a> 为 web-01 的 /var/log/secure 建立基线；先直接校验，再勾选「模拟篡改」校验 → 生成 CRITICAL 的 TamperAlert。</li>");
        b.append("<li>在 <a href=\"/alerts\">告警中心</a> 查看告警、确认/解决告警、一键阻断来源 IP。</li>");
        b.append("<li>在 <a href=\"/reports\">审计报表</a> 查看统计、打开 HTML 报表、下载 CSV。</li>");
        b.append("</ol></div>");

        b.append("<div class=\"card\"><h2 style=\"margin-top:0\">最近告警</h2>");
        List<Alert> recent = context.getAlertService().listRecent(5);
        if (recent.isEmpty()) {
            b.append("<p class=\"muted\">暂无告警。完成「上报指标」或「篡改校验」后出现。</p>");
        } else {
            b.append("<div class=\"table-wrap\"><table class=\"table\"><thead><tr><th>编号</th><th>级别</th><th>类型</th><th>标题</th><th>节点</th><th>状态</th><th>时间</th></tr></thead><tbody>");
            for (Alert alert : recent) {
                b.append("<tr><td>").append(esc(alert.getId())).append("</td><td>")
                        .append(badge(alert.getSeverity().getLabel(), severityClass(alert.getSeverity())))
                        .append("</td><td>").append(esc(alert.getType().getLabel())).append("</td><td>")
                        .append(esc(alert.getTitle())).append("</td><td>").append(esc(nodeName(alert.getServerId())))
                        .append("</td><td>").append(badge(alert.getStatus().getLabel(), statusClass(alert.getStatus())))
                        .append("</td><td>").append(esc(TimeUtils.format(alert.getCreatedAt()))).append("</td></tr>");
            }
            b.append("</tbody></table></div>");
        }
        b.append("<p style=\"margin:12px 0 0\"><a href=\"/alerts\">进入告警中心 →</a></p></div>");
        return b.toString();
    }

    private void stat(StringBuilder b, String label, String value, String hint, String color) {
        b.append("<div class=\"stat\"><div class=\"stat-label\">").append(esc(label)).append("</div>")
                .append("<div class=\"stat-value ").append(color).append("\">").append(esc(value)).append("</div>")
                .append("<div class=\"stat-hint\">").append(esc(hint)).append("</div></div>");
    }

    // -------------------- 页面：节点管理 --------------------

    private String nodesBody() {
        List<ServerNode> nodes = context.getMonitorService().listServers();
        StringBuilder b = new StringBuilder();
        b.append("<div class=\"hero\"><div><h1>节点管理</h1><p>注册服务器节点、上报心跳与资源指标；指标超过规则阈值会自动生成告警。</p></div></div>");
        if (nodes.isEmpty()) {
            b.append("<div class=\"card\"><p class=\"muted\">还没有节点。先在下方注册 web-01 和 db-01。</p></div>");
        } else {
            b.append("<div class=\"card\"><h2 style=\"margin-top:0\">节点列表</h2><div class=\"table-wrap\"><table class=\"table\"><thead><tr>")
                    .append("<th>编号</th><th>主机名</th><th>IP</th><th>系统</th><th>状态</th><th>最近心跳</th><th>最近指标</th><th>Agent</th></tr></thead><tbody>");
            for (ServerNode node : nodes) {
                List<MonitorMetric> metrics = context.getMonitorService().recentMetrics(node.getId(), 1);
                String metricText = metrics.isEmpty() ? "—" : metrics.get(0).getUsageSummary();
                b.append("<tr><td>").append(esc(node.getId())).append("</td><td>").append(esc(node.getHostname()))
                        .append("</td><td>").append(esc(node.getIp())).append("</td><td>").append(esc(node.getOsVersion()))
                        .append("</td><td>").append(badge(node.getStatus().getLabel(), node.isOnline() ? "ok" : "warn"))
                        .append("</td><td>").append(node.getLastHeartbeatAt() == null ? "—" : esc(TimeUtils.format(node.getLastHeartbeatAt())))
                        .append("</td><td>").append(esc(metricText)).append("</td><td>").append(esc(node.getAgentVersion())).append("</td></tr>");
            }
            b.append("</tbody></table></div></div>");
        }

        b.append("<div class=\"grid2\">");
        b.append("<div class=\"card\"><h2 style=\"margin-top:0\">① 注册节点</h2>");
        b.append("<p class=\"note\">需要管理员权限（SERVER_MANAGE）。审计员提交会被服务层拒绝，可用来验证 RBAC。</p>");
        b.append("<form method=\"post\" action=\"/nodes/register\" class=\"form-grid\">");
        b.append("<label>主机名<input name=\"hostname\" value=\"web-01\" required></label>");
        b.append("<label>IP 地址<input name=\"ip\" value=\"10.0.0.11\" required></label>");
        b.append("<label>操作系统<input name=\"osVersion\" value=\"CentOS 7.9\" required></label>");
        b.append("<button class=\"btn primary\" type=\"submit\">注册节点</button></form></div>");

        b.append("<div class=\"card\"><h2 style=\"margin-top:0\">② 上报心跳</h2>");
        b.append("<form method=\"post\" action=\"/nodes/heartbeat\" class=\"form-grid\">");
        b.append("<label>节点").append(nodeSelect("serverId", nodes)).append("</label>");
        b.append("<label>Agent 版本<input name=\"agentVersion\" value=\"agent-1.2.0\"></label>");
        b.append("<button class=\"btn\" type=\"submit\">发送心跳</button></form>");
        b.append("<h2>③ 上报资源指标</h2>");
        b.append("<p class=\"note\">CPU 默认 93.6%，超过 85% 阈值会触发 HIGH 告警。</p>");
        b.append("<form method=\"post\" action=\"/nodes/upload\" class=\"form-grid\">");
        b.append("<label>节点").append(nodeSelect("serverId", nodes)).append("</label>");
        b.append("<label>CPU %<input name=\"cpu\" type=\"number\" step=\"0.1\" value=\"93.6\"></label>");
        b.append("<label>内存 %<input name=\"memory\" type=\"number\" step=\"0.1\" value=\"50\"></label>");
        b.append("<label>磁盘 %<input name=\"disk\" type=\"number\" step=\"0.1\" value=\"60\"></label>");
        b.append("<label>负载<input name=\"load\" type=\"number\" step=\"0.1\" value=\"1.0\"></label>");
        b.append("<label>入流量 Kbps<input name=\"netIn\" type=\"number\" step=\"1\" value=\"100\"></label>");
        b.append("<label>出流量 Kbps<input name=\"netOut\" type=\"number\" step=\"1\" value=\"100\"></label>");
        b.append("<button class=\"btn primary\" type=\"submit\">上报指标</button></form></div></div>");
        return b.toString();
    }

    private String nodeSelect(String name, List<ServerNode> nodes) {
        StringBuilder s = new StringBuilder("<select name=\"").append(name).append("\">");
        s.append("<option value=\"\">请选择节点</option>");
        for (ServerNode node : nodes) {
            s.append("<option value=\"").append(esc(node.getId())).append("\">")
                    .append(esc(node.getHostname() + " (" + node.getIp() + ")")).append("</option>");
        }
        return s.append("</select>").toString();
    }

    private void registerServer(HttpExchange exchange, Session session, SysUser user) throws IOException {
        Map<String, String> f = form(exchange);
        ServerNode node = context.getMonitorService().registerServer(user, f.get("hostname"), f.get("ip"), f.get("osVersion"));
        flash(session, "节点注册成功：" + node.getHostname() + "（" + node.getIp() + "）", false);
        redirect(exchange, "/nodes");
    }

    private void heartbeat(HttpExchange exchange, Session session) throws IOException {
        Map<String, String> f = form(exchange);
        ServerNode node = context.getMonitorService().heartbeat(f.get("serverId"), f.get("agentVersion"));
        flash(session, "心跳已更新：" + node.getHostname() + "，状态 " + node.getStatus().getLabel(), false);
        redirect(exchange, "/nodes");
    }

    private void uploadMetric(HttpExchange exchange, Session session) throws IOException {
        Map<String, String> f = form(exchange);
        double cpu = number(f.get("cpu"), "CPU 使用率");
        double memory = number(f.get("memory"), "内存使用率");
        double disk = number(f.get("disk"), "磁盘使用率");
        double load = number(f.get("load"), "系统负载");
        double netIn = number(f.get("netIn"), "入流量");
        double netOut = number(f.get("netOut"), "出流量");
        context.getMonitorService().upload(f.get("serverId"), cpu, memory, disk, load, netIn, netOut);
        flash(session, "指标已上报：CPU " + cpu + "% / 内存 " + memory + "% / 磁盘 " + disk + "%。请到告警中心查看是否生成告警。", false);
        redirect(exchange, "/nodes");
    }

    // -------------------- 页面：日志审计 --------------------

    private String logsBody() {
        List<ServerNode> nodes = context.getMonitorService().listServers();
        StringBuilder b = new StringBuilder();
        b.append("<div class=\"hero\"><div><h1>日志审计</h1><p>建立 SHA-256 基线 → 校验内容 → 模拟篡改 → 生成 TamperAlert。</p></div></div>");
        if (nodes.isEmpty()) {
            b.append("<div class=\"card\"><p class=\"muted\">请先到 <a href=\"/nodes\">节点管理</a> 注册节点，再建立日志基线。</p></div>");
            return b.toString();
        }
        b.append("<div class=\"card\"><h2 style=\"margin-top:0\">日志基线与校验</h2>");
        b.append("<p class=\"note\">同一节点/文件先点「建立基线」，再点「校验内容」。勾选「模拟篡改」会在末尾追加一条恶意登录记录，用于验证篡改检测。</p>");
        b.append("<form method=\"post\" action=\"/logs\">");
        b.append("<div class=\"form-grid\"><label>节点").append(nodeSelect("serverId", nodes)).append("</label>");
        b.append("<label>日志文件路径<input name=\"filePath\" value=\"/var/log/secure\" required></label></div>");
        b.append("<label>日志内容<textarea name=\"content\" rows=\"7\" spellcheck=\"false\">").append(esc(DEMO_LOG)).append("</textarea></label>");
        b.append("<label class=\"check\"><input type=\"checkbox\" name=\"tamper\" value=\"1\"> 模拟篡改：末尾追加一条 203.0.113.9 的 root 登录记录</label>");
        b.append("<div class=\"actions\"><button class=\"btn primary\" type=\"submit\" name=\"action\" value=\"baseline\">建立基线</button>");
        b.append("<button class=\"btn danger\" type=\"submit\" name=\"action\" value=\"verify\">校验内容</button></div>");
        b.append("</form></div>");

        List<LogSnapshot> snapshots = new ArrayList<LogSnapshot>(context.getLogAuditService().allSnapshots());
        Collections.sort(snapshots, new Comparator<LogSnapshot>() {
            @Override
            public int compare(LogSnapshot left, LogSnapshot right) {
                return right.getCapturedAt().compareTo(left.getCapturedAt());
            }
        });
        b.append("<div class=\"card\"><h2 style=\"margin-top:0\">快照与哈希链</h2>");
        if (snapshots.isEmpty()) {
            b.append("<p class=\"muted\">暂无快照。</p>");
        } else {
            b.append("<div class=\"table-wrap\"><table class=\"table\"><thead><tr><th>快照编号</th><th>节点</th><th>文件</th><th>类型</th><th>内容摘要</th><th>链哈希</th><th>采集时间</th></tr></thead><tbody>");
            int limit = Math.min(snapshots.size(), 30);
            for (int i = 0; i < limit; i++) {
                LogSnapshot snap = snapshots.get(i);
                b.append("<tr><td>").append(esc(snap.getId())).append("</td><td>").append(esc(nodeName(snap.getServerId())))
                        .append("</td><td>").append(esc(snap.getFilePath())).append("</td><td>")
                        .append(badge(snap.isBaseline() ? "基线" : "捕获", snap.isBaseline() ? "info" : "muted"))
                        .append("</td><td><code>").append(esc(HashUtils.shortHash(snap.getContentHash()))).append("</code></td><td><code>")
                        .append(esc(HashUtils.shortHash(snap.getChainHash()))).append("</code></td><td>")
                        .append(esc(TimeUtils.format(snap.getCapturedAt()))).append("</td></tr>");
            }
            b.append("</tbody></table></div>");
        }
        b.append("</div>");
        return b.toString();
    }

    private void logsPost(HttpExchange exchange, Session session, SysUser user) throws IOException {
        Map<String, String> f = form(exchange);
        String serverId = f.get("serverId");
        String filePath = f.get("filePath");
        String content = f.get("content");
        String action = f.get("action");
        if ("baseline".equals(action)) {
            LogSnapshot baseline = context.getLogAuditService().initBaseline(serverId, filePath, content, user);
            flash(session, "基线已建立：" + baseline.getId() + "，内容摘要 " + HashUtils.shortHash(baseline.getContentHash())
                    + "，链哈希 " + HashUtils.shortHash(baseline.getChainHash()), false);
        } else {
            if (f.containsKey("tamper")) {
                content = content + TAMPER_SUFFIX;
            }
            AuditVerifyResult result = context.getLogAuditService().verify(serverId, filePath, content);
            if (!result.isConsistent()) {
                flash(session, result.getMessage() + "；请到告警中心查看并阻断来源 IP。", true);
            } else if (!result.isChainValid()) {
                flash(session, result.getMessage(), true);
            } else {
                flash(session, "校验通过：日志内容与基线一致，哈希链完整。", false);
            }
        }
        redirect(exchange, "/logs");
    }

    // -------------------- 页面：告警中心 --------------------

    private String alertsBody() {
        List<Alert> alerts = context.getAlertService().listRecent(50);
        StringBuilder b = new StringBuilder();
        b.append("<div class=\"hero\"><div><h1>告警中心</h1><p>确认/解决告警，或按告警来源 IP 一键阻断；所有动作写入操作审计。</p></div></div>");
        b.append("<div class=\"card\"><h2 style=\"margin-top:0\">当前阻断（").append(context.getBlockService().countActive()).append("）</h2>");
        List<BlockRecord> blocks = context.getBlockService().activeBlocks();
        if (blocks.isEmpty()) {
            b.append("<p class=\"muted\">当前没有阻断记录。</p>");
        } else {
            b.append("<div class=\"table-wrap\"><table class=\"table\"><thead><tr><th>阻断记录</th><th>IP</th><th>原因</th><th>防火墙规则</th><th>操作人</th><th>到期时间</th></tr></thead><tbody>");
            for (BlockRecord block : blocks) {
                b.append("<tr><td>").append(esc(block.getId())).append("</td><td>").append(esc(block.getIp()))
                        .append("</td><td>").append(esc(block.getReason())).append("</td><td>").append(esc(block.getFirewallRuleId()))
                        .append("</td><td>").append(esc(block.getOperatorName())).append("</td><td>")
                        .append(block.getExpireAt() == null ? "永久" : esc(TimeUtils.format(block.getExpireAt()))).append("</td></tr>");
            }
            b.append("</tbody></table></div>");
        }
        b.append("</div>");

        b.append("<div class=\"card\"><h2 style=\"margin-top:0\">告警列表（最近 50 条）</h2>");
        if (alerts.isEmpty()) {
            b.append("<p class=\"muted\">暂无告警。</p>");
        } else {
            b.append("<div class=\"table-wrap\"><table class=\"table\"><thead><tr><th>编号</th><th>级别</th><th>类型</th><th>告警/详情</th><th>节点</th><th>来源 IP</th><th>状态</th><th>时间</th><th>操作</th></tr></thead><tbody>");
            for (Alert alert : alerts) {
                b.append("<tr><td>").append(esc(alert.getId())).append("</td><td>")
                        .append(badge(alert.getSeverity().getLabel(), severityClass(alert.getSeverity()))).append("</td><td>")
                        .append(esc(alert.getType().getLabel())).append("</td><td><b>").append(esc(alert.getTitle()))
                        .append("</b><details><summary>详情</summary><pre>").append(esc(alert.getDetail()))
                        .append("</pre></details></td><td>").append(esc(nodeName(alert.getServerId()))).append("</td><td>")
                        .append(esc(alert.getSourceIp() == null ? "—" : alert.getSourceIp())).append("</td><td>")
                        .append(badge(alert.getStatus().getLabel(), statusClass(alert.getStatus()))).append("</td><td>")
                        .append(esc(TimeUtils.format(alert.getCreatedAt()))).append("</td><td class=\"ops\">");
                if (alert.getStatus() == AlertStatus.OPEN) {
                    b.append("<form method=\"post\" action=\"/alerts/ack\"><input type=\"hidden\" name=\"alertId\" value=\"")
                            .append(esc(alert.getId())).append("\"><button class=\"btn tiny\" type=\"submit\">确认</button></form>");
                }
                if (!alert.getStatus().isFinal()) {
                    b.append("<form method=\"post\" action=\"/alerts/resolve\" class=\"resolve-form\"><input type=\"hidden\" name=\"alertId\" value=\"")
                            .append(esc(alert.getId())).append("\"><input name=\"note\" value=\"已处置\" aria-label=\"处置说明\">")
                            .append("<button class=\"btn tiny ok\" type=\"submit\">解决</button></form>");
                }
                if (alert.getSourceIp() != null && !alert.getSourceIp().isEmpty()) {
                    if (context.getBlockService().isBlocked(alert.getSourceIp())) {
                        b.append(badge("已阻断", "ok"));
                    } else {
                        b.append("<form method=\"post\" action=\"/alerts/block\"><input type=\"hidden\" name=\"alertId\" value=\"")
                                .append(esc(alert.getId())).append("\"><button class=\"btn tiny danger\" type=\"submit\">一键阻断</button></form>");
                    }
                }
                b.append("</td></tr>");
            }
            b.append("</tbody></table></div>");
        }
        b.append("</div>");
        return b.toString();
    }

    private void ackAlert(HttpExchange exchange, Session session, SysUser user) throws IOException {
        Map<String, String> f = form(exchange);
        Alert alert = context.getAlertService().acknowledge(f.get("alertId"), user);
        flash(session, "告警已确认：" + alert.getId(), false);
        redirect(exchange, "/alerts");
    }

    private void resolveAlert(HttpExchange exchange, Session session, SysUser user) throws IOException {
        Map<String, String> f = form(exchange);
        Alert alert = context.getAlertService().resolve(f.get("alertId"), user, f.get("note"));
        flash(session, "告警已解决：" + alert.getId(), false);
        redirect(exchange, "/alerts");
    }

    private void blockAlert(HttpExchange exchange, Session session, SysUser user) throws IOException {
        Map<String, String> f = form(exchange);
        BlockRecord block = context.getBlockService().blockAlertSource(f.get("alertId"), user);
        flash(session, "已阻断来源 IP：" + block.getIp() + "，防火墙规则 " + block.getFirewallRuleId(), false);
        redirect(exchange, "/alerts");
    }

    // -------------------- 页面：报表 --------------------

    private String reportsBody(int days) {
        AuditReport report = context.getReportService().generate(days);
        StringBuilder b = new StringBuilder();
        b.append("<div class=\"hero\"><div><h1>审计报表</h1><p>按周期聚合告警、日志快照、阻断与完整性，支持 HTML 预览和 CSV 下载。</p></div>");
        b.append("<a class=\"btn ghost\" href=\"/reports?days=").append(days).append("\">刷新</a></div>");
        b.append("<div class=\"stats\">");
        stat(b, "告警总数", String.valueOf(report.getTotalAlerts()), "未闭环 " + report.getOpenAlerts(), "warn");
        stat(b, "日志篡改告警", String.valueOf(report.getTamperAlerts()), "高危及以上 " + report.getCriticalAlerts(), "red");
        stat(b, "当前阻断 IP", String.valueOf(report.getBlockedIps()), "防火墙生效", "blue");
        stat(b, "日志完整性", String.format("%.1f%%", report.getIntegrityRate()), report.getSnapshotCount() + " 条快照 / 断裂 " + report.getChainBroken(), "ok");
        b.append("</div>");
        b.append("<div class=\"card\"><h2 style=\"margin-top:0\">报表概览（最近 ").append(days).append(" 天）</h2>");
        b.append("<p class=\"muted\">周期：").append(report.getPeriodStart()).append(" ~ ").append(report.getPeriodEnd())
                .append(" &nbsp;|&nbsp; 报表编号：").append(esc(report.getId())).append("</p>");
        b.append("<table class=\"kv\"><tr><th>告警总数</th><td>").append(report.getTotalAlerts()).append("</td><th>未闭环告警</th><td>").append(report.getOpenAlerts()).append("</td></tr>");
        b.append("<tr><th>日志篡改</th><td>").append(report.getTamperAlerts()).append("</td><th>高危及以上</th><td>").append(report.getCriticalAlerts()).append("</td></tr>");
        b.append("<tr><th>阻断 IP</th><td>").append(report.getBlockedIps()).append("</td><th>平均确认耗时</th><td>")
                .append(String.format("%.1f 分钟", report.getAvgAckMinutes())).append("</td></tr>");
        b.append("<tr><th>快照总数</th><td>").append(report.getSnapshotCount()).append("</td><th>哈希链断裂</th><td>").append(report.getChainBroken()).append("</td></tr></table>");
        b.append("<h3>告警级别分布</h3><p>");
        for (Severity severity : Severity.values()) {
            Integer count = report.getSeverityCounts().get(severity);
            b.append(badge(severity.getLabel() + " " + (count == null ? 0 : count), severityClass(severity))).append(" ");
        }
        b.append("</p><h3>告警最多的节点</h3>");
        if (report.getTopServers().isEmpty()) {
            b.append("<p class=\"muted\">本期无告警。</p>");
        } else {
            b.append("<p>");
            for (int i = 0; i < report.getTopServers().size(); i++) {
                if (i > 0) {
                    b.append("、");
                }
                b.append(esc(report.getTopServers().get(i)));
            }
            b.append("</p>");
        }
        b.append("<div class=\"actions\"><a class=\"btn primary\" href=\"/reports/html?days=").append(days)
                .append("\" target=\"_blank\">打开 HTML 报表</a>");
        b.append("<a class=\"btn\" href=\"/reports/csv?days=").append(days).append("\">下载 CSV</a></div></div>");
        return b.toString();
    }

    private void reportHtml(HttpExchange exchange, int days) throws IOException {
        AuditReport report = context.getReportService().generate(days);
        sendHtml(exchange, 200, context.getReportService().toHtml(report));
    }

    private void reportCsv(HttpExchange exchange, int days) throws IOException {
        AuditReport report = context.getReportService().generate(days);
        sendDownload(exchange, "text/csv; charset=UTF-8", context.getReportService().toCsv(report).getBytes(StandardCharsets.UTF_8),
                "audit-report-" + report.getPeriodStart() + "_" + report.getPeriodEnd() + ".csv");
    }

    // -------------------- 页面：操作日志 --------------------

    private String auditBody() {
        List<OperationLog> logs = context.getOperationLogs().findRecent(100);
        StringBuilder b = new StringBuilder();
        b.append("<div class=\"hero\"><div><h1>操作日志</h1><p>谁在什么时间对什么对象做了什么；登录、注册、校验、阻断、报表等动作均留痕。</p></div>");
        b.append("<a class=\"btn ghost\" href=\"/audit\">刷新</a></div>");
        b.append("<div class=\"card\"><div class=\"table-wrap\"><table class=\"table\"><thead><tr><th>时间</th><th>操作人</th><th>动作</th><th>对象</th><th>详情</th><th>结果</th></tr></thead><tbody>");
        if (logs.isEmpty()) {
            b.append("<tr><td colspan=\"6\" class=\"muted\">暂无操作日志。</td></tr>");
        } else {
            for (OperationLog log : logs) {
                b.append("<tr><td>").append(esc(TimeUtils.format(log.getCreatedAt()))).append("</td><td>")
                        .append(esc(log.getActorName())).append("</td><td><code>").append(esc(log.getAction())).append("</code></td><td>")
                        .append(esc(log.getTargetType())).append("</td><td>").append(esc(log.getDetail())).append("</td><td>")
                        .append(badge(log.getResult(), "SUCCESS".equals(log.getResult()) ? "ok" : "danger")).append("</td></tr>");
            }
        }
        b.append("</tbody></table></div></div>");
        return b.toString();
    }

    // -------------------- 页面框架与工具 --------------------

    private String layout(Session session, SysUser user, String title, String active, String content) {
        StringBuilder b = new StringBuilder();
        b.append("<!DOCTYPE html><html lang=\"zh-CN\"><head><meta charset=\"UTF-8\">")
                .append("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">")
                .append("<title>").append(esc(title)).append(" · Linux 安全监控与审计平台</title><style>")
                .append(CSS).append("</style></head><body>");
        b.append("<header class=\"topbar\"><div class=\"topbar-inner\"><a class=\"brand\" href=\"/dashboard\"><span class=\"brand-mark\">SAM</span>")
                .append("<span>Linux 安全监控与审计平台<small>Web 演示版</small></span></a><nav class=\"nav\">");
        nav(b, "dashboard", "看板", active);
        nav(b, "nodes", "节点管理", active);
        nav(b, "logs", "日志审计", active);
        nav(b, "alerts", "告警中心", active);
        nav(b, "reports", "审计报表", active);
        nav(b, "audit", "操作日志", active);
        b.append("</nav><div class=\"userbox\">").append(esc(user.getDisplayName())).append(" <span class=\"role\">")
                .append(esc(user.getRoleLabel())).append("</span><a class=\"logout\" href=\"/logout\">退出</a></div></div></header>");
        b.append("<main class=\"container\">").append(consumeFlash(session)).append(content).append("</main>");
        b.append("<footer>Linux 服务器安全监控与审计平台 · 课程设计 Web 演示 · 数据保存在内存，重启后重置</footer></body></html>");
        return b.toString();
    }

    private void nav(StringBuilder b, String key, String label, String active) {
        b.append("<a href=\"/").append(key).append("\" class=\"").append(key.equals(active) ? "active" : "").append("\">")
                .append(label).append("</a>");
    }

    private String nodeName(String serverId) {
        if (serverId == null) {
            return "—";
        }
        ServerNode node = context.getServers().findById(serverId).orElse(null);
        return node == null ? serverId : node.getHostname();
    }

    private String badge(String text, String cls) {
        return "<span class=\"badge " + cls + "\">" + esc(text) + "</span>";
    }

    private String severityClass(Severity severity) {
        if (severity == Severity.CRITICAL) {
            return "danger";
        }
        if (severity == Severity.HIGH) {
            return "warn";
        }
        if (severity == Severity.MEDIUM) {
            return "info";
        }
        return "ok";
    }

    private String statusClass(AlertStatus status) {
        if (status == AlertStatus.OPEN) {
            return "warn";
        }
        if (status == AlertStatus.ACKNOWLEDGED) {
            return "info";
        }
        if (status == AlertStatus.RESOLVED) {
            return "ok";
        }
        return "muted";
    }

    private double number(String value, String what) {
        try {
            return Double.parseDouble(value);
        } catch (RuntimeException e) {
            throw new BizException(ErrorCode.PARAM_INVALID, what + "必须是数字");
        }
    }

    private int days(HttpExchange exchange) {
        Map<String, String> q = query(exchange);
        String value = q.get("days");
        if (value == null) {
            return 30;
        }
        try {
            return Math.max(1, Math.min(365, Integer.parseInt(value)));
        } catch (NumberFormatException e) {
            return 30;
        }
    }

    private String clientIp(HttpExchange exchange) {
        if (exchange.getRemoteAddress() == null || exchange.getRemoteAddress().getAddress() == null) {
            return "unknown";
        }
        return exchange.getRemoteAddress().getAddress().getHostAddress();
    }

    private void redirect(HttpExchange exchange, String location) throws IOException {
        exchange.getResponseHeaders().set("Location", location);
        exchange.sendResponseHeaders(302, -1);
    }

    private void sendHtml(HttpExchange exchange, int status, String html) throws IOException {
        byte[] bytes = html.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "text/html; charset=UTF-8");
        exchange.sendResponseHeaders(status, bytes.length);
        OutputStream out = exchange.getResponseBody();
        out.write(bytes);
        out.close();
    }

    private void sendDownload(HttpExchange exchange, String contentType, byte[] bytes, String filename) throws IOException {
        exchange.getResponseHeaders().set("Content-Type", contentType);
        exchange.getResponseHeaders().set("Content-Disposition", "attachment; filename=\"" + filename + "\"");
        exchange.sendResponseHeaders(200, bytes.length);
        OutputStream out = exchange.getResponseBody();
        out.write(bytes);
        out.close();
    }

    private void sendError(HttpExchange exchange, int status, String message) {
        try {
            String html = "<!DOCTYPE html><html lang=\"zh-CN\"><head><meta charset=\"UTF-8\"><title>操作失败</title><style>" + CSS
                    + "</style></head><body class=\"login-body\"><div class=\"login-wrap\"><div class=\"login-card\">"
                    + "<h1>操作失败</h1><div class=\"flash error\">" + esc(message) + "</div>"
                    + "<div class=\"actions\"><a class=\"btn primary\" href=\"/dashboard\">返回看板</a>"
                    + "<a class=\"btn\" href=\"javascript:history.back()\">返回上一页</a></div>"
                    + "</div></div></body></html>";
            sendHtml(exchange, status, html);
        } catch (IOException ignored) {
            // 响应已开始或连接已断开时不再处理
        }
    }

    private Map<String, String> form(HttpExchange exchange) throws IOException {
        byte[] bytes = readAll(exchange.getRequestBody());
        Map<String, String> result = new HashMap<String, String>();
        parseUrlEncoded(new String(bytes, StandardCharsets.UTF_8), result);
        return result;
    }

    private Map<String, String> query(HttpExchange exchange) {
        Map<String, String> result = new HashMap<String, String>();
        String raw = exchange.getRequestURI().getRawQuery();
        if (raw != null && !raw.isEmpty()) {
            parseUrlEncoded(raw, result);
        }
        return result;
    }

    private void parseUrlEncoded(String raw, Map<String, String> target) {
        if (raw == null || raw.isEmpty()) {
            return;
        }
        String[] pairs = raw.split("&");
        for (String pair : pairs) {
            int i = pair.indexOf('=');
            String key = i < 0 ? pair : pair.substring(0, i);
            String value = i < 0 ? "" : pair.substring(i + 1);
            try {
                target.put(URLDecoder.decode(key, "UTF-8"), URLDecoder.decode(value, "UTF-8"));
            } catch (Exception e) {
                target.put(key, value);
            }
        }
    }

    private byte[] readAll(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[4096];
        int n;
        while ((n = in.read(buffer)) > 0) {
            out.write(buffer, 0, n);
        }
        return out.toByteArray();
    }

    private String cookie(HttpExchange exchange, String name) {
        List<String> headers = exchange.getRequestHeaders().get("Cookie");
        if (headers == null) {
            return null;
        }
        for (String header : headers) {
            String[] parts = header.split(";");
            for (String part : parts) {
                String trimmed = part.trim();
                if (trimmed.startsWith(name + "=")) {
                    return trimmed.substring(name.length() + 1);
                }
            }
        }
        return null;
    }

    private String esc(String text) {
        if (text == null) {
            return "";
        }
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&#39;");
    }

    private static final String CSS =
            "*{box-sizing:border-box}"
            + "body{margin:0;font-family:'Microsoft YaHei','Segoe UI',sans-serif;background:#f4f7fb;color:#17233b;}"
            + "a{color:#2563eb;text-decoration:none}a:hover{text-decoration:underline}"
            + ".topbar{background:#0b1f3a;color:#fff;box-shadow:0 2px 12px rgba(11,31,58,.18)}"
            + ".topbar-inner{max-width:1240px;margin:0 auto;display:flex;align-items:center;gap:28px;padding:0 22px;height:64px}"
            + ".brand{display:flex;align-items:center;gap:10px;color:#fff;font-weight:700;font-size:16px;white-space:nowrap;text-decoration:none}"
            + ".brand-mark{background:#38bdf8;color:#06213d;font-weight:800;border-radius:8px;padding:6px 8px;font-size:12px;letter-spacing:1px}"
            + ".brand small{display:block;color:#8fb3d9;font-weight:400;font-size:11px;margin-top:2px}"
            + ".nav{display:flex;gap:2px;flex:1}"
            + ".nav a{color:#c7d7ec;padding:9px 12px;border-radius:7px;font-size:14px;white-space:nowrap}"
            + ".nav a:hover{background:#173559;color:#fff;text-decoration:none}"
            + ".nav a.active{background:#2563eb;color:#fff}"
            + ".userbox{color:#dbe8f8;font-size:13px;white-space:nowrap}.role{background:#173559;border-radius:10px;padding:3px 7px;font-size:11px;color:#9dd4ff}"
            + ".logout{margin-left:12px;color:#f9c5c5}"
            + ".container{max-width:1240px;margin:0 auto;padding:26px 22px 48px}"
            + ".hero{display:flex;justify-content:space-between;align-items:flex-start;gap:18px;margin:4px 0 18px}"
            + ".hero h1{margin:0 0 6px;font-size:26px;letter-spacing:.5px}.hero p{margin:0;color:#64748b;font-size:14px}"
            + ".card{background:#fff;border:1px solid #dfe7f2;border-radius:12px;padding:20px 22px;margin:0 0 18px;box-shadow:0 4px 16px rgba(22,45,85,.04)}"
            + ".card h2{font-size:17px;margin:0 0 12px}.card h3{font-size:14px;margin:18px 0 8px;color:#2f5d9e}"
            + ".guide{background:linear-gradient(135deg,#f7fbff,#eef6ff);border-color:#cfe3fb}"
            + ".steps{margin:0;padding-left:22px;color:#334155;line-height:1.95;font-size:14px}"
            + ".stats{display:grid;grid-template-columns:repeat(5,minmax(0,1fr));gap:14px;margin-bottom:18px}"
            + ".stat{background:#fff;border:1px solid #dfe7f2;border-radius:12px;padding:16px 18px;box-shadow:0 4px 16px rgba(22,45,85,.04)}"
            + ".stat-label{color:#64748b;font-size:12px}.stat-value{font-size:30px;font-weight:800;margin:4px 0 2px}.stat-hint{color:#8a9bb3;font-size:11px}"
            + ".stat-value.blue{color:#2563eb}.stat-value.warn{color:#d97706}.stat-value.red{color:#dc2626}.stat-value.ok{color:#16a34a}.stat-value.violet{color:#7c3aed}.stat-value.green{color:#059669}"
            + ".table-wrap{overflow-x:auto}table{border-collapse:collapse;width:100%}"
            + ".table{font-size:13px}.table th,.table td{border-bottom:1px solid #e7eef8;padding:10px 9px;text-align:left;vertical-align:top}"
            + ".table th{background:#eef4fb;color:#2b4568;font-weight:700;white-space:nowrap}.table tr:hover td{background:#fafcff}"
            + ".kv{font-size:13px;margin:8px 0}.kv th{text-align:left;color:#64748b;font-weight:500;padding:8px 14px 8px 0;width:100px;white-space:nowrap}"
            + ".kv td{padding:8px 22px 8px 0;font-weight:700}"
            + ".badge{display:inline-block;border-radius:999px;padding:2px 9px;font-size:11px;font-weight:700;line-height:1.6;white-space:nowrap}"
            + ".badge.danger{background:#fee2e2;color:#b91c1c}.badge.warn{background:#fef3c7;color:#b45309}.badge.info{background:#dbeafe;color:#1d4ed8}"
            + ".badge.ok{background:#dcfce7;color:#15803d}.badge.muted{background:#e8eef6;color:#607089}"
            + ".btn{display:inline-block;border:1px solid #cbd8e8;background:#fff;color:#223b5c;padding:8px 14px;border-radius:8px;font-size:13px;cursor:pointer;font-family:inherit}"
            + ".btn:hover{background:#f1f6fd;text-decoration:none}.btn.primary{background:#2563eb;border-color:#2563eb;color:#fff}.btn.primary:hover{background:#1d4ed8}"
            + ".btn.danger{background:#dc2626;border-color:#dc2626;color:#fff}.btn.danger:hover{background:#b91c1c}"
            + ".btn.ok{background:#16a34a;border-color:#16a34a;color:#fff}.btn.ghost{background:transparent}.btn.tiny{padding:4px 8px;font-size:12px;margin:2px 0}"
            + ".btn.block{width:100%;padding:11px;font-size:15px;margin-top:6px}"
            + ".form-grid{display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:12px 16px;align-items:end}"
            + ".form-grid label{display:flex;flex-direction:column;gap:5px;color:#40536c;font-size:12px;font-weight:600}"
            + "input,select,textarea{border:1px solid #cbd8e8;border-radius:8px;padding:9px 10px;font-family:inherit;font-size:13px;color:#17233b;background:#fff;width:100%}"
            + "textarea{font-family:Consolas,'Microsoft YaHei',monospace;line-height:1.55;resize:vertical}"
            + ".form-grid button{height:38px;align-self:end}.check{display:flex!important;flex-direction:row!important;align-items:center;gap:8px!important;margin:12px 0;font-weight:500!important;color:#5b3b12!important}"
            + ".check input{width:auto}.actions{display:flex;gap:10px;flex-wrap:wrap;margin-top:14px;align-items:center}"
            + ".grid2{display:grid;grid-template-columns:1fr 1fr;gap:18px}.grid2 .card{margin:0}"
            + ".note{color:#7a8aa2;font-size:12px;margin:0 0 12px;line-height:1.65}.muted{color:#7a8aa2}.small{font-size:12px}"
            + ".flash{border-radius:9px;padding:11px 14px;margin:0 0 16px;font-size:13px;border:1px solid}"
            + ".flash.ok{background:#effcf4;border-color:#b8eccb;color:#166534}.flash.error{background:#fff1f2;border-color:#fecdd3;color:#9f1239}"
            + ".ops form{display:inline-flex;margin:2px 2px 2px 0;vertical-align:top}.resolve-form input{width:100px;padding:4px 7px;font-size:12px;margin-right:3px}"
            + "details{display:inline}summary{cursor:pointer;color:#64748b;font-size:12px;margin-left:4px}details pre{white-space:pre-wrap;font-size:12px;color:#40536c;margin:8px 0 0;max-width:520px}"
            + ".login-body{min-height:100vh;display:flex;align-items:center;justify-content:center;background:radial-gradient(circle at 20% 20%,#163d6e,#07162c 65%);padding:24px}"
            + ".login-wrap{width:100%;max-width:520px}.login-card{background:#fff;border-radius:16px;padding:30px 32px;box-shadow:0 24px 70px rgba(0,0,0,.35)}"
            + ".login-logo{display:inline-block;background:#0b1f3a;color:#38bdf8;font-weight:800;letter-spacing:2px;border-radius:9px;padding:8px 11px;font-size:14px;margin-bottom:14px}"
            + ".login-card h1{font-size:23px;margin:0 0 8px}.login-card .muted{margin-top:0}.login-card label{display:block;margin:14px 0;color:#40536c;font-size:13px;font-weight:600}"
            + ".login-card input{margin-top:6px;padding:11px 12px;font-size:14px}.login-hint{background:#f4f8fd;border:1px solid #dbe7f6;border-radius:9px;padding:12px 14px;margin:16px 0 10px;color:#40536c;font-size:12px;line-height:1.85}"
            + ".login-hint code{background:#e8f1fc;padding:2px 5px;border-radius:4px;color:#1d4ed8}"
            + "footer{text-align:center;color:#96a5ba;font-size:12px;padding:0 20px 26px}"
            + "@media(max-width:1000px){.stats{grid-template-columns:repeat(2,1fr)}.grid2{grid-template-columns:1fr}.topbar-inner{height:auto;flex-wrap:wrap;padding:12px 18px;gap:10px}.nav{order:3;width:100%;overflow-x:auto}.userbox{order:2}}"
            + "@media(max-width:620px){.stats{grid-template-columns:1fr}.form-grid{grid-template-columns:1fr}.container{padding:18px 14px 34px}.hero{flex-direction:column}}";
}
