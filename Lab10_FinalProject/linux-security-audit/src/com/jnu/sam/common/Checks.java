package com.jnu.sam.common;

import java.util.regex.Pattern;

/**
 * 入参校验工具。
 *
 * <p>遵循「快速失败」原则：所有对外入口在进入业务逻辑前完成基础校验，
 * 保证领域对象内部始终持有合法数据，减少散落各处的 if 判断。</p>
 */
public final class Checks {

    private static final Pattern IPV4 = Pattern.compile(
            "^((25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)\\.){3}(25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)$");

    private Checks() {
    }

    public static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }

    public static String requireText(String value, String field) {
        if (isBlank(value)) {
            throw new BizException(ErrorCode.PARAM_INVALID, field + "不能为空");
        }
        return value.trim();
    }

    public static <T> T requireNotNull(T value, String field) {
        if (value == null) {
            throw new BizException(ErrorCode.PARAM_INVALID, field + "不能为空");
        }
        return value;
    }

    public static void require(boolean condition, String message) {
        if (!condition) {
            throw new BizException(ErrorCode.PARAM_INVALID, message);
        }
    }

    public static void requireRange(double value, double min, double max, String field) {
        if (Double.isNaN(value) || value < min || value > max) {
            throw new BizException(ErrorCode.PARAM_INVALID,
                    String.format("%s 必须位于 [%s, %s] 区间内，当前为 %s", field, min, max, value));
        }
    }

    public static void requirePositive(long value, String field) {
        if (value <= 0) {
            throw new BizException(ErrorCode.PARAM_INVALID, field + "必须为正整数");
        }
    }

    public static String requireIpv4(String ip) {
        String value = requireText(ip, "IP 地址");
        if (!IPV4.matcher(value).matches()) {
            throw new BizException(ErrorCode.PARAM_INVALID, "非法 IPv4 地址：" + ip);
        }
        return value;
    }

    public static String abbreviate(String text, int maxLength) {
        if (text == null) {
            return "";
        }
        if (text.length() <= maxLength) {
            return text;
        }
        return text.substring(0, Math.max(maxLength - 3, 0)) + "...";
    }
}
