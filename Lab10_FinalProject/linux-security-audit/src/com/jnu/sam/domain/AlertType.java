package com.jnu.sam.domain;

/**
 * 告警类型。
 *
 * <p>编码用于报表与规则匹配，展示名用于界面。日志篡改类告警是本系统的
 * 核心告警类型，其余为资源监控类告警。</p>
 */
public enum AlertType {

    LOG_TAMPER("LOG", "日志篡改"),
    METRIC_CPU("CPU", "CPU 使用率超限"),
    METRIC_MEMORY("MEM", "内存使用率超限"),
    METRIC_DISK("DISK", "磁盘使用率超限"),
    AGENT_OFFLINE("AGENT", "采集 Agent 离线"),
    LOGIN_ANOMALY("AUTH", "异常登录");

    private final String code;
    private final String label;

    AlertType(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() { return code; }
    public String getLabel() { return label; }

    public boolean isMetric() { return this == METRIC_CPU || this == METRIC_MEMORY || this == METRIC_DISK; }
}
