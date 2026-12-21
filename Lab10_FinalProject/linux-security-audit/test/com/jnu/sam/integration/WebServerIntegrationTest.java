package com.jnu.sam.integration;

import com.jnu.sam.app.ApplicationContext;
import com.jnu.sam.app.WebServer;
import org.junit.jupiter.api.Test;

import java.net.CookieManager;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Web 演示层：登录、节点/指标、日志篡改、告警阻断、报表与 RBAC。 */
class WebServerIntegrationTest {

    @Test
    void webFlowCoversCoreModules() throws Exception {
        WebServer server = new WebServer(ApplicationContext.bootstrap(), 0);
        server.start();
        try {
            String base = "http://localhost:" + server.getPort();
            HttpClient client = HttpClient.newBuilder()
                    .cookieHandler(new CookieManager())
                    .followRedirects(HttpClient.Redirect.NORMAL)
                    .build();

            HttpResponse<String> login = post(client, base + "/login",
                    "username=admin&password=" + enc("Admin@123"));
            assertEquals(200, login.statusCode());
            assertTrue(login.body().contains("安全运营看板"));

            HttpResponse<String> register = post(client, base + "/nodes/register",
                    "hostname=web-01&ip=10.0.0.11&osVersion=" + enc("CentOS 7.9"));
            assertTrue(register.body().contains("节点注册成功"));
            assertTrue(register.body().contains("web-01"));

            String nodes = get(client, base + "/nodes");
            Matcher matcher = Pattern.compile("SRV-\\d{8}-\\d+").matcher(nodes);
            assertTrue(matcher.find(), "节点列表中应出现节点编号");
            String nodeId = matcher.group();

            HttpResponse<String> upload = post(client, base + "/nodes/upload",
                    "serverId=" + enc(nodeId) + "&cpu=93.6&memory=50&disk=60&load=1.0&netIn=100&netOut=100");
            assertTrue(upload.body().contains("指标已上报"));

            String alerts = get(client, base + "/alerts");
            Matcher alertMatcher = Pattern.compile("ALT-\\d{8}-\\d+").matcher(alerts);
            assertTrue(alertMatcher.find(), "上报指标后应生成告警");
            String alertId = alertMatcher.group();
            HttpResponse<String> block = post(client, base + "/alerts/block", "alertId=" + enc(alertId));
            assertTrue(block.body().contains("已阻断来源 IP"));

            HttpResponse<String> baseline = post(client, base + "/logs",
                    "serverId=" + enc(nodeId) + "&filePath=" + enc("/var/log/secure") + "&content=line1&action=baseline");
            assertTrue(baseline.body().contains("基线已建立"));
            HttpResponse<String> verify = post(client, base + "/logs",
                    "serverId=" + enc(nodeId) + "&filePath=" + enc("/var/log/secure") + "&content=line1&action=verify&tamper=1");
            assertTrue(verify.body().contains("告警"));
            String afterTamper = get(client, base + "/alerts");
            assertTrue(afterTamper.contains("日志篡改"));
            assertTrue(afterTamper.contains("web-01"));

            String reports = get(client, base + "/reports");
            assertTrue(reports.contains("打开 HTML 报表"));
            assertTrue(reports.contains("下载 CSV"));
            String html = get(client, base + "/reports/html");
            assertTrue(html.contains("<html"));
            assertTrue(html.contains("日志完整性"));
            String csv = get(client, base + "/reports/csv");
            assertTrue(csv.contains("指标,数值"));

            HttpClient auditor = HttpClient.newBuilder()
                    .cookieHandler(new CookieManager())
                    .followRedirects(HttpClient.Redirect.NORMAL)
                    .build();
            post(auditor, base + "/login", "username=auditor&password=" + enc("Audit@123"));
            HttpResponse<String> denied = post(auditor, base + "/nodes/register",
                    "hostname=hack-01&ip=10.0.0.99&osVersion=CentOS");
            assertEquals(400, denied.statusCode());
            assertTrue(denied.body().contains("缺少权限"));
        } finally {
            server.stop();
        }
    }

    @Test
    void loginRejectsWrongPasswordAndWebRequiresLogin() throws Exception {
        WebServer server = new WebServer(ApplicationContext.bootstrap(), 0);
        server.start();
        try {
            String base = "http://localhost:" + server.getPort();
            HttpClient client = HttpClient.newBuilder()
                    .cookieHandler(new CookieManager())
                    .followRedirects(HttpClient.Redirect.NORMAL)
                    .build();
            HttpResponse<String> bad = post(client, base + "/login", "username=admin&password=wrong");
            assertEquals(200, bad.statusCode());
            assertTrue(bad.body().contains("用户名或密码错误"));

            String dashboard = get(client, base + "/dashboard");
            assertTrue(dashboard.contains("登录系统"), "未登录访问应回到登录页");
        } finally {
            server.stop();
        }
    }

    private HttpResponse<String> post(HttpClient client, String url, String body) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .header("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
                .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                .build();
        return client.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private String get(HttpClient client, String url) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create(url)).GET().build();
        return client.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8)).body();
    }

    private String enc(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
