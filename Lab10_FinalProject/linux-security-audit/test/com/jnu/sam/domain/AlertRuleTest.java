package com.jnu.sam.domain;

import com.jnu.sam.common.BizException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AlertRuleTest {

    @Test
    void matchesOnlyAboveThresholdAndWhenEnabled() {
        AlertRule rule = AlertRule.metricRule("CPU", AlertType.METRIC_CPU, Severity.HIGH, 85D, 300L);
        assertTrue(rule.matches(85.1D));
        assertFalse(rule.matches(85D));
        assertFalse(rule.matches(84.9D));
        rule.disable();
        assertFalse(rule.matches(99D));
        rule.enable();
        assertTrue(rule.matches(99D));
    }

    @Test
    void invalidRulesAreRejected() {
        assertThrows(BizException.class,
                () -> AlertRule.metricRule("x", AlertType.LOG_TAMPER, Severity.HIGH, 85, 300));
        assertThrows(BizException.class,
                () -> AlertRule.metricRule("x", AlertType.METRIC_CPU, Severity.HIGH, 101, 300));
        assertThrows(BizException.class,
                () -> AlertRule.metricRule("x", AlertType.METRIC_CPU, Severity.HIGH, 85, 0));
        assertThrows(BizException.class,
                () -> AlertRule.metricRule(" ", AlertType.METRIC_CPU, Severity.HIGH, 85, 300));
    }

    @Test
    void describeContainsThresholdAndSeverity() {
        AlertRule rule = AlertRule.metricRule("磁盘告警", AlertType.METRIC_DISK, Severity.CRITICAL, 90D, 600L);
        assertEquals(90D, rule.getThreshold());
        assertEquals(600L, rule.getCooldownSeconds());
        assertEquals("磁盘告警", rule.getName());
        assertTrue(rule.describe().contains("90.0%"));
        assertTrue(rule.describe().contains("严重"));
        assertTrue(rule.toString().contains("磁盘"));
    }
}
