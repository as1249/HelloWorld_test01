package com.jnu.sam.integration;

import com.jnu.sam.domain.Alert;
import com.jnu.sam.domain.AlertType;
import com.jnu.sam.domain.Severity;
import com.jnu.sam.domain.ServerNode;
import com.jnu.sam.service.AlertService;
import com.jnu.sam.service.notify.CompositeNotifier;
import com.jnu.sam.service.notify.NotificationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 告警服务与组合通知器的集成：级别过滤、多渠道、失败重试。 */
class NotificationIntegrationTest {

    private IntegrationFixture fx;

    @BeforeEach
    void setUp() {
        fx = new IntegrationFixture();
    }

    @Test
    void highSeverityAlertIsSentAndRetriedAfterChannelRecovers() {
        fx.recording.result = false;
        Alert alert = fx.alertService.raise(Alert.create(AlertType.METRIC_CPU, Severity.HIGH,
                "SRV-1", "10.0.0.1", "CPU 超限", "detail"));
        assertEquals(1, fx.recording.messages.size());
        assertEquals(1, fx.notifier.pendingRetry());
        assertEquals(0, fx.notifier.retryFailed());

        fx.recording.result = true;
        assertEquals(1, fx.notifier.retryFailed());
        assertEquals(0, fx.notifier.pendingRetry());
        assertTrue(fx.alertService.listOpen().contains(alert));
    }

    @Test
    void lowSeverityAlertDoesNotNotify() {
        Alert alert = fx.alertService.raise(Alert.create(AlertType.METRIC_CPU, Severity.LOW,
                "SRV-1", "10.0.0.1", "CPU 提醒", "detail"));
        assertTrue(fx.recording.messages.isEmpty());
        assertEquals(0, fx.notifier.pendingRetry());
        assertTrue(fx.alertService.listOpen().contains(alert));
    }

    @Test
    void compositeSucceedsWhenSecondChannelWorks() {
        IntegrationFixture.RecordingNotifier failing = new IntegrationFixture.RecordingNotifier();
        failing.result = false;
        IntegrationFixture.RecordingNotifier success = new IntegrationFixture.RecordingNotifier();
        CompositeNotifier composite = new CompositeNotifier(
                Arrays.<NotificationService>asList(failing, success));
        AlertService alertService = new AlertService(fx.alerts, composite, fx.operationLogs);

        alertService.raise(Alert.create(AlertType.METRIC_CPU, Severity.MEDIUM,
                "SRV-1", "10.0.0.1", "内存超限", "detail"));
        assertEquals(1, failing.messages.size());
        assertEquals(1, success.messages.size());
        assertEquals(1, composite.getDeliveredCount());
        assertEquals(0, composite.pendingRetry());
    }

    @Test
    void tamperAlertNotificationContainsHashes() {
        ServerNode node = fx.registerAndHeartbeat("web-01");
        fx.logAudit.initBaseline(node.getId(), "/var/log/secure", "line1", fx.auditor);
        fx.logAudit.verify(node.getId(), "/var/log/secure", "line1-tampered");
        assertFalse(fx.recording.messages.isEmpty());
        String content = fx.recording.messages.get(0).getContent();
        assertTrue(content.contains("SHA-256"));
        assertTrue(content.contains("严重") || content.contains("/var/log/secure"));
    }
}
