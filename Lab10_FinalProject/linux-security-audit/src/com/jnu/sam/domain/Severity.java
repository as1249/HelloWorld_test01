package com.jnu.sam.domain;

/**
 * 告警严重级别。
 *
 * <p>级别越高，通知渠道越多、处置时限越短。报表中的「严重告警数」统计
 * {@link #HIGH} 与 {@link #CRITICAL} 两级。</p>
 */
public enum Severity {

    LOW(1, "低"),
    MEDIUM(2, "中"),
    HIGH(3, "高"),
    CRITICAL(4, "严重");

    private final int weight;
    private final String label;

    Severity(int weight, String label) {
        this.weight = weight;
        this.label = label;
    }

    public int getWeight() { return weight; }
    public String getLabel() { return label; }

    public boolean atLeast(Severity other) {
        return other != null && weight >= other.weight;
    }

    public static Severity fromWeight(int weight) {
        for (Severity severity : values()) {
            if (severity.weight == weight) {
                return severity;
            }
        }
        throw new IllegalArgumentException("未知告警级别：" + weight);
    }
}
