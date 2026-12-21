package com.jnu.sam.service;

import com.jnu.sam.common.BizException;
import com.jnu.sam.common.Checks;
import com.jnu.sam.common.ErrorCode;
import com.jnu.sam.domain.Alert;
import com.jnu.sam.domain.AlertType;
import com.jnu.sam.domain.AuditVerifyResult;
import com.jnu.sam.domain.LogSnapshot;
import com.jnu.sam.domain.OperationLog;
import com.jnu.sam.domain.Permission;
import com.jnu.sam.domain.Severity;
import com.jnu.sam.domain.ServerNode;
import com.jnu.sam.domain.SysUser;
import com.jnu.sam.domain.TamperAlert;
import com.jnu.sam.repository.LogSnapshotRepository;
import com.jnu.sam.repository.OperationLogRepository;
import com.jnu.sam.repository.ServerNodeRepository;
import com.jnu.sam.util.HashUtils;

import java.util.List;

/**
 * 日志审计服务（系统核心模块）。
 *
 * <p>提供三项能力：
 * <ol>
 *   <li>为日志文件建立基线快照，记录内容摘要与链哈希；</li>
 *   <li>校验当前日志内容，识别篡改并生成 {@link TamperAlert}；</li>
 *   <li>校验整条哈希链，识别历史快照被删除或重排的情况。</li>
 * </ol>
 * 该服务对应用例图中的「初始化哈希基线」「自动校验日志完整性」
 * 「计算哈希指纹」「推送篡改告警通知」等用例。</p>
 */
public class LogAuditService {

    private final LogSnapshotRepository snapshots;
    private final ServerNodeRepository servers;
    private final AlertService alertService;
    private final OperationLogRepository operationLogs;

    public LogAuditService(LogSnapshotRepository snapshots, ServerNodeRepository servers,
                           AlertService alertService, OperationLogRepository operationLogs) {
        this.snapshots = snapshots;
        this.servers = servers;
        this.alertService = alertService;
        this.operationLogs = operationLogs;
    }

    public LogSnapshot initBaseline(String serverId, String filePath, String content, SysUser operator) {
        AuthService.checkPermission(operator, Permission.LOG_AUDIT);
        ServerNode node = requireServer(serverId);
        String path = Checks.requireText(filePath, "日志文件路径");
        if (snapshots.findLatestBaseline(node.getId(), path).isPresent()) {
            throw new BizException(ErrorCode.CONFLICT,
                    "该文件已存在基线，请直接执行完整性校验：" + path);
        }
        LogSnapshot snapshot = LogSnapshot.createBaseline(node.getId(), path, content, operator.getId());
        snapshots.save(snapshot);
        operationLogs.save(OperationLog.of(operator, "INIT_LOG_BASELINE", "LOG_SNAPSHOT",
                snapshot.getId(), "为 " + node.getHostname() + " 的 " + path + " 建立基线"));
        return snapshot;
    }

    public AuditVerifyResult verify(String serverId, String filePath, String currentContent) {
        ServerNode node = requireServer(serverId);
        String path = Checks.requireText(filePath, "日志文件路径");
        String body = currentContent == null ? "" : currentContent;
        LogSnapshot baseline = snapshots.findLatestBaseline(node.getId(), path)
                .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND,
                        "尚未建立基线：" + path));
        String actualHash = HashUtils.sha256(body);
        boolean chainValid = verifyChain(node.getId(), path);

        LogSnapshot latest = snapshots.findLatest(node.getId(), path).orElse(baseline);
        LogSnapshot capture = LogSnapshot.createCapture(node.getId(), path, body, latest, "SYSTEM");
        snapshots.save(capture);

        if (!baseline.getContentHash().equals(actualHash)) {
            TamperAlert alert = TamperAlert.create(node.getId(), node.getIp(), path,
                    baseline.getContentHash(), actualHash, baseline.getId(), Severity.CRITICAL);
            alertService.raise(alert);
            operationLogs.save(OperationLog.system("LOG_TAMPER_DETECTED",
                    String.format("节点 %s 的文件 %s 校验失败，期望 %s，实际 %s",
                            node.getEndpoint(), path,
                            HashUtils.shortHash(baseline.getContentHash()),
                            HashUtils.shortHash(actualHash))));
            return AuditVerifyResult.tampered(node.getId(), path,
                    baseline.getContentHash(), actualHash, alert.getId());
        }

        if (!chainValid) {
            Alert alert = Alert.create(AlertType.LOG_TAMPER, Severity.CRITICAL, node.getId(),
                    node.getIp(), "日志哈希链校验失败",
                    "文件 " + path + " 的内容摘要与基线一致，但历史快照链断裂，可能存在删除或重排快照的行为。");
            alertService.raise(alert);
            operationLogs.save(OperationLog.system("LOG_CHAIN_BROKEN",
                    "节点 " + node.getEndpoint() + " 的文件 " + path + " 哈希链校验失败"));
            return AuditVerifyResult.chainBroken(node.getId(), path,
                    baseline.getContentHash(), actualHash, alert.getId());
        }

        return AuditVerifyResult.consistent(node.getId(), path,
                baseline.getContentHash(), actualHash, true);
    }

    public boolean verifyChain(String serverId, String filePath) {
        List<LogSnapshot> chain = snapshots.findChain(serverId, filePath);
        if (chain.isEmpty()) {
            return true;
        }
        LogSnapshot first = chain.get(0);
        if (!first.isBaseline() || !LogSnapshot.GENESIS.equals(first.getPrevHash())
                || !first.chainHashValid()) {
            return false;
        }
        for (int i = 1; i < chain.size(); i++) {
            LogSnapshot previous = chain.get(i - 1);
            LogSnapshot current = chain.get(i);
            if (!current.linksTo(previous) || !current.chainHashValid()) {
                return false;
            }
        }
        return true;
    }

    public List<LogSnapshot> history(String serverId, String filePath) {
        return snapshots.findChain(serverId, filePath);
    }

    public List<String> auditedFiles(String serverId) {
        return snapshots.listAuditedFiles(serverId);
    }

    public List<LogSnapshot> allSnapshots() {
        return snapshots.findAll();
    }

    public int countSnapshots() {
        return (int) snapshots.count();
    }

    public LogSnapshot requireBaseline(String serverId, String filePath) {
        return snapshots.findLatestBaseline(serverId, filePath)
                .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND,
                        "尚未建立基线：" + filePath));
    }

    private ServerNode requireServer(String serverId) {
        return servers.findById(Checks.requireText(serverId, "服务器 ID"))
                .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND,
                        "服务器节点不存在：" + serverId));
    }
}
