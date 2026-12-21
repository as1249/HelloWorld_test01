package com.jnu.sam.service;

import com.jnu.sam.common.BizException;
import com.jnu.sam.common.ErrorCode;
import com.jnu.sam.common.Ids;
import com.jnu.sam.common.TimeUtils;
import com.jnu.sam.domain.Alert;
import com.jnu.sam.domain.AlertType;
import com.jnu.sam.domain.AuditReport;
import com.jnu.sam.domain.LogSnapshot;
import com.jnu.sam.domain.ServerNode;
import com.jnu.sam.domain.Severity;
import com.jnu.sam.repository.AlertRepository;
import com.jnu.sam.repository.BlockRecordRepository;
import com.jnu.sam.repository.LogSnapshotRepository;
import com.jnu.sam.repository.ServerNodeRepository;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 审计报表服务。
 *
 * <p>按时间区间聚合告警、快照、阻断数据，输出控制台摘要、HTML 与 CSV。
 * 报表同时校验哈希链完整性，把「当前日志是否可信」量化成完整性百分比。</p>
 */
public class ReportService {

    private static final Comparator<LogSnapshot> SNAPSHOT_TIME_ASC =
            new Comparator<LogSnapshot>() {
                @Override
                public int compare(LogSnapshot left, LogSnapshot right) {
                    int byTime = left.getCapturedAt().compareTo(right.getCapturedAt());
                    return byTime != 0 ? byTime : left.getId().compareTo(right.getId());
                }
            };

    private final AlertRepository alerts;
    private final LogSnapshotRepository snapshots;
    private final BlockRecordRepository blocks;
    private final ServerNodeRepository servers;

    public ReportService(AlertRepository alerts, LogSnapshotRepository snapshots,
                         BlockRecordRepository blocks, ServerNodeRepository servers) {
        this.alerts = alerts;
        this.snapshots = snapshots;
        this.blocks = blocks;
        this.servers = servers;
    }

    public AuditReport generate(LocalDate from, LocalDate to) {
        LocalDate startDate = from == null ? LocalDate.now().minusDays(30) : from;
        LocalDate endDate = to == null ? LocalDate.now() : to;
        if (startDate.isAfter(endDate)) {
            throw new BizException(ErrorCode.PARAM_INVALID, "开始日期不能晚于结束日期");
        }
        Instant start = TimeUtils.startOfDay(startDate);
        Instant end = TimeUtils.endOfDay(endDate);
        List<Alert> periodAlerts = alerts.findBetween(start, end);

        int open = 0;
        int critical = 0;
        int tamper = 0;
        long ackSeconds = 0L;
        int ackCount = 0;
        Map<Severity, Integer> severityCounts = new EnumMap<Severity, Integer>(Severity.class);
        for (Severity severity : Severity.values()) {
            severityCounts.put(severity, Integer.valueOf(0));
        }
        Map<String, Integer> serverCounts = new HashMap<String, Integer>();

        for (Alert alert : periodAlerts) {
            if (alert.isOpen()) {
                open++;
            }
            if (alert.getSeverity().atLeast(Severity.HIGH)) {
                critical++;
            }
            if (alert.getType() == AlertType.LOG_TAMPER) {
                tamper++;
            }
            Integer current = severityCounts.get(alert.getSeverity());
            severityCounts.put(alert.getSeverity(), Integer.valueOf(current == null ? 1 : current + 1));
            if (alert.getServerId() != null) {
                Integer count = serverCounts.get(alert.getServerId());
                serverCounts.put(alert.getServerId(), Integer.valueOf(count == null ? 1 : count + 1));
            }
            if (alert.getAcknowledgedAt() != null) {
                ackSeconds += Duration.between(alert.getCreatedAt(), alert.getAcknowledgedAt()).getSeconds();
                ackCount++;
            }
        }
        double avgAck = ackCount == 0 ? 0D
                : Math.round(ackSeconds / 60.0D / ackCount * 10.0D) / 10.0D;

        int snapshotCount = (int) snapshots.count();
        int broken = countBrokenSnapshots();
        double integrity = snapshotCount == 0 ? 100D
                : Math.round((snapshotCount - broken) * 1000.0D / snapshotCount) / 10.0D;

        return new AuditReport(Ids.next("RPT"), "Linux 服务器安全审计报表",
                startDate, endDate, periodAlerts.size(), open, critical, tamper,
                blocks.countActive(), snapshotCount, broken, integrity, avgAck,
                topServers(serverCounts), severityCounts);
    }

    public AuditReport generate(int days) {
        LocalDate today = LocalDate.now();
        return generate(today.minusDays(Math.max(days, 1) - 1L), today);
    }

    private int countBrokenSnapshots() {
        Map<String, List<LogSnapshot>> groups = new HashMap<String, List<LogSnapshot>>();
        for (LogSnapshot snapshot : snapshots.findAll()) {
            String key = snapshot.getServerId() + "|" + snapshot.getFilePath();
            List<LogSnapshot> chain = groups.get(key);
            if (chain == null) {
                chain = new ArrayList<LogSnapshot>();
                groups.put(key, chain);
            }
            chain.add(snapshot);
        }
        int broken = 0;
        for (List<LogSnapshot> chain : groups.values()) {
            Collections.sort(chain, SNAPSHOT_TIME_ASC);
            LogSnapshot first = chain.get(0);
            if (!first.isBaseline() || !LogSnapshot.GENESIS.equals(first.getPrevHash())
                    || !first.chainHashValid()) {
                broken += chain.size();
                continue;
            }
            for (int i = 1; i < chain.size(); i++) {
                LogSnapshot current = chain.get(i);
                if (!current.linksTo(chain.get(i - 1)) || !current.chainHashValid()) {
                    broken++;
                }
            }
        }
        return broken;
    }

    private List<String> topServers(Map<String, Integer> serverCounts) {
        List<Map.Entry<String, Integer>> entries =
                new ArrayList<Map.Entry<String, Integer>>(serverCounts.entrySet());
        Collections.sort(entries, new Comparator<Map.Entry<String, Integer>>() {
            @Override
            public int compare(Map.Entry<String, Integer> left, Map.Entry<String, Integer> right) {
                return right.getValue().compareTo(left.getValue());
            }
        });
        List<String> result = new ArrayList<String>();
        for (int i = 0; i < entries.size() && i < 3; i++) {
            Map.Entry<String, Integer> entry = entries.get(i);
            ServerNode node = servers.findById(entry.getKey()).orElse(null);
            String name = node == null ? entry.getKey() : node.getHostname();
            result.add(name + "(" + entry.getValue() + ")");
        }
        return result;
    }

    public String toHtml(AuditReport report) {
        StringBuilder html = new StringBuilder(4096);
        html.append("<!DOCTYPE html><html lang=\"zh-CN\"><head><meta charset=\"UTF-8\">");
        html.append("<title>").append(escape(report.getTitle())).append("</title>");
        html.append("<style>body{font-family:'Microsoft YaHei',sans-serif;margin:40px;color:#1f2d3d;}")
                .append("h1{font-size:24px;border-bottom:3px solid #2f5d9e;padding-bottom:10px;}")
                .append("h2{font-size:18px;margin-top:28px;color:#2f5d9e;}")
                .append("table{border-collapse:collapse;width:100%;margin-top:12px;}")
                .append("th,td{border:1px solid #d5dfec;padding:8px 12px;text-align:left;}")
                .append("th{background:#eef4fb;width:38%;}")
                .append(".meta{color:#64748b;font-size:13px;}")
                .append(".note{margin-top:32px;color:#64748b;font-size:12px;}")
                .append("</style></head><body>");
        html.append("<h1>").append(escape(report.getTitle())).append("</h1>");
        html.append("<p class=\"meta\">报表编号：").append(report.getId())
                .append(" &nbsp;|&nbsp; 统计周期：").append(report.getPeriodStart())
                .append(" ~ ").append(report.getPeriodEnd())
                .append(" &nbsp;|&nbsp; 生成时间：").append(TimeUtils.format(report.getGeneratedAt()))
                .append("</p>");

        html.append("<h2>核心指标</h2><table>");
        row(html, "告警总数", String.valueOf(report.getTotalAlerts()));
        row(html, "未闭环告警", String.valueOf(report.getOpenAlerts()));
        row(html, "高危及以上告警", String.valueOf(report.getCriticalAlerts()));
        row(html, "日志篡改告警", String.valueOf(report.getTamperAlerts()));
        row(html, "当前阻断 IP", String.valueOf(report.getBlockedIps()));
        row(html, "日志快照总数", String.valueOf(report.getSnapshotCount()));
        row(html, "哈希链断裂快照", String.valueOf(report.getChainBroken()));
        row(html, "日志完整性", String.format("%.1f%%", report.getIntegrityRate()));
        row(html, "平均确认耗时", String.format("%.1f 分钟", report.getAvgAckMinutes()));
        html.append("</table>");

        html.append("<h2>告警级别分布</h2><table><tr><th>级别</th><th>数量</th></tr>");
        for (Severity severity : Severity.values()) {
            Integer count = report.getSeverityCounts().get(severity);
            html.append("<tr><td>").append(severity.getLabel()).append("</td><td>")
                    .append(count == null ? 0 : count).append("</td></tr>");
        }
        html.append("</table>");

        html.append("<h2>告警最多的节点</h2>");
        if (report.getTopServers().isEmpty()) {
            html.append("<p>本期无告警记录。</p>");
        } else {
            html.append("<ul>");
            for (String server : report.getTopServers()) {
                html.append("<li>").append(escape(server)).append("</li>");
            }
            html.append("</ul>");
        }
        html.append("<p class=\"note\">本报表由 Linux 服务器安全监控与审计平台自动生成，")
                .append("哈希完整性基于 SHA-256 链式校验。</p></body></html>");
        return html.toString();
    }

    private void row(StringBuilder html, String key, String value) {
        html.append("<tr><th>").append(key).append("</th><td>").append(value).append("</td></tr>");
    }

    public String toCsv(AuditReport report) {
        StringBuilder csv = new StringBuilder("\uFEFF");
        csv.append("指标,数值\n");
        csv.append("报表编号,").append(report.getId()).append('\n');
        csv.append("统计周期,").append(report.getPeriodStart()).append(" ~ ")
                .append(report.getPeriodEnd()).append('\n');
        csv.append("告警总数,").append(report.getTotalAlerts()).append('\n');
        csv.append("未闭环告警,").append(report.getOpenAlerts()).append('\n');
        csv.append("高危告警,").append(report.getCriticalAlerts()).append('\n');
        csv.append("日志篡改告警,").append(report.getTamperAlerts()).append('\n');
        csv.append("阻断IP数,").append(report.getBlockedIps()).append('\n');
        csv.append("快照总数,").append(report.getSnapshotCount()).append('\n');
        csv.append("链断裂数,").append(report.getChainBroken()).append('\n');
        csv.append("完整性(%),").append(report.getIntegrityRate()).append('\n');
        csv.append("平均确认耗时(分钟),").append(report.getAvgAckMinutes()).append('\n');
        for (Severity severity : Severity.values()) {
            Integer count = report.getSeverityCounts().get(severity);
            csv.append(severity.getLabel()).append("告警,").append(count == null ? 0 : count).append('\n');
        }
        return csv.toString();
    }

    public List<Path> export(AuditReport report, Path directory) throws IOException {
        Files.createDirectories(directory);
        String base = "audit-report-" + report.getPeriodStart() + "_" + report.getPeriodEnd();
        Path html = directory.resolve(base + ".html");
        Path csv = directory.resolve(base + ".csv");
        Files.write(html, toHtml(report).getBytes(StandardCharsets.UTF_8));
        Files.write(csv, toCsv(report).getBytes(StandardCharsets.UTF_8));
        List<Path> paths = new ArrayList<Path>();
        paths.add(html);
        paths.add(csv);
        return paths;
    }

    private String escape(String text) {
        if (text == null) {
            return "";
        }
        return text.replace("&", "&amp;").replace("<", "&lt;")
                .replace(">", "&gt;").replace("\"", "&quot;");
    }
}
