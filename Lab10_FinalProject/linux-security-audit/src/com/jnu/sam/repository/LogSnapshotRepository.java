package com.jnu.sam.repository;

import com.jnu.sam.domain.LogSnapshot;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * 日志快照仓储。
 *
 * <p>哈希链按「服务器 + 文件路径」维度独立维护，查询时按采集时间升序，
 * 便于从基线开始逐条校验链的连续性。</p>
 */
public class LogSnapshotRepository extends AbstractInMemoryRepository<LogSnapshot> {

    private static final Comparator<LogSnapshot> BY_TIME_ASC =
            new Comparator<LogSnapshot>() {
                @Override
                public int compare(LogSnapshot left, LogSnapshot right) {
                    int byTime = left.getCapturedAt().compareTo(right.getCapturedAt());
                    // 同一毫秒内连续采集时，按主键（递增序号）保持创建顺序
                    return byTime != 0 ? byTime : left.getId().compareTo(right.getId());
                }
            };

    public LogSnapshotRepository() {
        super(LogSnapshot::getId);
    }

    public List<LogSnapshot> findByServerId(String serverId) {
        return filter(snapshot -> snapshot.getServerId().equals(serverId));
    }

    public List<LogSnapshot> findChain(String serverId, String filePath) {
        List<LogSnapshot> chain = filter(snapshot -> snapshot.getServerId().equals(serverId)
                && snapshot.getFilePath().equals(filePath));
        Collections.sort(chain, BY_TIME_ASC);
        return chain;
    }

    public Optional<LogSnapshot> findLatest(String serverId, String filePath) {
        List<LogSnapshot> chain = findChain(serverId, filePath);
        return chain.isEmpty() ? Optional.<LogSnapshot>empty() : Optional.of(chain.get(chain.size() - 1));
    }

    public Optional<LogSnapshot> findLatestBaseline(String serverId, String filePath) {
        List<LogSnapshot> chain = findChain(serverId, filePath);
        for (int i = chain.size() - 1; i >= 0; i--) {
            if (chain.get(i).isBaseline()) {
                return Optional.of(chain.get(i));
            }
        }
        return Optional.empty();
    }

    public List<String> listAuditedFiles(String serverId) {
        List<String> paths = new ArrayList<String>();
        for (LogSnapshot snapshot : findByServerId(serverId)) {
            if (snapshot.isBaseline() && !paths.contains(snapshot.getFilePath())) {
                paths.add(snapshot.getFilePath());
            }
        }
        Collections.sort(paths);
        return paths;
    }

    public long countByServer(String serverId) {
        return findByServerId(serverId).size();
    }
}
