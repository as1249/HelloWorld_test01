package com.jnu.sam.repository;

import com.jnu.sam.domain.MonitorMetric;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * 监控指标仓储。
 */
public class MetricRepository extends AbstractInMemoryRepository<MonitorMetric> {

    private static final Comparator<MonitorMetric> BY_TIME_DESC =
            new Comparator<MonitorMetric>() {
                @Override
                public int compare(MonitorMetric left, MonitorMetric right) {
                    return right.getCollectedAt().compareTo(left.getCollectedAt());
                }
            };

    public MetricRepository() {
        super(MonitorMetric::getId);
    }

    public List<MonitorMetric> findByServerId(String serverId) {
        List<MonitorMetric> result = filter(metric -> metric.getServerId().equals(serverId));
        Collections.sort(result, BY_TIME_DESC);
        return result;
    }

    public Optional<MonitorMetric> findLatest(String serverId) {
        List<MonitorMetric> metrics = findByServerId(serverId);
        return metrics.isEmpty() ? Optional.<MonitorMetric>empty() : Optional.of(metrics.get(0));
    }

    public List<MonitorMetric> findRecent(String serverId, int limit) {
        List<MonitorMetric> metrics = findByServerId(serverId);
        if (metrics.size() <= limit) {
            return metrics;
        }
        return new ArrayList<MonitorMetric>(metrics.subList(0, Math.max(limit, 0)));
    }

    public List<MonitorMetric> findRecent(int limit) {
        List<MonitorMetric> result = findAll();
        Collections.sort(result, BY_TIME_DESC);
        if (result.size() <= limit) {
            return result;
        }
        return new ArrayList<MonitorMetric>(result.subList(0, Math.max(limit, 0)));
    }
}
