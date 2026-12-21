package com.jnu.sam.domain;

import com.jnu.sam.common.BizException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MonitorMetricTest {

    @Test
    void collectComputesMaxUsageAndSummary() {
        MonitorMetric metric = MonitorMetric.collect("S1", 40.5, 55.2, 47.8, 1.2, 3200, 1800);
        assertEquals("S1", metric.getServerId());
        assertEquals(55.2D, metric.maxUsage(), 0.001D);
        assertEquals(55.2D, metric.getMemoryUsage(), 0.001D);
        assertEquals(1.2D, metric.getLoadAverage(), 0.001D);
        assertTrue(metric.getUsageSummary().contains("CPU 40.5%"));
        assertTrue(metric.getUsageSummary().contains("内存 55.2%"));
    }

    @Test
    void invalidValuesAreRejected() {
        assertThrows(BizException.class, () -> MonitorMetric.collect("S1", 101, 50, 50, 1, 1, 1));
        assertThrows(BizException.class, () -> MonitorMetric.collect("S1", 50, -1, 50, 1, 1, 1));
        assertThrows(BizException.class, () -> MonitorMetric.collect("S1", 50, 50, 100.1, 1, 1, 1));
        assertThrows(BizException.class, () -> MonitorMetric.collect("S1", 50, 50, 50, -0.1, 1, 1));
        assertThrows(BizException.class, () -> MonitorMetric.collect("S1", 50, 50, 50, 1, -1, 1));
        assertThrows(BizException.class, () -> MonitorMetric.collect(" ", 50, 50, 50, 1, 1, 1));
    }
}
