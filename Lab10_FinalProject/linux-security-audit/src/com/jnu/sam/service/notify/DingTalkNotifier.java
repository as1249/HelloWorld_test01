package com.jnu.sam.service.notify;

import com.jnu.sam.common.Checks;
import com.jnu.sam.common.Json;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * 钉钉群机器人通知渠道。
 *
 * <p>默认运行在「模拟模式」：不真正发起 HTTP 请求，只在日志中打印即将发送的
 * JSON 报文，便于离线演示与自动化测试。配置真实 Webhook 并关闭模拟模式后，
 * 通过 {@link HttpURLConnection} 发送 Markdown/Text 消息。</p>
 */
public class DingTalkNotifier implements NotificationService {

    private static final Logger LOGGER = Logger.getLogger(DingTalkNotifier.class.getName());
    private static final int CONNECT_TIMEOUT_MS = 3000;
    private static final int READ_TIMEOUT_MS = 3000;

    private final String webhookUrl;
    private final boolean mock;

    public DingTalkNotifier(String webhookUrl, boolean mock) {
        this.webhookUrl = webhookUrl == null ? "" : webhookUrl.trim();
        this.mock = mock || this.webhookUrl.isEmpty();
    }

    @Override
    public String channel() {
        return "钉钉";
    }

    @Override
    public boolean send(NotificationMessage message) {
        if (message == null) {
            return false;
        }
        String payload = buildPayload(message);
        if (mock) {
            System.out.println("[钉钉] 模拟推送：" + message.getTitle() + " -> " + payload);
            return true;
        }
        return post(payload);
    }

    public String buildPayload(NotificationMessage message) {
        String content = message.getTitle() + "\n" + message.getContent();
        return Json.object()
                .put("msgtype", "text")
                .put("text", Json.object().put("content", content))
                .toString();
    }

    private boolean post(String payload) {
        HttpURLConnection connection = null;
        try {
            URL url = URI.create(Checks.requireText(webhookUrl, "钉钉 Webhook")).toURL();
            connection = (HttpURLConnection) url.openConnection();
            connection.setRequestMethod("POST");
            connection.setConnectTimeout(CONNECT_TIMEOUT_MS);
            connection.setReadTimeout(READ_TIMEOUT_MS);
            connection.setDoOutput(true);
            connection.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
            OutputStream output = connection.getOutputStream();
            try {
                output.write(payload.getBytes(StandardCharsets.UTF_8));
                output.flush();
            } finally {
                output.close();
            }
            int status = connection.getResponseCode();
            if (status != HttpURLConnection.HTTP_OK) {
                LOGGER.warning("钉钉通知失败，HTTP 状态码：" + status);
                return false;
            }
            String body = readBody(connection.getInputStream());
            if (body.contains("\"errcode\":0")) {
                return true;
            }
            LOGGER.warning("钉钉返回业务错误：" + body);
            return false;
        } catch (Exception e) {
            LOGGER.log(Level.WARNING, "钉钉通知异常", e);
            return false;
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    private String readBody(InputStream input) throws Exception {
        StringBuilder buffer = new StringBuilder();
        BufferedReader reader = new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8));
        try {
            String line;
            while ((line = reader.readLine()) != null) {
                buffer.append(line);
            }
        } finally {
            reader.close();
        }
        return buffer.toString();
    }
}
