package com.jnu.sam.service;

import com.jnu.sam.common.TimeUtils;
import com.jnu.sam.domain.Alert;
import com.jnu.sam.domain.AlertType;
import com.jnu.sam.domain.ServerNode;
import com.jnu.sam.domain.ServerStatus;
import com.jnu.sam.domain.Severity;
import com.jnu.sam.repository.AlertRepository;
import com.jnu.sam.repository.BlockRecordRepository;
import com.jnu.sam.repository.OperationLogRepository;
import com.jnu.sam.repository.ServerNodeRepository;

import java.util.List;

/**
 * 安全运营看板。
 *
 * <p>聚合节点在线率、告警态势、阻断数量与最近告警，输出为文本看板，
 * 供控制台首页展示；接入 Web 后可复用同一套统计逻辑渲染图表。</p>
 */
public class DashboardService {

    private final ServerNodeRepository servers;
    private final AlertRepository alerts;
    private final BlockRecordRepository blocks;
    private final OperationLogRepository operationLogs;

    public DashboardService(ServerNodeRepository servers, AlertRepository alerts,
                            BlockRecordRepository blocks, OperationLogRepository operationLogs) {
        this.servers = servers;
        this.alerts = alerts;
        this.blocks = blocks;
        this.operationLogs = operationLogs;
    }

    public String render() {
        StringBuilder buffer = new StringBuilder();
        long totalServers = servers.count();
        long online = servers.countByStatus(ServerStatus.ONLINE);
        long offline = servers.countByStatus(ServerStatus.OFFLINE);

        int openAlerts = alerts.countOpen();
        int criticalOpen = 0;
        int tamperOpen = 0;
        for (Alert alert : alerts.findAll()) {
            if (!alert.isOpen()) {
                continue;
            }
            if (alert.getSeverity() == Severity.CRITICAL) {
                criticalOpen++;
            }
            if (alert.getType() == AlertType.LOG_TAMPER) {
                tamperOpen++;
            }
        }

        buffer.append("================ 安全运营看板 ================\n");
        buffer.append(String.format("监控节点：%d 个（在线 %d / 离线 %d）%n", totalServers, online, offline));
        buffer.append(String.format("未闭环告警：%d 条（严重 %d / 日志篡改 %d）%n",
                openAlerts, criticalOpen, tamperOpen));
        buffer.append(String.format("累计告警：%d 条，累计操作审计：%d 条%n",
                alerts.count(), operationLogs.count()));
        buffer.append(String.format("当前阻断 IP：%d 个%n", blocks.countActive()));
        buffer.append("----------------------------------------------\n");
        buffer.append("最近告警：\n");

        List<Alert> recent = alerts.findRecent(5);
        if (recent.isEmpty()) {
            buffer.append("  （暂无告警）\n");
        } else {
            for (Alert alert : recent) {
                String serverName = alert.getServerId();
                ServerNode node = servers.findById(alert.getServerId()).orElse(null);
                if (node != null) {
                    serverName = node.getHostname();
                }
                buffer.append(String.format("  [%s] %s | %s | %s | %s%n",
                        alert.getSeverity().getLabel(),
                        TimeUtils.format(alert.getCreatedAt()),
                        serverName,
                        alert.getType().getLabel(),
                        alert.getStatus().getLabel()));
            }
        }
        buffer.append("==============================================");
        return buffer.toString();
    }
}

