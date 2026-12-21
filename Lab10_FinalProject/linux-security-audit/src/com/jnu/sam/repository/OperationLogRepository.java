package com.jnu.sam.repository;

import com.jnu.sam.domain.OperationLog;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * 审计操作日志仓储。
 */
public class OperationLogRepository extends AbstractInMemoryRepository<OperationLog> {

    private static final Comparator<OperationLog> BY_TIME_DESC =
            new Comparator<OperationLog>() {
                @Override
                public int compare(OperationLog left, OperationLog right) {
                    return right.getCreatedAt().compareTo(left.getCreatedAt());
                }
            };

    public OperationLogRepository() {
        super(OperationLog::getId);
    }

    public List<OperationLog> findByActorId(String actorId) {
        return filter(log -> log.getActorId().equals(actorId));
    }

    public List<OperationLog> findBetween(Instant from, Instant to) {
        List<OperationLog> result = filter(log -> !log.getCreatedAt().isBefore(from)
                && !log.getCreatedAt().isAfter(to));
        Collections.sort(result, BY_TIME_DESC);
        return result;
    }

    public List<OperationLog> findRecent(int limit) {
        List<OperationLog> result = findAll();
        Collections.sort(result, BY_TIME_DESC);
        if (result.size() <= limit) {
            return result;
        }
        return new ArrayList<OperationLog>(result.subList(0, Math.max(limit, 0)));
    }
}
