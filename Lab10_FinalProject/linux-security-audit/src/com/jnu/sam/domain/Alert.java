package com.jnu.sam.domain;

import com.jnu.sam.common.BizException;
import com.jnu.sam.common.Checks;
import com.jnu.sam.common.ErrorCode;
import com.jnu.sam.common.Ids;

import java.time.Instant;

/**
 * 安全告警。
 *
 * <p>作为告警族系的基类，承载所有告警共有的属性与状态流转；
 * {@link TamperAlert} 继承本类并扩展日志文件、期望/实际哈希等专属信息。</p>
 */
public class Alert {

    private final String id;
    private final AlertType type;
    private final Severity severity;
    private final String serverId;
    private final String sourceIp;
    private final String title;
    private final String detail;
    private final Instant createdAt;
    private AlertStatus status;
    private String acknowledgedBy;
    private Instant acknowledgedAt;
    private String resolvedBy;
    private Instant resolvedAt;
    private String resolution;

    protected Alert(String id, AlertType type, Severity severity, String serverId,
                    String sourceIp, String title, String detail, Instant createdAt) {
        this.id = id;
        this.type = type;
        this.severity = severity;
        this.serverId = serverId;
        this.sourceIp = sourceIp;
        this.title = title;
        this.detail = detail;
        this.createdAt = createdAt;
        this.status = AlertStatus.OPEN;
    }

    public static Alert create(AlertType type, Severity severity, String serverId,
                               String sourceIp, String title, String detail) {
        Checks.requireNotNull(type, "告警类型");
        Checks.requireNotNull(severity, "告警级别");
        return new Alert(Ids.next("ALT"), type, severity, serverId, sourceIp,
                Checks.requireText(title, "告警标题"), detail, Instant.now());
    }

    public void acknowledge(SysUser operator) {
        Checks.requireNotNull(operator, "操作人");
        if (status != AlertStatus.OPEN) {
            throw new BizException(ErrorCode.ILLEGAL_STATE,
                    "只有待处理告警可以确认，当前状态为：" + status.getLabel());
        }
        this.status = AlertStatus.ACKNOWLEDGED;
        this.acknowledgedBy = operator.getDisplayName();
        this.acknowledgedAt = Instant.now();
    }

    public void resolve(SysUser operator, String note) {
        Checks.requireNotNull(operator, "操作人");
        if (status.isFinal()) {
            throw new BizException(ErrorCode.ILLEGAL_STATE,
                    "告警已闭环，当前状态为：" + status.getLabel());
        }
        this.status = AlertStatus.RESOLVED;
        this.resolvedBy = operator.getDisplayName();
        this.resolvedAt = Instant.now();
        this.resolution = Checks.requireText(note, "处置说明");
    }

    public void ignore(SysUser operator, String note) {
        Checks.requireNotNull(operator, "操作人");
        if (status.isFinal()) {
            throw new BizException(ErrorCode.ILLEGAL_STATE,
                    "告警已闭环，当前状态为：" + status.getLabel());
        }
        this.status = AlertStatus.IGNORED;
        this.resolvedBy = operator.getDisplayName();
        this.resolvedAt = Instant.now();
        this.resolution = Checks.requireText(note, "忽略原因");
    }

    public boolean isOpen() { return status.isOpen(); }

    public String getSummary() {
        StringBuilder buffer = new StringBuilder();
        buffer.append('[').append(severity.getLabel()).append("] ")
                .append(type.getLabel()).append("：").append(title);
        if (sourceIp != null) {
            buffer.append("（来源 ").append(sourceIp).append('）');
        }
        return buffer.toString();
    }

    public String getId() { return id; }
    public AlertType getType() { return type; }

    public Severity getSeverity() { return severity; }
    public String getServerId() { return serverId; }

    public String getSourceIp() { return sourceIp; }
    public String getTitle() { return title; }

    public String getDetail() { return detail; }
    public Instant getCreatedAt() { return createdAt; }

    public AlertStatus getStatus() { return status; }
    public String getAcknowledgedBy() { return acknowledgedBy; }

    public Instant getAcknowledgedAt() { return acknowledgedAt; }
    public String getResolvedBy() { return resolvedBy; }

    public Instant getResolvedAt() { return resolvedAt; }
    public String getResolution() { return resolution; }

    @Override
    public String toString() {
        return id + " " + getSummary() + " [" + status.getLabel() + ']';
    }
}
