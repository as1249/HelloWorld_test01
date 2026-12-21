package com.jnu.sam.service.notify;

import com.jnu.sam.common.Ids;
import com.jnu.sam.domain.Alert;
import com.jnu.sam.domain.Severity;

import java.time.Instant;

/**
 * 通知消息体。
 *
 * <p>与告警实体解耦：通知渠道只依赖消息内容，不感知领域模型，
 * 便于未来把通知能力复用到「报表生成完成」等场景。</p>
 */
public class NotificationMessage {

    private final String id;
    private final String title;
    private final String content;
    private final Severity severity;
    private final String alertId;
    private final Instant createdAt;

    private NotificationMessage(String id, String title, String content,
                                Severity severity, String alertId) {
        this.id = id;
        this.title = title;
        this.content = content;
        this.severity = severity;
        this.alertId = alertId;
        this.createdAt = Instant.now();
    }

    public static NotificationMessage from(Alert alert) {
        StringBuilder content = new StringBuilder();
        content.append(alert.getDetail() == null ? alert.getTitle() : alert.getDetail());
        content.append("\n告警编号：").append(alert.getId());
        content.append("\n服务器：").append(alert.getServerId());
        if (alert.getSourceIp() != null) {
            content.append("\n来源 IP：").append(alert.getSourceIp());
        }
        StringBuilder title = new StringBuilder();
        title.append(alert.getType().getLabel()).append("：").append(alert.getTitle());
        if (alert.getSourceIp() != null) {
            title.append("（来源 ").append(alert.getSourceIp()).append("）");
        }
        return new NotificationMessage(Ids.next("MSG"), title.toString(), content.toString(),
                alert.getSeverity(), alert.getId());
    }

    public static NotificationMessage of(String title, String content, Severity severity) {
        return new NotificationMessage(Ids.next("MSG"), title, content, severity, null);
    }

    public String getId() { return id; }
    public String getTitle() { return title; }

    public String getContent() { return content; }
    public Severity getSeverity() { return severity; }

    public String getAlertId() { return alertId; }
    public Instant getCreatedAt() { return createdAt; }
}
