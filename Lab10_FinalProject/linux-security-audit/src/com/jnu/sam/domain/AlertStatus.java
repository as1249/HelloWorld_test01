package com.jnu.sam.domain;

/**
 * 告警处理状态。
 *
 * <p>状态流转：待处理 → 已确认 → 已解决；待处理/已确认也可被忽略。
 * 已解决与已忽略为终态，不允许再次变更。</p>
 */
public enum AlertStatus {

    OPEN("待处理"),
    ACKNOWLEDGED("已确认"),
    RESOLVED("已解决"),
    IGNORED("已忽略");

    private final String label;

    AlertStatus(String label) {
        this.label = label;
    }

    public String getLabel() { return label; }
    public boolean isOpen() { return this == OPEN || this == ACKNOWLEDGED; }

    public boolean isFinal() { return this == RESOLVED || this == IGNORED; }
}
