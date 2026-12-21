package com.jnu.sam.domain;

import com.jnu.sam.common.Checks;
import com.jnu.sam.common.Ids;

import java.time.Instant;

/**
 * 日志篡改告警。
 *
 * <p>继承 {@link Alert} 复用告警状态流转，并扩展日志文件路径、期望摘要、
 * 实际摘要与关联快照 ID，用于支撑「查看告警时展示哈希指纹详情」的包含用例。</p>
 */
public class TamperAlert extends Alert {

    private final String filePath;
    private final String expectedHash;
    private final String actualHash;
    private final String snapshotId;

    private TamperAlert(String id, Severity severity, String serverId, String sourceIp,
                        String title, String detail, String filePath, String expectedHash,
                        String actualHash, String snapshotId) {
        super(id, AlertType.LOG_TAMPER, severity, serverId, sourceIp, title, detail, Instant.now());
        this.filePath = filePath;
        this.expectedHash = expectedHash;
        this.actualHash = actualHash;
        this.snapshotId = snapshotId;
    }

    public static TamperAlert create(String serverId, String sourceIp, String filePath,
                                     String expectedHash, String actualHash, String snapshotId,
                                     Severity severity) {
        String path = Checks.requireText(filePath, "日志文件路径");
        String detail = String.format(
                "文件 %s 的内容摘要与基线不一致。期望 SHA-256：%s；实际 SHA-256：%s。"
                        + "可能存在越权修改或日志注入行为，请立即核查。",
                path, expectedHash, actualHash);
        return new TamperAlert(Ids.next("ALT"), severity, serverId, sourceIp,
                "检测到日志文件被篡改", detail, path, expectedHash, actualHash, snapshotId);
    }

    public String getFilePath() { return filePath; }
    public String getExpectedHash() { return expectedHash; }

    public String getActualHash() { return actualHash; }
    public String getSnapshotId() { return snapshotId; }
}
