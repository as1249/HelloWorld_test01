package com.jnu.sam.domain;

import java.time.Instant;

/**
 * 日志完整性校验结果。
 *
 * <p>一次校验可能得到三种结论：一致、内容被篡改、哈希链断裂。
 * 服务层根据结论决定是否生成 {@link TamperAlert}。</p>
 */
public class AuditVerifyResult {

    private final String serverId;
    private final String filePath;
    private final String expectedHash;
    private final String actualHash;
    private final String alertId;
    private final String message;
    private final boolean consistent;
    private final boolean chainValid;
    private final Instant verifiedAt;

    private AuditVerifyResult(String serverId, String filePath, String expectedHash,
                              String actualHash, String alertId, String message,
                              boolean consistent, boolean chainValid) {
        this.serverId = serverId;
        this.filePath = filePath;
        this.expectedHash = expectedHash;
        this.actualHash = actualHash;
        this.alertId = alertId;
        this.message = message;
        this.consistent = consistent;
        this.chainValid = chainValid;
        this.verifiedAt = Instant.now();
    }

    public static AuditVerifyResult consistent(String serverId, String filePath,
                                               String expectedHash, String actualHash,
                                               boolean chainValid) {
        String message = chainValid
                ? "校验通过：日志内容与基线一致，哈希链完整"
                : "内容摘要一致，但哈希链校验失败，请检查快照是否被删除或重排";
        return new AuditVerifyResult(serverId, filePath, expectedHash, actualHash,
                null, message, true, chainValid);
    }

    public static AuditVerifyResult tampered(String serverId, String filePath,
                                             String expectedHash, String actualHash,
                                             String alertId) {
        return new AuditVerifyResult(serverId, filePath, expectedHash, actualHash,
                alertId, "告警：日志内容已被篡改，已生成告警 " + alertId, false, true);
    }

    public static AuditVerifyResult chainBroken(String serverId, String filePath,
                                                String expectedHash, String actualHash,
                                                String alertId) {
        return new AuditVerifyResult(serverId, filePath, expectedHash, actualHash,
                alertId, "严重：哈希链断裂，历史快照可能被删除或篡改", true, false);
    }

    public String getServerId() { return serverId; }
    public String getFilePath() { return filePath; }

    public String getExpectedHash() { return expectedHash; }
    public String getActualHash() { return actualHash; }

    public String getAlertId() { return alertId; }
    public String getMessage() { return message; }

    public boolean isConsistent() { return consistent; }
    public boolean isChainValid() { return chainValid; }

    public Instant getVerifiedAt() { return verifiedAt; }
}
