package com.jnu.sam.repository;

import com.jnu.sam.domain.Alert;
import com.jnu.sam.domain.AlertStatus;
import com.jnu.sam.domain.AlertType;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * 告警仓储。
 */
public class AlertRepository extends AbstractInMemoryRepository<Alert> {

    private static final Comparator<Alert> BY_TIME_DESC =
            new Comparator<Alert>() {
                @Override
                public int compare(Alert left, Alert right) {
                    return right.getCreatedAt().compareTo(left.getCreatedAt());
                }
            };

    public AlertRepository() {
        super(Alert::getId);
    }

    public List<Alert> findByStatus(AlertStatus status) {
        return filter(alert -> alert.getStatus() == status);
    }

    public List<Alert> findByServerId(String serverId) {
        return filter(alert -> serverId != null && serverId.equals(alert.getServerId()));
    }

    public List<Alert> findByType(AlertType type) {
        return filter(alert -> alert.getType() == type);
    }

    public int countOpen() {
        int count = 0;
        for (Alert alert : findAll()) {
            if (alert.isOpen()) {
                count++;
            }
        }
        return count;
    }

    public int countByStatus(AlertStatus status) {
        return findByStatus(status).size();
    }

    public List<Alert> findBetween(Instant from, Instant to) {
        List<Alert> result = filter(alert -> !alert.getCreatedAt().isBefore(from)
                && !alert.getCreatedAt().isAfter(to));
        Collections.sort(result, BY_TIME_DESC);
        return result;
    }

    public List<Alert> findRecent(int limit) {
        List<Alert> result = findAll();
        Collections.sort(result, BY_TIME_DESC);
        if (result.size() <= limit) {
            return result;
        }
        return new ArrayList<Alert>(result.subList(0, Math.max(limit, 0)));
    }
}
