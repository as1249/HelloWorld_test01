package com.jnu.sam.service.notify;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 邮件通知渠道。
 *
 * <p>演示环境不依赖真实 SMTP 服务器，仅把收件人与正文输出到控制台；
 * 生产接入 JavaMail 时替换 {@link #deliver} 实现即可，接口保持不变。</p>
 */
public class EmailNotifier implements NotificationService {

    private final List<String> recipients;
    private final boolean mock;

    public EmailNotifier(List<String> recipients, boolean mock) {
        this.recipients = Collections.unmodifiableList(new ArrayList<String>(recipients));
        this.mock = mock;
    }

    @Override
    public String channel() {
        return "邮件";
    }

    @Override
    public boolean send(NotificationMessage message) {
        if (message == null || recipients.isEmpty()) {
            return false;
        }
        return deliver(message);
    }

    private boolean deliver(NotificationMessage message) {
        String subject = "[" + message.getSeverity().getLabel() + "] " + message.getTitle();
        System.out.println("[邮件] 收件人 " + recipients + "，主题：" + subject
                + "（" + (mock ? "模拟发送" : "真实 SMTP") + "）");
        return true;
    }
}
