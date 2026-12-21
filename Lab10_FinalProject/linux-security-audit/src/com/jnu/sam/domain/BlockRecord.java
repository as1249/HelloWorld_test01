package com.jnu.sam.domain;

import com.jnu.sam.common.BizException;
import com.jnu.sam.common.Checks;
import com.jnu.sam.common.ErrorCode;
import com.jnu.sam.common.Ids;

import java.time.Instant;

/**
 * 攻击源 IP 阻断记录。
 *
 * <p>记录防火墙规则 ID、操作人、关联告警与到期时间，便于审计追溯与自动解封。
 * 阻断动作本身由 {@code FirewallGateway} 执行，本对象只负责持久化审计信息。</p>
 */
public class BlockRecord {

    private final String id;
    private final String ip;
    private final String reason;
    private final String operatorId;
    private final String operatorName;
    private final String alertId;
    private final String firewallRuleId;
    private final Instant createdAt;
    private final Instant expireAt;
    private boolean active;
    private Instant releasedAt;
    private String releasedBy;

    private BlockRecord(String id, String ip, String reason, String operatorId, String operatorName,
                        String alertId, String firewallRuleId, Instant createdAt, Instant expireAt) {
        this.id = id;
        this.ip = ip;
        this.reason = reason;
        this.operatorId = operatorId;
        this.operatorName = operatorName;
        this.alertId = alertId;
        this.firewallRuleId = firewallRuleId;
        this.createdAt = createdAt;
        this.expireAt = expireAt;
        this.active = true;
    }

    public static BlockRecord create(String ip, String reason, SysUser operator, String alertId,
                                     String firewallRuleId, long durationSeconds) {
        String address = Checks.requireIpv4(ip);
        SysUser user = Checks.requireNotNull(operator, "操作人");
        String ruleId = Checks.requireText(firewallRuleId, "防火墙规则 ID");
        Instant now = Instant.now();
        Instant expire = durationSeconds > 0 ? now.plusSeconds(durationSeconds) : null;
        return new BlockRecord(Ids.next("BLK"), address,
                Checks.requireText(reason, "阻断原因"), user.getId(), user.getDisplayName(),
                alertId, ruleId, now, expire);
    }

    public boolean isActiveAt(Instant now) {
        return active && (expireAt == null || now.isBefore(expireAt));
    }

    public boolean isActive() { return isActiveAt(Instant.now()); }

    public void release(String operatorName) {
        if (!active) {
            throw new BizException(ErrorCode.ILLEGAL_STATE, "该阻断记录已解封");
        }
        this.active = false;
        this.releasedAt = Instant.now();
        this.releasedBy = Checks.requireText(operatorName, "解封操作人");
    }

    public String getId() { return id; }
    public String getIp() { return ip; }

    public String getReason() { return reason; }
    public String getOperatorId() { return operatorId; }

    public String getOperatorName() { return operatorName; }
    public String getAlertId() { return alertId; }

    public String getFirewallRuleId() { return firewallRuleId; }
    public Instant getCreatedAt() { return createdAt; }

    public Instant getExpireAt() { return expireAt; }
    public boolean isActiveFlag() { return active; }

    public Instant getReleasedAt() { return releasedAt; }
    public String getReleasedBy() { return releasedBy; }
}
