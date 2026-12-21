package com.jnu.sam.domain;

import com.jnu.sam.TestSupport;
import com.jnu.sam.common.BizException;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BlockRecordTest {

    @Test
    void temporaryBlockExpires() {
        BlockRecord record = BlockRecord.create("203.0.113.9", "扫描", TestSupport.admin(),
                "ALT-1", "IPT-0001", 60);
        assertTrue(record.isActive());
        assertTrue(record.isActiveAt(record.getCreatedAt().plusSeconds(30)));
        assertFalse(record.isActiveAt(Instant.now().plusSeconds(120)));
    }

    @Test
    void permanentBlockHasNoExpiry() {
        BlockRecord record = BlockRecord.create("203.0.113.9", "扫描", TestSupport.admin(),
                null, "IPT-0001", 0);
        assertNull(record.getExpireAt());
        assertTrue(record.isActiveAt(Instant.now().plusSeconds(99999)));
    }

    @Test
    void releaseClosesRecordOnce() {
        BlockRecord record = BlockRecord.create("203.0.113.9", "扫描", TestSupport.admin(),
                null, "IPT-0001", 3600);
        record.release("管理员");
        assertFalse(record.isActive());
        assertFalse(record.isActiveFlag());
        assertTrue(record.getReleasedAt() != null);
        assertThrows(BizException.class, () -> record.release("管理员"));
    }

    @Test
    void invalidReasonOrIpIsRejected() {
        assertThrows(BizException.class, () -> BlockRecord.create("203.0.113.9", " ", TestSupport.admin(),
                null, "IPT-0001", 60));
        assertThrows(BizException.class, () -> BlockRecord.create("999.1.1.1", "扫描", TestSupport.admin(),
                null, "IPT-0001", 60));
        BlockRecord record = BlockRecord.create("203.0.113.9", "扫描", TestSupport.admin(),
                null, "IPT-0001", 60);
        assertThrows(BizException.class, () -> record.release(" "));
    }
}
