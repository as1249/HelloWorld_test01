package com.jnu.sam.domain;

import com.jnu.sam.common.Checks;
import com.jnu.sam.common.Ids;
import com.jnu.sam.util.HashUtils;

import java.nio.charset.StandardCharsets;
import java.time.Instant;

/**
 * 日志文件哈希快照。
 *
 * <p>每条快照记录文件内容摘要、前序链哈希与本条链哈希，形成防篡改的审计链：
 * <pre>
 * chainHash(n) = SHA-256( chainHash(n-1) | serverId | filePath | contentHash | capturedAt )
 * </pre>
 * 基线快照的 {@code prevHash} 为常量 {@link #GENESIS}。攻击者修改日志内容后，
 * 内容摘要变化，后续所有链值都无法自洽，从而被审计服务识别。</p>
 */
public class LogSnapshot {

    public static final String GENESIS = "GENESIS";

    private final String id;
    private final String serverId;
    private final String filePath;
    private final long fileSize;
    private final String contentHash;
    private final String prevHash;
    private final String chainHash;
    private final Instant capturedAt;
    private final boolean baseline;
    private final String operatorId;

    private LogSnapshot(String id, String serverId, String filePath, long fileSize,
                        String contentHash, String prevHash, String chainHash,
                        Instant capturedAt, boolean baseline, String operatorId) {
        this.id = id;
        this.serverId = serverId;
        this.filePath = filePath;
        this.fileSize = fileSize;
        this.contentHash = contentHash;
        this.prevHash = prevHash;
        this.chainHash = chainHash;
        this.capturedAt = capturedAt;
        this.baseline = baseline;
        this.operatorId = operatorId;
    }

    public static LogSnapshot createBaseline(String serverId, String filePath,
                                             String content, String operatorId) {
        return create(serverId, filePath, content, GENESIS, true, operatorId);
    }

    public static LogSnapshot createCapture(String serverId, String filePath, String content,
                                            LogSnapshot previous, String operatorId) {
        Checks.requireNotNull(previous, "前序快照");
        return create(serverId, filePath, content, previous.getChainHash(), false, operatorId);
    }

    private static LogSnapshot create(String serverId, String filePath, String content,
                                      String prevHash, boolean baseline, String operatorId) {
        String server = Checks.requireText(serverId, "服务器 ID");
        String path = Checks.requireText(filePath, "日志文件路径");
        String body = content == null ? "" : content;
        Instant now = Instant.now();
        String contentHash = HashUtils.sha256(body);
        String chainHash = computeChainHash(server, path, contentHash, prevHash, now);
        long size = body.getBytes(StandardCharsets.UTF_8).length;
        return new LogSnapshot(Ids.next("SNAP"), server, path, size, contentHash,
                prevHash, chainHash, now, baseline, operatorId);
    }

    public static String computeChainHash(String serverId, String filePath, String contentHash,
                                          String prevHash, Instant capturedAt) {
        return HashUtils.chain(prevHash, serverId, filePath, contentHash,
                String.valueOf(capturedAt.toEpochMilli()));
    }

    public boolean linksTo(LogSnapshot previous) {
        return previous != null && prevHash.equals(previous.getChainHash());
    }

    public String recomputeChainHash() {
        return computeChainHash(serverId, filePath, contentHash, prevHash, capturedAt);
    }

    public boolean chainHashValid() {
        return recomputeChainHash().equals(chainHash);
    }

    public boolean isBaseline() { return baseline; }
    public String getId() { return id; }

    public String getServerId() { return serverId; }
    public String getFilePath() { return filePath; }

    public long getFileSize() { return fileSize; }
    public String getContentHash() { return contentHash; }

    public String getPrevHash() { return prevHash; }
    public String getChainHash() { return chainHash; }

    public Instant getCapturedAt() { return capturedAt; }
    public String getOperatorId() { return operatorId; }

    @Override
    public String toString() {
        return "LogSnapshot{" + id + ", " + filePath + ", " + HashUtils.shortHash(contentHash) + '}';
    }
}
