package com.jnu.sam.util;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;

/**
 * 哈希与摘要工具。
 *
 * <p>日志防篡改是本系统的核心能力：每个日志文件在采集时计算 SHA-256 摘要，
 * 并把「上一条记录的链哈希」一并纳入计算，形成可验证的哈希链。
 * 攻击者即使修改了历史文件，也无法在不知道前序链值的情况下伪造整条链。</p>
 */
public final class HashUtils {

    private static final char[] HEX = "0123456789abcdef".toCharArray();
    private static final SecureRandom RANDOM = new SecureRandom();

    private HashUtils() {
    }

    public static String sha256(String text) {
        if (text == null) {
            text = "";
        }
        return sha256(text.getBytes(StandardCharsets.UTF_8));
    }

    public static String sha256(byte[] data) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return toHex(digest.digest(data == null ? new byte[0] : data));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("当前 JVM 不支持 SHA-256", e);
        }
    }

    public static String sha256File(Path path) throws IOException {
        byte[] content = Files.readAllBytes(path);
        return sha256(content);
    }

    public static String chain(String prevHash, String... parts) {
        StringBuilder buffer = new StringBuilder();
        buffer.append(prevHash == null ? "GENESIS" : prevHash);
        for (String part : parts) {
            buffer.append('|').append(part == null ? "" : part);
        }
        return sha256(buffer.toString());
    }

    public static String shortHash(String hash) {
        if (hash == null || hash.isEmpty()) {
            return "-";
        }
        return hash.length() <= 16 ? hash : hash.substring(0, 16);
    }

    public static String randomHex(int byteLength) {
        byte[] bytes = new byte[byteLength];
        RANDOM.nextBytes(bytes);
        return toHex(bytes);
    }

    private static String toHex(byte[] bytes) {
        char[] chars = new char[bytes.length * 2];
        for (int i = 0; i < bytes.length; i++) {
            int value = bytes[i] & 0xFF;
            chars[i * 2] = HEX[value >>> 4];
            chars[i * 2 + 1] = HEX[value & 0x0F];
        }
        return new String(chars);
    }
}
