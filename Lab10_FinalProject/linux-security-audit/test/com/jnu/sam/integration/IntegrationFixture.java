package com.jnu.sam.integration;

import com.jnu.sam.TestSupport;
import com.jnu.sam.domain.AlertRule;
import com.jnu.sam.domain.AlertType;
import com.jnu.sam.domain.ServerNode;
import com.jnu.sam.domain.Severity;
import com.jnu.sam.domain.SysUser;
import com.jnu.sam.repository.AlertRepository;
import com.jnu.sam.repository.AlertRuleRepository;
import com.jnu.sam.repository.BlockRecordRepository;
import com.jnu.sam.repository.LogSnapshotRepository;
import com.jnu.sam.repository.MetricRepository;
import com.jnu.sam.repository.OperationLogRepository;
import com.jnu.sam.repository.ServerNodeRepository;
import com.jnu.sam.repository.UserRepository;
import com.jnu.sam.service.AlertService;
import com.jnu.sam.service.AuthService;
import com.jnu.sam.service.BlockService;
import com.jnu.sam.service.DashboardService;
import com.jnu.sam.service.LogAuditService;
import com.jnu.sam.service.MonitorService;
import com.jnu.sam.service.ReportService;
import com.jnu.sam.service.firewall.MockFirewallGateway;
import com.jnu.sam.service.notify.CompositeNotifier;
import com.jnu.sam.service.notify.NotificationMessage;
import com.jnu.sam.service.notify.NotificationService;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** 集成测试上下文：真实仓储 + 真实服务 + 可观察的通知替身 + 模拟防火墙。 */
public final class IntegrationFixture {

    public final UserRepository users = new UserRepository();
    public final ServerNodeRepository servers = new ServerNodeRepository();
    public final MetricRepository metrics = new MetricRepository();
    public final LogSnapshotRepository snapshots = new LogSnapshotRepository();
    public final AlertRepository alerts = new AlertRepository();
    public final OperationLogRepository operationLogs = new OperationLogRepository();
    public final BlockRecordRepository blocks = new BlockRecordRepository();
    public final AlertRuleRepository rules = new AlertRuleRepository();
    public final MockFirewallGateway firewall = new MockFirewallGateway();
    public final RecordingNotifier recording = new RecordingNotifier();
    public final CompositeNotifier notifier =
            new CompositeNotifier(Collections.<NotificationService>singletonList(recording));
    public final AuthService auth;
    public final AlertService alertService;
    public final MonitorService monitor;
    public final LogAuditService logAudit;
    public final BlockService block;
    public final ReportService report;
    public final DashboardService dashboard;
    public final SysUser admin;
    public final SysUser auditor;

    private int hostSeq;

    public IntegrationFixture() {
        auth = new AuthService(users, operationLogs);
        alertService = new AlertService(alerts, notifier, operationLogs);
        monitor = new MonitorService(servers, metrics, rules, alertService, operationLogs);
        logAudit = new LogAuditService(snapshots, servers, alertService, operationLogs);
        block = new BlockService(blocks, firewall, alertService, operationLogs);
        report = new ReportService(alerts, snapshots, blocks, servers);
        dashboard = new DashboardService(servers, alerts, blocks, operationLogs);

        admin = users.save(TestSupport.admin());
        auditor = users.save(TestSupport.auditor());
        rules.save(AlertRule.metricRule("CPU 使用率告警", AlertType.METRIC_CPU, Severity.HIGH, 85D, 300L));
        rules.save(AlertRule.metricRule("内存使用率告警", AlertType.METRIC_MEMORY, Severity.HIGH, 90D, 300L));
        rules.save(AlertRule.metricRule("磁盘使用率告警", AlertType.METRIC_DISK, Severity.CRITICAL, 90D, 600L));
    }

    public ServerNode registerAndHeartbeat(String hostname) {
        hostSeq++;
        ServerNode node = monitor.registerServer(admin, hostname, "10.0.0." + hostSeq, "CentOS 7.9");
        monitor.heartbeat(node.getId(), "agent-1.2.0");
        return node;
    }

    /** 记录收到的通知，可切换成功/失败以模拟渠道故障。 */
    public static final class RecordingNotifier implements NotificationService {
        public final List<NotificationMessage> messages = new ArrayList<NotificationMessage>();
        public boolean result = true;

        @Override
        public String channel() {
            return "recording";
        }

        @Override
        public boolean send(NotificationMessage message) {
            messages.add(message);
            return result;
        }
    }
}
