package com.jnu.sam.domain;

import com.jnu.sam.TestSupport;
import com.jnu.sam.common.BizException;
import com.jnu.sam.common.ErrorCode;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AlertTest {

    @Test
    void newAlertIsOpenAndSummarized() {
        Alert alert = Alert.create(AlertType.LOG_TAMPER, Severity.HIGH, "S1", "10.0.0.1", "标题", "详情");
        assertEquals(AlertStatus.OPEN, alert.getStatus());
        assertTrue(alert.isOpen());
        assertEquals(AlertType.LOG_TAMPER, alert.getType());
        assertEquals(Severity.HIGH, alert.getSeverity());
        assertTrue(alert.getSummary().contains("日志篡改"));
        assertTrue(alert.getSummary().contains("10.0.0.1"));
        assertEquals("标题", alert.getTitle());
        assertEquals("详情", alert.getDetail());
    }

    @Test
    void blankTitleOrNullTypeIsRejected() {
        assertThrows(BizException.class, () -> Alert.create(AlertType.METRIC_CPU, Severity.LOW,
                "S1", null, " ", "detail"));
        assertThrows(BizException.class, () -> Alert.create(null, Severity.LOW,
                "S1", null, "title", "detail"));
        assertThrows(BizException.class, () -> Alert.create(AlertType.METRIC_CPU, null,
                "S1", null, "title", "detail"));
    }

    @Test
    void acknowledgeAndResolveFlow() {
        SysUser auditor = TestSupport.auditor();
        Alert alert = Alert.create(AlertType.METRIC_CPU, Severity.HIGH, "S1", "10.0.0.1", "CPU", "detail");
        alert.acknowledge(auditor);
        assertEquals(AlertStatus.ACKNOWLEDGED, alert.getStatus());
        assertEquals("审计员", alert.getAcknowledgedBy());
        assertNotNull(alert.getAcknowledgedAt());
        alert.resolve(auditor, "已处理");
        assertEquals(AlertStatus.RESOLVED, alert.getStatus());
        assertEquals("已处理", alert.getResolution());
        assertNotNull(alert.getResolvedAt());
        assertFalse(alert.isOpen());
    }

    @Test
    void illegalStateTransitionsAreRejected() {
        SysUser auditor = TestSupport.auditor();
        Alert alert = Alert.create(AlertType.METRIC_CPU, Severity.HIGH, "S1", null, "CPU", "detail");
        alert.acknowledge(auditor);
        BizException duplicateAck = assertThrows(BizException.class, () -> alert.acknowledge(auditor));
        assertEquals(ErrorCode.ILLEGAL_STATE, duplicateAck.getErrorCode());
        alert.resolve(auditor, "done");
        assertThrows(BizException.class, () -> alert.resolve(auditor, "again"));
        assertThrows(BizException.class, () -> alert.ignore(auditor, "again"));
    }

    @Test
    void ignoreClosesAlert() {
        SysUser auditor = TestSupport.auditor();
        Alert alert = Alert.create(AlertType.AGENT_OFFLINE, Severity.MEDIUM, "S1", null, "离线", "detail");
        alert.ignore(auditor, "误报");
        assertEquals(AlertStatus.IGNORED, alert.getStatus());
        assertFalse(alert.isOpen());
        assertEquals("误报", alert.getResolution());
        assertThrows(BizException.class, () -> alert.acknowledge(auditor));
    }

    @Test
    void requireCloseNote() {
        SysUser auditor = TestSupport.auditor();
        Alert alert = Alert.create(AlertType.METRIC_MEMORY, Severity.LOW, "S1", null, "内存", "detail");
        assertThrows(BizException.class, () -> alert.resolve(auditor, " "));
        assertThrows(BizException.class, () -> alert.ignore(auditor, " "));
    }

    @Test
    void tamperAlertCarriesHashes() {
        TamperAlert alert = TamperAlert.create("S1", "10.0.0.1", "/var/log/secure",
                "expected", "actual", "SNAP-1", Severity.CRITICAL);
        assertEquals(AlertType.LOG_TAMPER, alert.getType());
        assertEquals(Severity.CRITICAL, alert.getSeverity());
        assertEquals("/var/log/secure", alert.getFilePath());
        assertEquals("expected", alert.getExpectedHash());
        assertEquals("actual", alert.getActualHash());
        assertEquals("SNAP-1", alert.getSnapshotId());
        assertTrue(alert.getDetail().contains("expected"));
        assertTrue(alert.getDetail().contains("actual"));
        assertTrue(alert.isOpen());
    }
}
