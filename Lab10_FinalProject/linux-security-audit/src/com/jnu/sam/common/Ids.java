package com.jnu.sam.common;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 业务主键生成器。
 *
 * <p>格式：{@code 前缀-日期-4 位序号}，例如 {@code ALT-20261207-0001}。
 * 在单机演示环境下可读性优于 UUID，同时通过 {@link AtomicLong} 保证线程安全。</p>
 */
public final class Ids {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final Map<String, AtomicLong> SEQUENCES = new ConcurrentHashMap<String, AtomicLong>();

    private Ids() {
    }

    public static String next(String prefix) {
        Checks.requireText(prefix, "主键前缀");
        String key = prefix + "-" + LocalDate.now().format(DAY);
        AtomicLong sequence = SEQUENCES.get(key);
        if (sequence == null) {
            SEQUENCES.putIfAbsent(key, new AtomicLong(0));
            sequence = SEQUENCES.get(key);
        }
        long value = sequence.incrementAndGet();
        return String.format("%s-%04d", key, Long.valueOf(value));
    }
}
