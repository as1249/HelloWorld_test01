package com.jnu.sam.service.notify;

import com.jnu.sam.common.TimeUtils;

/**
 * 控制台通知渠道。
 *
 * <p>没有配置钉钉或邮件时作为兜底渠道，保证告警在生产环境之外
 * 也能被开发与演示人员看到。</p>
 */
public class ConsoleNotifier implements NotificationService {

    @Override
    public String channel() {
        return "控制台";
    }

    @Override
    public boolean send(NotificationMessage message) {
        if (message == null) {
            return false;
        }
        String line = "---------------- 告警通知 ----------------";
        System.out.println();
        System.out.println(line);
        System.out.println("[" + message.getSeverity().getLabel() + "] " + message.getTitle());
        System.out.println(message.getContent());
        System.out.println("发送时间：" + TimeUtils.format(message.getCreatedAt()));
        System.out.println("------------------------------------------");
        return true;
    }
}
