package com.jnu.sam.util;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HashUtilsTest {

    @Test
    void sha256MatchesKnownVectors() {
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
                HashUtils.sha256("abc"));
        assertEquals("e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
                HashUtils.sha256(""));
        assertEquals(64, HashUtils.sha256("hello").length());
    }

    @Test
    void nullStringIsTreatedAsEmpty() {
        assertEquals(HashUtils.sha256(""), HashUtils.sha256((String) null));
    }

    @Test
    void sha256OfBytesMatchesString() {
        byte[] bytes = "中文日志".getBytes(StandardCharsets.UTF_8);
        assertEquals(HashUtils.sha256("中文日志"), HashUtils.sha256(bytes));
    }

    @Test
    void chainIsDeterministicAndSensitiveToEveryPart() {
        String first = HashUtils.chain("GENESIS", "s1", "/var/log/a", "hash", "1000");
        String second = HashUtils.chain("GENESIS", "s1", "/var/log/a", "hash", "1000");
        assertEquals(first, second);
        assertNotEquals(first, HashUtils.chain("GENESIS", "s2", "/var/log/a", "hash", "1000"));
        assertNotEquals(first, HashUtils.chain("GENESIS", "s1", "/var/log/b", "hash", "1000"));
        assertNotEquals(first, HashUtils.chain("GENESIS", "s1", "/var/log/a", "other", "1000"));
        assertNotEquals(first, HashUtils.chain("OTHER", "s1", "/var/log/a", "hash", "1000"));
        // null 前序链值按创世值处理，与显式 GENESIS 等价
        assertEquals(first, HashUtils.chain(null, "s1", "/var/log/a", "hash", "1000"));
    }

    @Test
    void shortHashLimitsLength() {
        assertEquals("-", HashUtils.shortHash(null));
        assertEquals("-", HashUtils.shortHash(""));
        String hash = HashUtils.sha256("abc");
        assertEquals(hash.substring(0, 16), HashUtils.shortHash(hash));
        assertEquals("short", HashUtils.shortHash("short"));
    }

    @Test
    void randomHexReturnsRequestedLength() {
        assertEquals(16, HashUtils.randomHex(8).length());
        assertEquals(32, HashUtils.randomHex(16).length());
        assertTrue(HashUtils.randomHex(8).matches("[0-9a-f]+"));
        assertNotEquals(HashUtils.randomHex(8), HashUtils.randomHex(8));
    }

    @Test
    void sha256FileReadsDiskContent(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("secure.log");
        Files.write(file, "line1\nline2".getBytes(StandardCharsets.UTF_8));
        assertEquals(HashUtils.sha256("line1\nline2"), HashUtils.sha256File(file));
    }
}
