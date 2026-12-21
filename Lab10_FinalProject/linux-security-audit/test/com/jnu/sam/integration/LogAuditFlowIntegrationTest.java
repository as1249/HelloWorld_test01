package com.jnu.sam.integration;

import com.jnu.sam.domain.Alert;
import com.jnu.sam.domain.AuditReport;
import com.jnu.sam.domain.AuditVerifyResult;
import com.jnu.sam.domain.BlockRecord;
import com.jnu.sam.domain.LogSnapshot;
import com.jnu.sam.domain.ServerNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 日志审计 → 告警 → 阻断 → 报表 的跨模块链路。 */
class LogAuditFlowIntegrationTest {

    private static final String PATH = "/var/log/secure";
    private IntegrationFixture fx;

    @BeforeEach
    void setUp() {
        fx = new IntegrationFixture();
    }

    @Test
    void tamperFlowFromBaselineToBlockAndReport() {
        ServerNode node = fx.registerAndHeartbeat("web-01");
        fx.logAudit.initBaseline(node.getId(), PATH, "line1", fx.auditor);

        AuditVerifyResult result = fx.logAudit.verify(node.getId(), PATH, "line1-tampered");
        assertFalse(result.isConsistent());
        assertNotNull(result.getAlertId());

        Alert alert = fx.alertService.require(result.getAlertId());
        assertEquals("日志篡改", alert.getType().getLabel());
        assertEquals(1, fx.recording.messages.size());

        BlockRecord block = fx.block.blockAlertSource(alert.getId(), fx.auditor);
        assertEquals(alert.getSourceIp(), block.getIp());
        assertTrue(fx.firewall.isBlocked(block.getIp()));

        AuditReport report = fx.report.generate(LocalDate.now(), LocalDate.now());
        assertEquals(1, report.getTotalAlerts());
        assertEquals(1, report.getTamperAlerts());
        assertEquals(1, report.getBlockedIps());
        assertEquals(2, report.getSnapshotCount());
        assertEquals(100.0D, report.getIntegrityRate(), 0.01D);
        assertTrue(fx.dashboard.render().contains("日志篡改"));
    }

    @Test
    void consistentVerificationDoesNotRaiseAlertOrNotify() {
        ServerNode node = fx.registerAndHeartbeat("web-01");
        fx.logAudit.initBaseline(node.getId(), PATH, "line1", fx.auditor);
        AuditVerifyResult result = fx.logAudit.verify(node.getId(), PATH, "line1");
        assertTrue(result.isConsistent());
        assertTrue(result.isChainValid());
        assertEquals(0, fx.alertService.countOpen());
        assertTrue(fx.recording.messages.isEmpty());
        assertEquals(2, fx.report.generate(LocalDate.now(), LocalDate.now()).getSnapshotCount());
    }

    @Test
    void brokenChainAlertIsAggregatedInReport() {
        ServerNode node = fx.registerAndHeartbeat("web-01");
        fx.logAudit.initBaseline(node.getId(), PATH, "line1", fx.auditor);
        fx.logAudit.verify(node.getId(), PATH, "line1");
        fx.logAudit.verify(node.getId(), PATH, "line1");
        List<LogSnapshot> chain = fx.logAudit.history(node.getId(), PATH);
        fx.snapshots.deleteById(chain.get(1).getId());

        AuditVerifyResult result = fx.logAudit.verify(node.getId(), PATH, "line1");
        assertFalse(result.isChainValid());
        assertNotNull(result.getAlertId());
        assertEquals("日志哈希链校验失败", fx.alertService.require(result.getAlertId()).getTitle());

        AuditReport report = fx.report.generate(LocalDate.now(), LocalDate.now());
        assertTrue(report.getChainBroken() > 0);
        assertTrue(report.getIntegrityRate() < 100.0D);
        assertEquals(1, report.getTamperAlerts());
    }

    @Test
    void manualBlockAndUnblockUpdateReport() {
        fx.registerAndHeartbeat("web-01");
        fx.block.block("203.0.113.9", "端口扫描", fx.auditor, null);
        assertEquals(1, fx.report.generate(LocalDate.now(), LocalDate.now()).getBlockedIps());

        fx.block.unblock("203.0.113.9", fx.auditor);
        AuditReport report = fx.report.generate(LocalDate.now(), LocalDate.now());
        assertEquals(0, report.getBlockedIps());
        assertFalse(fx.firewall.isBlocked("203.0.113.9"));
    }
}
