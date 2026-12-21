package com.jnu.sam.domain;

import com.jnu.sam.common.BizException;
import com.jnu.sam.util.HashUtils;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LogSnapshotTest {

    @Test
    void baselineStartsWithGenesisAndValidChainHash() {
        LogSnapshot baseline = LogSnapshot.createBaseline("S1", "/var/log/secure", "line1\nline2", "U1");
        assertTrue(baseline.isBaseline());
        assertEquals(LogSnapshot.GENESIS, baseline.getPrevHash());
        assertEquals(HashUtils.sha256("line1\nline2"), baseline.getContentHash());
        assertEquals("line1\nline2".getBytes().length, baseline.getFileSize());
        assertEquals("U1", baseline.getOperatorId());
        assertTrue(baseline.chainHashValid());
        assertEquals(baseline.getChainHash(), baseline.recomputeChainHash());
    }

    @Test
    void captureLinksToPreviousSnapshot() {
        LogSnapshot baseline = LogSnapshot.createBaseline("S1", "/var/log/secure", "v1", "U1");
        LogSnapshot capture = LogSnapshot.createCapture("S1", "/var/log/secure", "v2", baseline, "U2");
        assertFalse(capture.isBaseline());
        assertTrue(capture.linksTo(baseline));
        assertEquals(baseline.getChainHash(), capture.getPrevHash());
        assertTrue(capture.chainHashValid());
        assertEquals(HashUtils.sha256("v2"), capture.getContentHash());
    }

    @Test
    void captureRequiresPreviousSnapshot() {
        assertThrows(BizException.class,
                () -> LogSnapshot.createCapture("S1", "/var/log/secure", "v1", null, "U1"));
    }

    @Test
    void blankPathIsRejected() {
        assertThrows(BizException.class,
                () -> LogSnapshot.createBaseline("S1", " ", "v1", "U1"));
    }

    @Test
    void chainHashChangesWithInputs() {
        Instant time = Instant.ofEpochMilli(1000L);
        String base = LogSnapshot.computeChainHash("S1", "/var/log/a", "hash", "GENESIS", time);
        assertEquals(base, LogSnapshot.computeChainHash("S1", "/var/log/a", "hash", "GENESIS", time));
        assertNotEquals(base, LogSnapshot.computeChainHash("S2", "/var/log/a", "hash", "GENESIS", time));
        assertNotEquals(base, LogSnapshot.computeChainHash("S1", "/var/log/b", "hash", "GENESIS", time));
        assertNotEquals(base, LogSnapshot.computeChainHash("S1", "/var/log/a", "hash2", "GENESIS", time));
        assertNotEquals(base, LogSnapshot.computeChainHash("S1", "/var/log/a", "hash", "GENESIS",
                Instant.ofEpochMilli(1001L)));
    }
}
