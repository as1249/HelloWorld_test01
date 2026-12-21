package com.jnu.sam.domain;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 审计报表数据对象。
 *
 * <p>由报表服务在指定时间区间内聚合告警、日志快照、阻断记录后生成，
 * 具体渲染为 HTML / CSV 的逻辑放在服务层，本对象只承载数据。</p>
 */
public class AuditReport {

    private final String id;
    private final String title;
    private final LocalDate periodStart;
    private final LocalDate periodEnd;
    private final Instant generatedAt;
    private final int totalAlerts;
    private final int openAlerts;
    private final int criticalAlerts;
    private final int tamperAlerts;
    private final int blockedIps;
    private final int snapshotCount;
    private final int chainBroken;
    private final double integrityRate;
    private final double avgAckMinutes;
    private final List<String> topServers;
    private final Map<Severity, Integer> severityCounts;

    public AuditReport(String id, String title, LocalDate periodStart, LocalDate periodEnd,
                       int totalAlerts, int openAlerts, int criticalAlerts, int tamperAlerts,
                       int blockedIps, int snapshotCount, int chainBroken, double integrityRate,
                       double avgAckMinutes, List<String> topServers,
                       Map<Severity, Integer> severityCounts) {
        this.id = id;
        this.title = title;
        this.periodStart = periodStart;
        this.periodEnd = periodEnd;
        this.generatedAt = Instant.now();
        this.totalAlerts = totalAlerts;
        this.openAlerts = openAlerts;
        this.criticalAlerts = criticalAlerts;
        this.tamperAlerts = tamperAlerts;
        this.blockedIps = blockedIps;
        this.snapshotCount = snapshotCount;
        this.chainBroken = chainBroken;
        this.integrityRate = integrityRate;
        this.avgAckMinutes = avgAckMinutes;
        this.topServers = Collections.unmodifiableList(topServers);
        this.severityCounts = Collections.unmodifiableMap(new LinkedHashMap<Severity, Integer>(severityCounts));
    }

    public String getOverview() {
        StringBuilder buffer = new StringBuilder();
        buffer.append("报表编号：").append(id).append('\n');
        buffer.append("统计周期：").append(periodStart).append(" ~ ").append(periodEnd).append('\n');
        buffer.append(String.format("告警总数：%d（未闭环 %d，严重 %d，篡改 %d）%n",
                totalAlerts, openAlerts, criticalAlerts, tamperAlerts));
        buffer.append(String.format("日志快照：%d 条，哈希链断裂：%d 条，完整性：%.1f%%%n",
                snapshotCount, chainBroken, integrityRate));
        buffer.append(String.format("当前阻断 IP：%d 个，平均确认耗时：%.1f 分钟%n",
                blockedIps, avgAckMinutes));
        buffer.append("告警级别分布：").append(severityCounts).append('\n');
        buffer.append("告警最多的节点：").append(topServers.isEmpty() ? "无" : topServers);
        return buffer.toString();
    }

    public String getId() { return id; }
    public String getTitle() { return title; }

    public LocalDate getPeriodStart() { return periodStart; }
    public LocalDate getPeriodEnd() { return periodEnd; }

    public Instant getGeneratedAt() { return generatedAt; }
    public int getTotalAlerts() { return totalAlerts; }

    public int getOpenAlerts() { return openAlerts; }
    public int getCriticalAlerts() { return criticalAlerts; }

    public int getTamperAlerts() { return tamperAlerts; }
    public int getBlockedIps() { return blockedIps; }

    public int getSnapshotCount() { return snapshotCount; }
    public int getChainBroken() { return chainBroken; }

    public double getIntegrityRate() { return integrityRate; }
    public double getAvgAckMinutes() { return avgAckMinutes; }

    public List<String> getTopServers() { return topServers; }
    public Map<Severity, Integer> getSeverityCounts() { return severityCounts; }
}
