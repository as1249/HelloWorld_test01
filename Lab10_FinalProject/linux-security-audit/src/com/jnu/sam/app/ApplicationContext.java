package com.jnu.sam.app;

import com.jnu.sam.domain.AlertRule;
import com.jnu.sam.domain.AlertType;
import com.jnu.sam.domain.Role;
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
import com.jnu.sam.service.notify.ConsoleNotifier;
import com.jnu.sam.service.notify.DingTalkNotifier;
import com.jnu.sam.service.notify.EmailNotifier;
import com.jnu.sam.service.notify.NotificationService;

import java.util.ArrayList;
import java.util.List;

/**
 * 应用装配上下文。
 *
 * <p>采用「手工依赖注入」替代框架：在构造函数中自底向上装配仓储、网关与服务，
 * 让模块依赖关系一目了然，也便于实验环境下直接运行。真实项目可替换为
 * Spring 的组件扫描，业务代码无需改动。</p>
 */
public final class ApplicationContext {

    private final UserRepository users;
    private final ServerNodeRepository servers;
    private final MetricRepository metrics;
    private final LogSnapshotRepository snapshots;
    private final AlertRepository alerts;
    private final OperationLogRepository operationLogs;
    private final BlockRecordRepository blocks;
    private final AlertRuleRepository rules;

    private final CompositeNotifier notifier;
    private final MockFirewallGateway firewall;

    private final AuthService authService;
    private final AlertService alertService;
    private final MonitorService monitorService;
    private final LogAuditService logAuditService;
    private final BlockService blockService;
    private final ReportService reportService;
    private final DashboardService dashboardService;

    private ApplicationContext() {
        this.users = new UserRepository();
        this.servers = new ServerNodeRepository();
        this.metrics = new MetricRepository();
        this.snapshots = new LogSnapshotRepository();
        this.alerts = new AlertRepository();
        this.operationLogs = new OperationLogRepository();
        this.blocks = new BlockRecordRepository();
        this.rules = new AlertRuleRepository();

        List<NotificationService> channels = new ArrayList<NotificationService>();
        channels.add(new ConsoleNotifier());
        channels.add(new DingTalkNotifier("", true));
        List<String> recipients = new ArrayList<String>();
        recipients.add("sec-audit@example.com");
        channels.add(new EmailNotifier(recipients, true));
        this.notifier = new CompositeNotifier(channels);
        this.firewall = new MockFirewallGateway();

        this.authService = new AuthService(users, operationLogs);
        this.alertService = new AlertService(alerts, notifier, operationLogs);
        this.monitorService = new MonitorService(servers, metrics, rules, alertService, operationLogs);
        this.logAuditService = new LogAuditService(snapshots, servers, alertService, operationLogs);
        this.blockService = new BlockService(blocks, firewall, alertService, operationLogs);
        this.reportService = new ReportService(alerts, snapshots, blocks, servers);
        this.dashboardService = new DashboardService(servers, alerts, blocks, operationLogs);
    }

    public static ApplicationContext bootstrap() {
        ApplicationContext context = new ApplicationContext();
        context.seed();
        return context;
    }

    private void seed() {
        users.save(SysUser.create("admin", "系统管理员", Role.ADMIN, "Admin@123"));
        users.save(SysUser.create("auditor", "安全审计员", Role.AUDITOR, "Audit@123"));

        rules.save(AlertRule.metricRule("CPU 使用率告警", AlertType.METRIC_CPU,
                Severity.HIGH, 85D, 300L));
        rules.save(AlertRule.metricRule("内存使用率告警", AlertType.METRIC_MEMORY,
                Severity.HIGH, 90D, 300L));
        rules.save(AlertRule.metricRule("磁盘使用率告警", AlertType.METRIC_DISK,
                Severity.CRITICAL, 90D, 600L));
    }

    public UserRepository getUsers() { return users; }
    public ServerNodeRepository getServers() { return servers; }

    public MetricRepository getMetrics() { return metrics; }
    public LogSnapshotRepository getSnapshots() { return snapshots; }

    public AlertRepository getAlerts() { return alerts; }
    public OperationLogRepository getOperationLogs() { return operationLogs; }

    public BlockRecordRepository getBlocks() { return blocks; }
    public AlertRuleRepository getRules() { return rules; }

    public CompositeNotifier getNotifier() { return notifier; }
    public MockFirewallGateway getFirewall() { return firewall; }

    public AuthService getAuthService() { return authService; }
    public AlertService getAlertService() { return alertService; }

    public MonitorService getMonitorService() { return monitorService; }
    public LogAuditService getLogAuditService() { return logAuditService; }

    public BlockService getBlockService() { return blockService; }
    public ReportService getReportService() { return reportService; }

    public DashboardService getDashboardService() { return dashboardService; }
}
