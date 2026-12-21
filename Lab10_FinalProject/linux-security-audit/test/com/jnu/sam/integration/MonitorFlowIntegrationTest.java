package com.jnu.sam.integration;

import com.jnu.sam.domain.Alert;
import com.jnu.sam.domain.AlertType;
import com.jnu.sam.domain.AuditReport;
import com.jnu.sam.domain.ServerNode;
import com.jnu.sam.domain.Severity;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 指标上报 → 规则判定 → 告警通知 → 报表 的跨模块链路。 */
class MonitorFlowIntegrationTest {

    private IntegrationFixture fx;

    @BeforeEach
    void setUp() {
        fx = new IntegrationFixture();
    }

    @Test
    void thresholdAlertReachesNotifierAndReport() {
        ServerNode node = fx.registerAndHeartbeat("web-01");
        fx.monitor.upload(node.getId(), 91.5, 50, 60, 1.0, 100, 100);
        assertEquals(1, fx.alertService.countOpen());
        assertEquals(1, fx.recording.messages.size());
        assertTrue(fx.recording.messages.get(0).getTitle().contains("CPU"));
        AuditReport report = fx.report.generate(LocalDate.now(), LocalDate.now());
        assertEquals(1, report.getTotalAlerts());
        assertEquals(1, report.getSeverityCounts().get(Severity.HIGH));
        assertTrue(report.getTopServers().contains("web-01(1)"));
        assertTrue(fx.dashboard.render().contains("web-01"));
    }

    @Test
    void cooldownSuppressesDuplicateNotifications() {
        ServerNode node = fx.registerAndHeartbeat("web-01");
        fx.monitor.upload(node.getId(), 90, 50, 60, 1.0, 100, 100);
        fx.monitor.upload(node.getId(), 95, 50, 60, 1.0, 100, 100);
        assertEquals(1, fx.alertService.countOpen());
        assertEquals(1, fx.recording.messages.size());
        assertEquals(1, fx.report.generate(LocalDate.now(), LocalDate.now()).getTotalAlerts());
    }

    @Test
    void offlineDetectionProducesAlertAndDashboardState() {
        ServerNode node = fx.registerAndHeartbeat("web-01");
        node.heartbeat("agent-1.2.0", Instant.now().minusSeconds(1000));
        fx.servers.save(node);
        assertEquals(1, fx.monitor.detectOfflineAgents(60));
        assertFalse(node.isOnline());
        assertEquals(1, fx.alertService.countBySeverity(Severity.HIGH));
        assertEquals(AlertType.AGENT_OFFLINE, fx.alerts.findAll().get(0).getType());
        assertTrue(fx.dashboard.render().contains("离线 1"));
    }

    @Test
    void resolvingAlertUpdatesOpenAlertReport() {
        ServerNode node = fx.registerAndHeartbeat("web-01");
        fx.monitor.upload(node.getId(), 91, 50, 60, 1.0, 100, 100);
        Alert alert = fx.alerts.findAll().get(0);
        fx.alertService.resolve(alert.getId(), fx.auditor, "已扩容处理");
        AuditReport report = fx.report.generate(LocalDate.now(), LocalDate.now());
        assertEquals(1, report.getTotalAlerts());
        assertEquals(0, report.getOpenAlerts());
        assertEquals(2, fx.operationLogs.count());
        assertNotNull(alert.getResolvedAt());
    }
}
