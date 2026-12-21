package com.jnu.sam.service;

import com.jnu.sam.TestSupport;
import com.jnu.sam.common.BizException;
import com.jnu.sam.common.ErrorCode;
import com.jnu.sam.domain.AlertRule;
import com.jnu.sam.domain.AlertType;
import com.jnu.sam.domain.MonitorMetric;
import com.jnu.sam.domain.ServerNode;
import com.jnu.sam.domain.Severity;
import com.jnu.sam.domain.SysUser;
import com.jnu.sam.repository.AlertRepository;
import com.jnu.sam.repository.AlertRuleRepository;
import com.jnu.sam.repository.MetricRepository;
import com.jnu.sam.repository.OperationLogRepository;
import com.jnu.sam.repository.ServerNodeRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MonitorServiceTest {

    private ServerNodeRepository servers;
    private MetricRepository metrics;
    private AlertRepository alerts;
    private AlertService alertService;
    private MonitorService monitor;
    private SysUser admin;
    private SysUser auditor;

    @BeforeEach
    void setUp() {
        servers = new ServerNodeRepository();
        metrics = new MetricRepository();
        AlertRuleRepository rules = new AlertRuleRepository();
        alerts = new AlertRepository();
        OperationLogRepository operationLogs = new OperationLogRepository();
        alertService = new AlertService(alerts, TestSupport.noopNotifier(), operationLogs);
        monitor = new MonitorService(servers, metrics, rules, alertService, operationLogs);
        rules.save(AlertRule.metricRule("CPU", AlertType.METRIC_CPU, Severity.HIGH, 85D, 300L));
        rules.save(AlertRule.metricRule("内存", AlertType.METRIC_MEMORY, Severity.HIGH, 90D, 300L));
        rules.save(AlertRule.metricRule("磁盘", AlertType.METRIC_DISK, Severity.CRITICAL, 90D, 600L));
        admin = TestSupport.admin();
        auditor = TestSupport.auditor();
    }

    @Test
    void registerServerAndRejectDuplicateIp() {
        ServerNode node = monitor.registerServer(admin, "web-01", "10.0.0.1", "CentOS 7.9");
        assertEquals(1, monitor.countServers());
        assertFalse(node.isOnline());
        BizException duplicate = assertThrows(BizException.class,
                () -> monitor.registerServer(admin, "web-02", "10.0.0.1", "Ubuntu"));
        assertEquals(ErrorCode.CONFLICT, duplicate.getErrorCode());
    }

    @Test
    void auditorCannotRegisterServer() {
        BizException ex = assertThrows(BizException.class,
                () -> monitor.registerServer(auditor, "web-01", "10.0.0.1", "CentOS"));
        assertEquals(ErrorCode.FORBIDDEN, ex.getErrorCode());
    }

    @Test
    void heartbeatMarksNodeOnline() {
        ServerNode node = monitor.registerServer(admin, "web-01", "10.0.0.1", "CentOS");
        monitor.heartbeat(node.getId(), "agent-1.2.0");
        assertEquals("agent-1.2.0", node.getAgentVersion());
        assertTrue(node.isOnline());
    }

    @Test
    void normalMetricDoesNotRaiseAlert() {
        ServerNode node = monitor.registerServer(admin, "web-01", "10.0.0.1", "CentOS");
        MonitorMetric metric = monitor.upload(node.getId(), 40, 50, 60, 1.0, 100, 100);
        assertEquals(40D, metric.getCpuUsage());
        assertEquals(0, alertService.countOpen());
        assertEquals(1, monitor.recentMetrics(10).size());
        assertTrue(servers.findById(node.getId()).get().isOnline());
    }

    @Test
    void highCpuRaisesAlertOnlyOnceWithinCooldown() {
        ServerNode node = monitor.registerServer(admin, "web-01", "10.0.0.1", "CentOS");
        monitor.upload(node.getId(), 90, 50, 60, 1.0, 100, 100);
        monitor.upload(node.getId(), 95, 50, 60, 1.0, 100, 100);
        assertEquals(1, alertService.countOpen());
        assertEquals(AlertType.METRIC_CPU, alerts.findAll().get(0).getType());
        assertEquals(Severity.HIGH, alerts.findAll().get(0).getSeverity());
    }

    @Test
    void diskAndMemoryRulesUseTheirOwnThresholds() {
        ServerNode node = monitor.registerServer(admin, "db-01", "10.0.0.2", "Ubuntu");
        monitor.upload(node.getId(), 10, 95, 95, 1.0, 100, 100);
        assertEquals(2, alertService.countOpen());
        assertTrue(alerts.findByType(AlertType.METRIC_DISK).size() == 1);
        assertTrue(alerts.findByType(AlertType.METRIC_MEMORY).size() == 1);
    }

    @Test
    void offlineAgentIsDetectedAndAlerted() {
        ServerNode node = monitor.registerServer(admin, "web-01", "10.0.0.1", "CentOS");
        node.heartbeat("agent-1.2.0", Instant.now().minusSeconds(1000));
        servers.save(node);
        assertEquals(1, monitor.detectOfflineAgents(60));
        assertFalse(node.isOnline());
        assertEquals(AlertType.AGENT_OFFLINE, alerts.findAll().get(0).getType());
    }

    @Test
    void invalidMetricValuesAreRejected() {
        ServerNode node = monitor.registerServer(admin, "web-01", "10.0.0.1", "CentOS");
        assertThrows(BizException.class,
                () -> monitor.upload(node.getId(), 101, 50, 60, 1.0, 100, 100));
        assertThrows(BizException.class,
                () -> monitor.upload(node.getId(), 50, -1, 60, 1.0, 100, 100));
        assertThrows(BizException.class,
                () -> monitor.upload(node.getId(), 50, 50, 60, 1.0, -1, 100));
        assertEquals(0, metrics.count());
    }

    @Test
    void averageCpuIsComputedOverSamples() {
        ServerNode node = monitor.registerServer(admin, "web-01", "10.0.0.1", "CentOS");
        monitor.upload(node.getId(), 10, 50, 60, 1.0, 100, 100);
        monitor.upload(node.getId(), 20, 50, 60, 1.0, 100, 100);
        monitor.upload(node.getId(), 30, 50, 60, 1.0, 100, 100);
        assertEquals(20D, monitor.averageCpu(node.getId(), 3), 0.01D);
        assertEquals(1, monitor.recentMetrics(node.getId(), 1).size());
    }

    @Test
    void unknownServerIsRejected() {
        BizException ex = assertThrows(BizException.class,
                () -> monitor.upload("NOPE", 10, 10, 10, 1, 1, 1));
        assertEquals(ErrorCode.NOT_FOUND, ex.getErrorCode());
        assertThrows(BizException.class, () -> monitor.requireServer("NOPE"));
    }
}
