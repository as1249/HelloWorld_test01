package com.jnu.sam.service;

import com.jnu.sam.common.BizException;
import com.jnu.sam.common.Checks;
import com.jnu.sam.common.ErrorCode;
import com.jnu.sam.domain.Alert;
import com.jnu.sam.domain.BlockRecord;
import com.jnu.sam.domain.OperationLog;
import com.jnu.sam.domain.Permission;
import com.jnu.sam.domain.SysUser;
import com.jnu.sam.repository.BlockRecordRepository;
import com.jnu.sam.repository.OperationLogRepository;
import com.jnu.sam.service.firewall.FirewallGateway;

import java.util.List;

/**
 * 攻击源阻断服务。
 *
 * <p>串联「告警 → 防火墙规则 → 阻断记录 → 操作日志」四个动作，
 * 保证处置过程可追溯；重复阻断同一 IP 会被拒绝，避免规则堆积。</p>
 */
public class BlockService {

    public static final long DEFAULT_DURATION_SECONDS = 24 * 60 * 60L;

    private final BlockRecordRepository blocks;
    private final FirewallGateway firewall;
    private final AlertService alertService;
    private final OperationLogRepository operationLogs;

    public BlockService(BlockRecordRepository blocks, FirewallGateway firewall,
                        AlertService alertService, OperationLogRepository operationLogs) {
        this.blocks = blocks;
        this.firewall = firewall;
        this.alertService = alertService;
        this.operationLogs = operationLogs;
    }

    public BlockRecord block(String ip, String reason, SysUser operator, String alertId) {
        AuthService.checkPermission(operator, Permission.ALERT_BLOCK);
        String address = Checks.requireIpv4(ip);
        String cause = Checks.requireText(reason, "阻断原因");
        if (blocks.findActiveByIp(address).isPresent() || firewall.isBlocked(address)) {
            throw new BizException(ErrorCode.CONFLICT, "该 IP 已处于阻断状态：" + address);
        }
        String ruleId = firewall.block(address, DEFAULT_DURATION_SECONDS);
        BlockRecord record = BlockRecord.create(address, cause, operator, alertId,
                ruleId, DEFAULT_DURATION_SECONDS);
        blocks.save(record);
        operationLogs.save(OperationLog.of(operator, "BLOCK_IP", "BLOCK_RECORD", record.getId(),
                "阻断 " + address + "，原因：" + reason + "，规则：" + ruleId));
        return record;
    }

    public BlockRecord blockAlertSource(String alertId, SysUser operator) {
        Alert alert = alertService.require(alertId);
        if (Checks.isBlank(alert.getSourceIp())) {
            throw new BizException(ErrorCode.PARAM_INVALID, "该告警没有可阻断的来源 IP");
        }
        return block(alert.getSourceIp(), "处置告警 " + alert.getId() + "：" + alert.getTitle(),
                operator, alert.getId());
    }

    public boolean unblock(String ip, SysUser operator) {
        AuthService.checkPermission(operator, Permission.ALERT_BLOCK);
        String address = Checks.requireIpv4(ip);
        BlockRecord record = blocks.findActiveByIp(address)
                .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND,
                        "该 IP 当前没有被阻断：" + address));
        boolean removed = firewall.unblock(record.getFirewallRuleId());
        if (!removed) {
            throw new BizException(ErrorCode.EXTERNAL_FAILURE,
                    "防火墙规则删除失败：" + record.getFirewallRuleId());
        }
        record.release(operator.getDisplayName());
        blocks.save(record);
        operationLogs.save(OperationLog.of(operator, "UNBLOCK_IP", "BLOCK_RECORD",
                record.getId(), "解除阻断 " + address));
        return true;
    }

    public boolean isBlocked(String ip) {
        return blocks.findActiveByIp(ip).isPresent();
    }

    public List<BlockRecord> activeBlocks() {
        return blocks.findActive();
    }

    public int countActive() {
        return blocks.countActive();
    }

    public List<String> firewallRules() {
        return firewall.listRules();
    }

    public String firewallName() {
        return firewall.name();
    }
}
