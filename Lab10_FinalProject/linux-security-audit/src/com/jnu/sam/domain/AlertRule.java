package com.jnu.sam.domain;

import com.jnu.sam.common.Checks;
import com.jnu.sam.common.Ids;

/**
 * 告警规则。
 *
 * <p>资源指标类规则以「阈值 + 冷却时间」描述：指标值超过阈值时触发，
 * 同一节点同一规则在冷却期内不重复告警，避免告警风暴。</p>
 */
public class AlertRule {

    private final String id;
    private final String name;
    private final AlertType type;
    private final Severity severity;
    private final double threshold;
    private final long cooldownSeconds;
    private boolean enabled;

    private AlertRule(String id, String name, AlertType type, Severity severity,
                      double threshold, long cooldownSeconds, boolean enabled) {
        this.id = id;
        this.name = name;
        this.type = type;
        this.severity = severity;
        this.threshold = threshold;
        this.cooldownSeconds = cooldownSeconds;
        this.enabled = enabled;
    }

    public static AlertRule metricRule(String name, AlertType type, Severity severity,
                                       double threshold, long cooldownSeconds) {
        Checks.requireNotNull(type, "告警类型");
        Checks.require(type.isMetric(), "规则类型必须是资源指标类告警");
        Checks.requireRange(threshold, 0, 100, "阈值");
        Checks.requirePositive(cooldownSeconds, "冷却时间");
        return new AlertRule(Ids.next("RULE"), Checks.requireText(name, "规则名称"),
                type, Checks.requireNotNull(severity, "告警级别"), threshold, cooldownSeconds, true);
    }

    public boolean matches(double value) {
        return enabled && value > threshold;
    }

    public void disable() {
        this.enabled = false;
    }

    public void enable() {
        this.enabled = true;
    }

    public String describe() {
        return String.format("%s：%s > %.1f%% 触发%s告警（冷却 %d 秒）",
                name, type.getLabel(), threshold, severity.getLabel(), cooldownSeconds);
    }

    public String getId() { return id; }
    public String getName() { return name; }

    public AlertType getType() { return type; }
    public Severity getSeverity() { return severity; }

    public double getThreshold() { return threshold; }
    public long getCooldownSeconds() { return cooldownSeconds; }

    public boolean isEnabled() { return enabled; }

    @Override
    public String toString() {
        return describe();
    }
}
