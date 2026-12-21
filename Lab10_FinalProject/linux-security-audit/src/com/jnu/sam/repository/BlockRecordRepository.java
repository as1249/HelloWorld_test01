package com.jnu.sam.repository;

import com.jnu.sam.domain.BlockRecord;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * IP 阻断记录仓储。
 */
public class BlockRecordRepository extends AbstractInMemoryRepository<BlockRecord> {

    public BlockRecordRepository() {
        super(BlockRecord::getId);
    }

    public Optional<BlockRecord> findActiveByIp(String ip) {
        Instant now = Instant.now();
        for (BlockRecord record : findAll()) {
            if (record.getIp().equals(ip) && record.isActiveAt(now)) {
                return Optional.of(record);
            }
        }
        return Optional.empty();
    }

    public List<BlockRecord> findActive() {
        Instant now = Instant.now();
        List<BlockRecord> result = new ArrayList<BlockRecord>();
        for (BlockRecord record : findAll()) {
            if (record.isActiveAt(now)) {
                result.add(record);
            }
        }
        return result;
    }

    public int countActive() {
        return findActive().size();
    }
}
