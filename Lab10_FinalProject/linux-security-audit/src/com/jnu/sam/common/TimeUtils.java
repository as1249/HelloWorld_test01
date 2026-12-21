package com.jnu.sam.common;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * 时间工具类。
 *
 * <p>系统内部统一使用 {@link Instant}（UTC 时间点），仅在展示与报表区间计算时
 * 转换为本地时区，避免夏令时或时区切换导致的时间偏差。</p>
 */
public final class TimeUtils {

    public static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    public static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    public static final ZoneId ZONE = ZoneId.systemDefault();

    private TimeUtils() {
    }

    public static Instant now() {
        return Instant.now();
    }

    public static String format(Instant instant) {
        if (instant == null) {
            return "-";
        }
        return DATE_TIME.format(LocalDateTime.ofInstant(instant, ZONE));
    }

    public static String format(LocalDate date) {
        return date == null ? "-" : DATE.format(date);
    }

    public static String formatDate(Instant instant) {
        if (instant == null) {
            return "-";
        }
        return DATE.format(LocalDateTime.ofInstant(instant, ZONE));
    }

    public static Instant parse(String text) {
        try {
            return LocalDateTime.parse(text, DATE_TIME).atZone(ZONE).toInstant();
        } catch (DateTimeParseException e) {
            throw new BizException(ErrorCode.PARAM_INVALID, "时间格式应为 yyyy-MM-dd HH:mm:ss：" + text);
        }
    }

    public static LocalDate parseDate(String text) {
        try {
            return LocalDate.parse(text, DATE);
        } catch (DateTimeParseException e) {
            throw new BizException(ErrorCode.PARAM_INVALID, "日期格式应为 yyyy-MM-dd：" + text);
        }
    }

    public static Instant startOfDay(LocalDate date) {
        return date.atStartOfDay(ZONE).toInstant();
    }

    public static Instant endOfDay(LocalDate date) {
        return date.plusDays(1).atStartOfDay(ZONE).toInstant().minusMillis(1);
    }

    public static double minutesBetween(Instant from, Instant to) {
        if (from == null || to == null) {
            return 0D;
        }
        long seconds = Duration.between(from, to).getSeconds();
        return Math.round(seconds / 6.0D) / 10.0D;
    }

    public static String relative(Instant instant) {
        if (instant == null) {
            return "未知";
        }
        long seconds = Duration.between(instant, Instant.now()).getSeconds();
        if (seconds < 60) {
            return Math.max(seconds, 0) + " 秒前";
        }
        if (seconds < 3600) {
            return (seconds / 60) + " 分钟前";
        }
        if (seconds < 86400) {
            return (seconds / 3600) + " 小时前";
        }
        return (seconds / 86400) + " 天前";
    }
}
