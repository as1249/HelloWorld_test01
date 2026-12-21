package com.jnu.sam.service;

import com.jnu.sam.common.BizException;
import com.jnu.sam.common.Checks;
import com.jnu.sam.common.ErrorCode;
import com.jnu.sam.common.TimeUtils;
import com.jnu.sam.domain.Alert;
import com.jnu.sam.domain.AlertRule;
import com.jnu.sam.domain.AlertType;
import com.jnu.sam.domain.MonitorMetric;
import com.jnu.sam.domain.OperationLog;
import com.jnu.sam.domain.Permission;
import com.jnu.sam.domain.ServerNode;
import com.jnu.sam.domain.Severity;
import com.jnu.sam.domain.SysUser;
import com.jnu.sam.repository.AlertRuleRepository;
import com.jnu.sam.repository.MetricRepository;
import com.jnu.sam.repository.OperationLogRepository;
import com.jnu.sam.repository.ServerNodeRepository;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 资源监控服务。
 *
 * <p>接收 Agent 上报的指标，持久化后按规则阈值判定是否产生告警。
 * 规则匹配采用「阈值比较 + 冷却窗口」，同一节点同一规则在冷却期内只告警一次。</p>
 */
public class MonitorService {

    private final ServerNodeRepository servers;
    private final MetricRepository metrics;
    private final AlertRuleRepository rules;
    private final AlertService alertService;
    private final OperationLogRepository operationLogs;
    private final Map<String, Instant> lastAlertAt = new ConcurrentHashMap<String, Instant>();

    public MonitorService(ServerNodeRepository servers, MetricRepository metrics,
                          AlertRuleRepository rules, AlertService alertService,
                          OperationLogRepository operationLogs) {
        this.servers = servers;
        this.metrics = metrics;
        this.rules = rules;
        this.alertService = alertService;
        this.operationLogs = operationLogs;
    }

    public ServerNode registerServer(SysUser operator, String hostname, String ip, String osVersion) {
        AuthService.checkPermission(operator, Permission.SERVER_MANAGE);
        String address = Checks.requireIpv4(ip);
        if (servers.findByIp(address).isPresent()) {
            throw new BizException(ErrorCode.CONFLICT, "该 IP 已注册：" + address);
        }
        ServerNode node = ServerNode.register(hostname, address, osVersion);
        servers.save(node);
        operationLogs.save(OperationLog.of(operator, "REGISTER_SERVER", "SERVER", node.getId(),
                "注册节点 " + node.getEndpoint()));
        return node;
    }

    public ServerNode heartbeat(String serverId, String agentVersion) {
        ServerNode node = requireServer(serverId);
        node.heartbeat(agentVersion, Instant.now());
        servers.save(node);
        return node;
    }

    public MonitorMetric upload(String serverId, double cpuUsage, double memoryUsage,
                                double diskUsage, double loadAverage,
                                double netInKbps, double netOutKbps) {
        ServerNode node = requireServer(serverId);
        MonitorMetric metric = MonitorMetric.collect(node.getId(), cpuUsage, memoryUsage,
                diskUsage, loadAverage, netInKbps, netOutKbps);
        metrics.save(metric);
        if (!node.isOnline()) {
            node.heartbeat(node.getAgentVersion() == null ? "agent-1.0.0" : node.getAgentVersion(),
                    metric.getCollectedAt());
            servers.save(node);
        }
        evaluate(node, metric);
        return metric;
    }

    private void evaluate(ServerNode node, MonitorMetric metric) {
        evaluateRule(node, AlertType.METRIC_CPU, metric.getCpuUsage());
        evaluateRule(node, AlertType.METRIC_MEMORY, metric.getMemoryUsage());
        evaluateRule(node, AlertType.METRIC_DISK, metric.getDiskUsage());
    }

    private void evaluateRule(ServerNode node, AlertType type, double value) {
        for (AlertRule rule : rules.findEnabledByType(type)) {
            if (!rule.matches(value)) {
                continue;
            }
            String key = node.getId() + ":" + rule.getId();
            Instant last = lastAlertAt.get(key);
            if (last != null && Duration.between(last, Instant.now()).getSeconds() < rule.getCooldownSeconds()) {
                continue;
            }
            String detail = String.format("服务器 %s 触发规则「%s」：当前值 %.1f%%，阈值 %.1f%%",
                    node.getEndpoint(), rule.getName(), value, rule.getThreshold());
            Alert alert = Alert.create(type, rule.getSeverity(), node.getId(),
                    node.getIp(), "节点 " + node.getHostname() + " 指标超限", detail);
            alertService.raise(alert);
            lastAlertAt.put(key, Instant.now());
        }
    }

    public int detectOfflineAgents(long timeoutSeconds) {
        Instant now = Instant.now();
        int count = 0;
        for (ServerNode node : servers.findAll()) {
            if (node.isOnline() && node.heartbeatTimeout(now, timeoutSeconds)) {
                node.markOffline();
                servers.save(node);
                String detail = String.format("节点 %s 最近心跳时间 %s，已超过 %d 秒未上报",
                        node.getEndpoint(), TimeUtils.format(node.getLastHeartbeatAt()), timeoutSeconds);
                alertService.raise(Alert.create(AlertType.AGENT_OFFLINE, Severity.HIGH,
                        node.getId(), node.getIp(), "采集 Agent 心跳超时", detail));
                count++;
            }
        }
        return count;
    }

    public ServerNode requireServer(String serverId) {
        return servers.findById(Checks.requireText(serverId, "服务器 ID"))
                .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "服务器节点不存在：" + serverId));
    }

    public List<ServerNode> listServers() {
        return new ArrayList<ServerNode>(servers.findAll());
    }

    public List<MonitorMetric> recentMetrics(int limit) {
        return metrics.findRecent(limit);
    }

    public List<MonitorMetric> recentMetrics(String serverId, int limit) {
        return metrics.findRecent(Checks.requireText(serverId, "服务器 ID"), limit);
    }

    public double averageCpu(String serverId, int sampleSize) {
        List<MonitorMetric> recent = metrics.findRecent(serverId, sampleSize);
        if (recent.isEmpty()) {
            return 0D;
        }
        double sum = 0D;
        for (MonitorMetric metric : recent) {
            sum += metric.getCpuUsage();
        }
        return Math.round(sum / recent.size() * 10.0D) / 10.0D;
    }

    public long countServers() {
        return servers.count();
    }
}
