package com.jnu.sam.common;

/**
 * 极简 JSON 构造器。
 *
 * <p>本项目不引入第三方 JSON 库，仅需拼接钉钉机器人消息与接口返回值，
 * 因此实现一个只支持对象、字符串、数字、布尔与嵌套对象的构造器即可，
 * 避免为演示项目引入额外依赖。</p>
 */
public final class Json {

    private final StringBuilder buffer = new StringBuilder();
    private boolean first = true;

    private Json() {
        buffer.append('{');
    }

    public static Json object() {
        return new Json();
    }

    public Json put(String key, String value) {
        appendKey(key);
        if (value == null) {
            buffer.append("null");
        } else {
            buffer.append('"').append(escape(value)).append('"');
        }
        return this;
    }

    public Json put(String key, long value) {
        appendKey(key);
        buffer.append(value);
        return this;
    }

    public Json put(String key, double value) {
        appendKey(key);
        buffer.append(value);
        return this;
    }

    public Json put(String key, boolean value) {
        appendKey(key);
        buffer.append(value);
        return this;
    }

    public Json put(String key, Json value) {
        appendKey(key);
        buffer.append(value == null ? "{}" : value.toString());
        return this;
    }

    private void appendKey(String key) {
        if (!first) {
            buffer.append(',');
        }
        first = false;
        buffer.append('"').append(escape(key)).append("\":");
    }

    @Override
    public String toString() {
        return buffer.toString() + '}';
    }

    public static String escape(String text) {
        StringBuilder result = new StringBuilder(text.length() + 16);
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            switch (c) {
                case '"':
                    result.append("\\\"");
                    break;
                case '\\':
                    result.append("\\\\");
                    break;
                case '\n':
                    result.append("\\n");
                    break;
                case '\r':
                    result.append("\\r");
                    break;
                case '\t':
                    result.append("\\t");
                    break;
                default:
                    if (c < 0x20) {
                        result.append(String.format("\\u%04x", Integer.valueOf(c)));
                    } else {
                        result.append(c);
                    }
            }
        }
        return result.toString();
    }
}
