package com.jnu.sam.service;

import com.jnu.sam.TestSupport;
import com.jnu.sam.domain.Alert;
import com.jnu.sam.domain.AlertType;
import com.jnu.sam.domain.BlockRecord;
import com.jnu.sam.domain.OperationLog;
import com.jnu.sam.domain.ServerNode;
import com.jnu.sam.domain.Severity;
import com.jnu.sam.repository.AlertRepository;
import com.jnu.sam.repository.BlockRecordRepository;
import com.jnu.sam.repository.OperationLogRepository;
import com.jnu.sam.repository.ServerNodeRepository;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

class DashboardServiceTest {

    @Test
    void dashboardShowsCountsAndRecentAlerts() {
        ServerNodeRepository servers = new ServerNodeRepository();
        AlertRepository alerts = new AlertRepository();
        BlockRecordRepository blocks = new BlockRecordRepository();
        OperationLogRepository operationLogs = new OperationLogRepository();

        ServerNode node = ServerNode.register("web-01", "10.0.0.1", "CentOS");
        node.heartbeat("agent-1.0", null);
        servers.save(node);
        alerts.save(Alert.create(AlertType.METRIC_CPU, Severity.HIGH, node.getId(), node.getIp(),
                "CPU 超限", "detail"));
        blocks.save(BlockRecord.create("203.0.113.9", "扫描", TestSupport.auditor(), null, "IPT-1", 3600));
        operationLogs.save(OperationLog.system("TEST", "detail"));

        DashboardService dashboard = new DashboardService(servers, alerts, blocks, operationLogs);
        String text = dashboard.render();
        assertTrue(text.contains("安全运营看板"));
        assertTrue(text.contains("监控节点：1 个"));
        assertTrue(text.contains("在线 1"));
        assertTrue(text.contains("未闭环告警：1 条"));
        assertTrue(text.contains("当前阻断 IP：1 个"));
        assertTrue(text.contains("web-01"));
    }

    @Test
    void dashboardHandlesEmptyState() {
        DashboardService dashboard = new DashboardService(new ServerNodeRepository(),
                new AlertRepository(), new BlockRecordRepository(), new OperationLogRepository());
        String text = dashboard.render();
        assertTrue(text.contains("监控节点：0 个"));
        assertTrue(text.contains("暂无告警"));
    }
}
