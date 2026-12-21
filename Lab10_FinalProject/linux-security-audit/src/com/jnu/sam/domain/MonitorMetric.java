package com.jnu.sam.domain;

import com.jnu.sam.common.Checks;
import com.jnu.sam.common.Ids;

import java.time.Instant;

/**
 * 服务器资源监控指标快照。
 *
 * <p>由 Agent 定时上报，包含 CPU、内存、磁盘使用率与负载等指标。
 * 使用率统一以百分比（0-100）表示，便于与告警规则阈值直接比较。</p>
 */
public class MonitorMetric {

    private final String id;
    private final String serverId;
    private final double cpuUsage;
    private final double memoryUsage;
    private final double diskUsage;
    private final double loadAverage;
    private final double netInKbps;
    private final double netOutKbps;
    private final Instant collectedAt;

    private MonitorMetric(String id, String serverId, double cpuUsage, double memoryUsage,
                          double diskUsage, double loadAverage, double netInKbps,
                          double netOutKbps, Instant collectedAt) {
        this.id = id;
        this.serverId = serverId;
        this.cpuUsage = cpuUsage;
        this.memoryUsage = memoryUsage;
        this.diskUsage = diskUsage;
        this.loadAverage = loadAverage;
        this.netInKbps = netInKbps;
        this.netOutKbps = netOutKbps;
        this.collectedAt = collectedAt;
    }

    public static MonitorMetric collect(String serverId, double cpuUsage, double memoryUsage,
                                        double diskUsage, double loadAverage,
                                        double netInKbps, double netOutKbps) {
        String server = Checks.requireText(serverId, "服务器 ID");
        Checks.requireRange(cpuUsage, 0, 100, "CPU 使用率");
        Checks.requireRange(memoryUsage, 0, 100, "内存使用率");
        Checks.requireRange(diskUsage, 0, 100, "磁盘使用率");
        Checks.requireRange(loadAverage, 0, 1000, "系统负载");
        Checks.require(netInKbps >= 0 && netOutKbps >= 0, "网络流量不能为负数");
        return new MonitorMetric(Ids.next("MET"), server, cpuUsage, memoryUsage,
                diskUsage, loadAverage, netInKbps, netOutKbps, Instant.now());
    }

    public double maxUsage() {
        return Math.max(cpuUsage, Math.max(memoryUsage, diskUsage));
    }

    public String getUsageSummary() { return String.format("CPU %.1f%% / 内存 %.1f%% / 磁盘 %.1f%%", cpuUsage, memoryUsage, diskUsage); }
    public String getId() { return id; }

    public String getServerId() { return serverId; }
    public double getCpuUsage() { return cpuUsage; }

    public double getMemoryUsage() { return memoryUsage; }
    public double getDiskUsage() { return diskUsage; }

    public double getLoadAverage() { return loadAverage; }
    public double getNetInKbps() { return netInKbps; }

    public double getNetOutKbps() { return netOutKbps; }
    public Instant getCollectedAt() { return collectedAt; }

    @Override
    public String toString() {
        return getUsageSummary();
    }
}
