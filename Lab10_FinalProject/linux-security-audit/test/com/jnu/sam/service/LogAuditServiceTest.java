package com.jnu.sam.service;

import com.jnu.sam.TestSupport;
import com.jnu.sam.common.BizException;
import com.jnu.sam.common.ErrorCode;
import com.jnu.sam.domain.Alert;
import com.jnu.sam.domain.AuditVerifyResult;
import com.jnu.sam.domain.LogSnapshot;
import com.jnu.sam.domain.ServerNode;
import com.jnu.sam.domain.SysUser;
import com.jnu.sam.domain.TamperAlert;
import com.jnu.sam.repository.AlertRepository;
import com.jnu.sam.repository.LogSnapshotRepository;
import com.jnu.sam.repository.OperationLogRepository;
import com.jnu.sam.repository.ServerNodeRepository;
import com.jnu.sam.util.HashUtils;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LogAuditServiceTest {

    private static final String PATH = "/var/log/secure";

    private LogSnapshotRepository snapshots;
    private AlertRepository alerts;
    private OperationLogRepository operationLogs;
    private AlertService alertService;
    private LogAuditService service;
    private SysUser auditor;
    private ServerNode node;

    @BeforeEach
    void setUp() {
        ServerNodeRepository servers = new ServerNodeRepository();
        snapshots = new LogSnapshotRepository();
        alerts = new AlertRepository();
        operationLogs = new OperationLogRepository();
        alertService = new AlertService(alerts, TestSupport.noopNotifier(), operationLogs);
        service = new LogAuditService(snapshots, servers, alertService, operationLogs);
        auditor = TestSupport.auditor();
        node = ServerNode.register("web-01", "10.0.0.1", "CentOS 7.9");
        servers.save(node);
    }

    @Test
    void initBaselineCreatesValidChain() {
        LogSnapshot baseline = service.initBaseline(node.getId(), PATH, "line1", auditor);
        assertTrue(baseline.isBaseline());
        assertEquals(LogSnapshot.GENESIS, baseline.getPrevHash());
        assertEquals(HashUtils.sha256("line1"), baseline.getContentHash());
        assertTrue(service.verifyChain(node.getId(), PATH));
        assertEquals(1, service.countSnapshots());
        assertEquals(1, service.history(node.getId(), PATH).size());
        assertTrue(service.auditedFiles(node.getId()).contains(PATH));
    }

    @Test
    void duplicateBaselineIsRejected() {
        service.initBaseline(node.getId(), PATH, "line1", auditor);
        BizException ex = assertThrows(BizException.class,
                () -> service.initBaseline(node.getId(), PATH, "line2", auditor));
        assertEquals(ErrorCode.CONFLICT, ex.getErrorCode());
        assertEquals(1, service.countSnapshots());
    }

    @Test
    void consistentContentPassesAndAddsCapture() {
        service.initBaseline(node.getId(), PATH, "line1", auditor);
        AuditVerifyResult result = service.verify(node.getId(), PATH, "line1");
        assertTrue(result.isConsistent());
        assertTrue(result.isChainValid());
        assertEquals(HashUtils.sha256("line1"), result.getExpectedHash());
        assertEquals(result.getExpectedHash(), result.getActualHash());
        assertEquals(2, service.history(node.getId(), PATH).size());
        assertEquals(1, operationLogs.count());
    }

    @Test
    void tamperedContentRaisesTamperAlert() {
        LogSnapshot baseline = service.initBaseline(node.getId(), PATH, "line1", auditor);
        AuditVerifyResult result = service.verify(node.getId(), PATH, "line1-modified");
        assertFalse(result.isConsistent());
        assertNotNull(result.getAlertId());

        Alert alert = alertService.require(result.getAlertId());
        assertTrue(alert instanceof TamperAlert);
        TamperAlert tamper = (TamperAlert) alert;
        assertEquals("/var/log/secure", tamper.getFilePath());
        assertEquals(baseline.getContentHash(), tamper.getExpectedHash());
        assertEquals(HashUtils.sha256("line1-modified"), tamper.getActualHash());
        assertEquals(baseline.getId(), tamper.getSnapshotId());
        assertEquals("10.0.0.1", tamper.getSourceIp());
        assertEquals(1, alertService.countOpen());
    }

    @Test
    void verifyWithoutBaselineIsRejected() {
        BizException ex = assertThrows(BizException.class,
                () -> service.verify(node.getId(), PATH, "line1"));
        assertEquals(ErrorCode.NOT_FOUND, ex.getErrorCode());
    }

    @Test
    void brokenChainIsDetectedAndAlerted() {
        service.initBaseline(node.getId(), PATH, "line1", auditor);
        service.verify(node.getId(), PATH, "line1");
        service.verify(node.getId(), PATH, "line1");
        List<LogSnapshot> chain = service.history(node.getId(), PATH);
        assertEquals(3, chain.size());

        snapshots.deleteById(chain.get(1).getId());
        assertFalse(service.verifyChain(node.getId(), PATH));

        AuditVerifyResult result = service.verify(node.getId(), PATH, "line1");
        assertTrue(result.isConsistent());
        assertFalse(result.isChainValid());
        assertNotNull(result.getAlertId());
        assertEquals("日志哈希链校验失败", alertService.require(result.getAlertId()).getTitle());
    }

    @Test
    void anonymousOperatorAndDisabledUserAreRejected() {
        BizException anonymous = assertThrows(BizException.class,
                () -> service.initBaseline(node.getId(), PATH, "line1", null));
        assertEquals(ErrorCode.UNAUTHORIZED, anonymous.getErrorCode());

        SysUser disabled = TestSupport.auditor();
        disabled.disable();
        BizException forbidden = assertThrows(BizException.class,
                () -> service.initBaseline(node.getId(), PATH, "line1", disabled));
        assertEquals(ErrorCode.FORBIDDEN, forbidden.getErrorCode());
    }

    @Test
    void unknownServerIsRejected() {
        BizException ex = assertThrows(BizException.class,
                () -> service.initBaseline("NOT-EXIST", PATH, "line1", auditor));
        assertEquals(ErrorCode.NOT_FOUND, ex.getErrorCode());
        assertThrows(BizException.class, () -> service.requireBaseline(node.getId(), PATH));
    }
}
