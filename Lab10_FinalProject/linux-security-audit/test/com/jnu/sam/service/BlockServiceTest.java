package com.jnu.sam.service;

import com.jnu.sam.TestSupport;
import com.jnu.sam.common.BizException;
import com.jnu.sam.common.ErrorCode;
import com.jnu.sam.domain.Alert;
import com.jnu.sam.domain.AlertType;
import com.jnu.sam.domain.BlockRecord;
import com.jnu.sam.domain.Severity;
import com.jnu.sam.domain.SysUser;
import com.jnu.sam.repository.AlertRepository;
import com.jnu.sam.repository.BlockRecordRepository;
import com.jnu.sam.repository.OperationLogRepository;
import com.jnu.sam.service.firewall.MockFirewallGateway;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BlockServiceTest {

    private BlockRecordRepository blocks;
    private MockFirewallGateway firewall;
    private AlertRepository alerts;
    private OperationLogRepository operationLogs;
    private AlertService alertService;
    private BlockService service;
    private SysUser admin;
    private SysUser auditor;

    @BeforeEach
    void setUp() {
        blocks = new BlockRecordRepository();
        firewall = new MockFirewallGateway();
        alerts = new AlertRepository();
        operationLogs = new OperationLogRepository();
        alertService = new AlertService(alerts, TestSupport.noopNotifier(), operationLogs);
        service = new BlockService(blocks, firewall, alertService, operationLogs);
        admin = TestSupport.admin();
        auditor = TestSupport.auditor();
    }

    @Test
    void blockAndUnblock() {
        BlockRecord record = service.block("203.0.113.9", "端口扫描", admin, null);
        assertTrue(record.isActive());
        assertTrue(firewall.isBlocked("203.0.113.9"));
        assertEquals(1, service.countActive());
        assertEquals(1, operationLogs.count());
        assertTrue(service.block("203.0.113.10", "暴力破解", auditor, null).getFirewallRuleId().startsWith("IPT-"));

        assertTrue(service.unblock("203.0.113.9", admin));
        assertFalse(firewall.isBlocked("203.0.113.9"));
        assertEquals(1, service.countActive());
        assertEquals(3, operationLogs.count());
    }

    @Test
    void duplicateBlockIsRejected() {
        service.block("203.0.113.9", "端口扫描", admin, null);
        BizException ex = assertThrows(BizException.class,
                () -> service.block("203.0.113.9", "再次阻断", admin, null));
        assertEquals(ErrorCode.CONFLICT, ex.getErrorCode());
        assertEquals(1, service.countActive());
    }

    @Test
    void blankReasonMustNotLeaveFirewallRule() {
        BizException ex = assertThrows(BizException.class,
                () -> service.block("203.0.113.10", " ", admin, null));
        assertEquals(ErrorCode.PARAM_INVALID, ex.getErrorCode());
        assertFalse(firewall.isBlocked("203.0.113.10"),
                "参数校验失败时不应在防火墙留下规则");
        assertEquals(0, service.countActive());
    }

    @Test
    void invalidIpIsRejected() {
        BizException ex = assertThrows(BizException.class,
                () -> service.block("999.1.1.1", "非法地址", admin, null));
        assertEquals(ErrorCode.PARAM_INVALID, ex.getErrorCode());
        assertEquals(0, firewall.listRules().size());
    }

    @Test
    void blockAlertSourceUsesAlertIp() {
        Alert alert = Alert.create(AlertType.LOG_TAMPER, Severity.CRITICAL,
                "SRV-1", "203.0.113.11", "日志篡改", "detail");
        alertService.raise(alert);
        BlockRecord record = service.blockAlertSource(alert.getId(), auditor);
        assertEquals("203.0.113.11", record.getIp());
        assertEquals(alert.getId(), record.getAlertId());
        assertTrue(service.isBlocked("203.0.113.11"));
    }

    @Test
    void alertWithoutSourceIpCannotBeBlocked() {
        Alert alert = Alert.create(AlertType.METRIC_CPU, Severity.HIGH,
                "SRV-1", null, "CPU", "detail");
        alertService.raise(alert);
        BizException ex = assertThrows(BizException.class,
                () -> service.blockAlertSource(alert.getId(), auditor));
        assertEquals(ErrorCode.PARAM_INVALID, ex.getErrorCode());
    }

    @Test
    void unblockMissingIpIsRejected() {
        BizException ex = assertThrows(BizException.class,
                () -> service.unblock("203.0.113.12", admin));
        assertEquals(ErrorCode.NOT_FOUND, ex.getErrorCode());
    }

    @Test
    void disabledOperatorIsRejected() {
        auditor.disable();
        BizException ex = assertThrows(BizException.class,
                () -> service.block("203.0.113.13", "测试", auditor, null));
        assertEquals(ErrorCode.FORBIDDEN, ex.getErrorCode());
        assertFalse(firewall.isBlocked("203.0.113.13"));
    }

    @Test
    void firewallRulesAreExposed() {
        BlockRecord record = service.block("203.0.113.14", "测试", admin, null);
        assertNotNull(record.getFirewallRuleId());
        assertEquals(1, service.firewallRules().size());
        assertTrue(service.firewallName().contains("Mock"));
    }
}
