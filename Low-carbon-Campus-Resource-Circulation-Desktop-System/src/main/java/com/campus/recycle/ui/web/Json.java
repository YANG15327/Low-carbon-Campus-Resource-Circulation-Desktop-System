package com.campus.recycle.ui.web;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 轻量 JSON 构建与序列化工具。
 *
 * <p>替代原先在 {@code HtmlAppServer} 中手工拼接字符串的方式：对象与数组分别由
 * {@link Obj}/{@link Arr} 表达，序列化时统一处理转义、空值与数字格式，避免漏转义、
 * 逗号错位等重复代码与潜在缺陷。</p>
 */
public final class Json {

    private Json() {
        // 工具类，禁止实例化
    }

    /** 创建空对象。 */
    public static Obj obj() {
        return new Obj();
    }

    /** 创建空数组。 */
    public static Arr arr() {
        return new Arr();
    }

    /** 序列化为 JSON 文本。 */
    public static String write(Object value) {
        StringBuilder out = new StringBuilder(256);
        writeValue(out, value);
        return out.toString();
    }

    private static void writeValue(StringBuilder out, Object value) {
        if (value == null) {
            out.append("null");
        } else if (value instanceof Obj object) {
            out.append('{');
            boolean first = true;
            for (Map.Entry<String, Object> entry : object.values().entrySet()) {
                if (!first) {
                    out.append(',');
                }
                first = false;
                writeString(out, entry.getKey());
                out.append(':');
                writeValue(out, entry.getValue());
            }
            out.append('}');
        } else if (value instanceof Arr array) {
            out.append('[');
            for (int i = 0; i < array.values().size(); i++) {
                if (i > 0) {
                    out.append(',');
                }
                writeValue(out, array.values().get(i));
            }
            out.append(']');
        } else if (value instanceof Iterable<?> iterable) {
            out.append('[');
            boolean first = true;
            for (Object element : iterable) {
                if (!first) {
                    out.append(',');
                }
                first = false;
                writeValue(out, element);
            }
            out.append(']');
        } else if (value instanceof Boolean || value instanceof Integer
                || value instanceof Long || value instanceof Short) {
            out.append(value);
        } else if (value instanceof Double || value instanceof Float) {
            double number = ((Number) value).doubleValue();
            if (Double.isNaN(number) || Double.isInfinite(number)) {
                out.append("null");
            } else {
                out.append(value);
            }
        } else if (value instanceof Number number) {
            out.append(number);
        } else if (value instanceof Enum<?> enumeration) {
            writeString(out, enumeration.name());
        } else {
            writeString(out, value.toString());
        }
    }

    /** 写出经完整转义的 JSON 字符串。 */
    public static void writeString(StringBuilder out, String value) {
        out.append('"');
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '"' -> out.append("\\\"");
                case '\\' -> out.append("\\\\");
                case '\b' -> out.append("\\b");
                case '\f' -> out.append("\\f");
                case '\n' -> out.append("\\n");
                case '\r' -> out.append("\\r");
                case '\t' -> out.append("\\t");
                default -> {
                    if (c < 0x20) {
                        out.append(String.format("\\u%04x", (int) c));
                    } else {
                        out.append(c);
                    }
                }
            }
        }
        out.append('"');
    }

    /** JSON 对象：保持插入顺序，链式写入。 */
    public static final class Obj {

        private final LinkedHashMap<String, Object> values = new LinkedHashMap<>();

        private Obj() {
        }

        public Obj put(String key, Object value) {
            values.put(key, value);
            return this;
        }

        public Obj put(String key, int value) {
            values.put(key, value);
            return this;
        }

        public Obj put(String key, long value) {
            values.put(key, value);
            return this;
        }

        public Obj put(String key, double value) {
            values.put(key, value);
            return this;
        }

        public Obj put(String key, boolean value) {
            values.put(key, value);
            return this;
        }

        public Map<String, Object> values() {
            return values;
        }

        @Override
        public String toString() {
            return Json.write(this);
        }
    }

    /** JSON 数组：链式追加。 */
    public static final class Arr {

        private final List<Object> values = new ArrayList<>();

        private Arr() {
        }

        public Arr add(Object value) {
            values.add(value);
            return this;
        }

        public List<Object> values() {
            return values;
        }

        @Override
        public String toString() {
            return Json.write(this);
        }
    }
}
