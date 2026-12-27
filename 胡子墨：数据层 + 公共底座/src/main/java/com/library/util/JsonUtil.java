package com.library.util;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 极简 JSON 工具：只做两件事——拼装与解析。
 *
 * <p>项目红线不允许引入 Jackson / Gson 等第三方库，因此手写实现。
 * 支持的类型：对象、数组、字符串（含反斜杠 u 形式的 Unicode 转义）、数字、true/false/null。</p>
 *
 * <p>解析结果为 {@link LinkedHashMap}、{@link ArrayList}、{@link String}、
 * {@link Double}、{@link Boolean} 或 {@code null}，保持原始顺序便于调试。</p>
 */
public final class JsonUtil {

    private JsonUtil() {
    }

    /**
     * 转义 JSON 字符串内容（不含首尾引号）。
     *
     * @param text 原文，null 视为空串
     * @return 转义后的文本
     */
    public static String escape(String text) {
        if (text == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder(text.length() + 16);
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            switch (c) {
                case '"':
                    sb.append("\\\"");
                    break;
                case '\\':
                    sb.append("\\\\");
                    break;
                case '\n':
                    sb.append("\\n");
                    break;
                case '\r':
                    sb.append("\\r");
                    break;
                case '\t':
                    sb.append("\\t");
                    break;
                case '\b':
                    sb.append("\\b");
                    break;
                case '\f':
                    sb.append("\\f");
                    break;
                default:
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
            }
        }
        return sb.toString();
    }

    /**
     * 把文本包成带引号的 JSON 字符串，null 输出 ""。
     *
     * @param text 原文
     * @return 带引号的 JSON 字符串
     */
    public static String quote(String text) {
        return "\"" + escape(text) + "\"";
    }

    /**
     * 拼接一个成功响应：{"ok":true,"reply":"...","source":"..."}
     *
     * @param reply  回答正文
     * @param source 回答来源：ai / rule
     * @return JSON 文本
     */
    public static String okReply(String reply, String source) {
        return "{\"ok\":true,\"source\":" + quote(source) + ",\"reply\":" + quote(reply) + "}";
    }

    /**
     * 拼接一个失败响应：{"ok":false,"message":"..."}
     *
     * @param message 提示信息
     * @return JSON 文本
     */
    public static String fail(String message) {
        return "{\"ok\":false,\"message\":" + quote(message) + "}";
    }

    /**
     * 解析 JSON 文本。
     *
     * @param text JSON 文本
     * @return 解析结果，非法输入返回 null
     */
    public static Object parse(String text) {
        if (text == null) {
            return null;
        }
        try {
            Parser parser = new Parser(text);
            Object value = parser.parseValue();
            parser.skipWhitespace();
            return value;
        } catch (RuntimeException e) {
            return null;
        }
    }

    /**
     * 按路径逐层取值，如 getString(root, "choices", "0", "message", "content")。
     *
     * @param root 根对象
     * @param path 路径片段，数组下标用数字字符串表示
     * @return 命中的对象，取不到返回 null
     */
    public static Object get(Object root, String... path) {
        Object current = root;
        for (String key : path) {
            if (current == null) {
                return null;
            }
            if (current instanceof Map) {
                current = ((Map<?, ?>) current).get(key);
            } else if (current instanceof List) {
                List<?> list = (List<?>) current;
                int index;
                try {
                    index = Integer.parseInt(key);
                } catch (NumberFormatException e) {
                    return null;
                }
                current = (index >= 0 && index < list.size()) ? list.get(index) : null;
            } else {
                return null;
            }
        }
        return current;
    }

    /**
     * 按路径取字符串值。
     *
     * @param root 根对象
     * @param path 路径片段
     * @return 文本，取不到返回 null
     */
    public static String getString(Object root, String... path) {
        Object value = get(root, path);
        return value == null ? null : String.valueOf(value);
    }

    /** 递归下降解析器，字段与解析状态都在实例内，非线程安全，每次解析新建一个。 */
    private static final class Parser {

        private final String text;
        private int pos;

        Parser(String text) {
            this.text = text;
            this.pos = 0;
        }

        Object parseValue() {
            skipWhitespace();
            if (pos >= text.length()) {
                throw new IllegalStateException("JSON 意外结束");
            }
            char c = text.charAt(pos);
            switch (c) {
                case '{':
                    return parseObject();
                case '[':
                    return parseArray();
                case '"':
                    return parseString();
                case 't':
                    expect("true");
                    return Boolean.TRUE;
                case 'f':
                    expect("false");
                    return Boolean.FALSE;
                case 'n':
                    expect("null");
                    return null;
                default:
                    return parseNumber();
            }
        }

        private Map<String, Object> parseObject() {
            Map<String, Object> map = new LinkedHashMap<String, Object>();
            pos++;
            skipWhitespace();
            if (peek() == '}') {
                pos++;
                return map;
            }
            while (true) {
                skipWhitespace();
                String key = parseString();
                skipWhitespace();
                if (peek() != ':') {
                    throw new IllegalStateException("对象缺少冒号");
                }
                pos++;
                map.put(key, parseValue());
                skipWhitespace();
                char c = peek();
                pos++;
                if (c == '}') {
                    return map;
                }
                if (c != ',') {
                    throw new IllegalStateException("对象分隔符错误");
                }
            }
        }

        private List<Object> parseArray() {
            List<Object> list = new ArrayList<Object>();
            pos++;
            skipWhitespace();
            if (peek() == ']') {
                pos++;
                return list;
            }
            while (true) {
                list.add(parseValue());
                skipWhitespace();
                char c = peek();
                pos++;
                if (c == ']') {
                    return list;
                }
                if (c != ',') {
                    throw new IllegalStateException("数组分隔符错误");
                }
            }
        }

        private String parseString() {
            if (peek() != '"') {
                throw new IllegalStateException("字符串缺少引号");
            }
            pos++;
            StringBuilder sb = new StringBuilder();
            while (pos < text.length()) {
                char c = text.charAt(pos++);
                if (c == '"') {
                    return sb.toString();
                }
                if (c != '\\') {
                    sb.append(c);
                    continue;
                }
                char esc = text.charAt(pos++);
                switch (esc) {
                    case '"':
                        sb.append('"');
                        break;
                    case '\\':
                        sb.append('\\');
                        break;
                    case '/':
                        sb.append('/');
                        break;
                    case 'b':
                        sb.append('\b');
                        break;
                    case 'f':
                        sb.append('\f');
                        break;
                    case 'n':
                        sb.append('\n');
                        break;
                    case 'r':
                        sb.append('\r');
                        break;
                    case 't':
                        sb.append('\t');
                        break;
                    case 'u':
                        String hex = text.substring(pos, pos + 4);
                        pos += 4;
                        sb.append((char) Integer.parseInt(hex, 16));
                        break;
                    default:
                        sb.append(esc);
                }
            }
            throw new IllegalStateException("字符串未闭合");
        }

        private Double parseNumber() {
            int start = pos;
            while (pos < text.length()) {
                char c = text.charAt(pos);
                if (c == '-' || c == '+' || c == '.' || c == 'e' || c == 'E' || (c >= '0' && c <= '9')) {
                    pos++;
                } else {
                    break;
                }
            }
            if (start == pos) {
                throw new IllegalStateException("数字格式错误");
            }
            return Double.valueOf(text.substring(start, pos));
        }

        private void expect(String word) {
            if (!text.startsWith(word, pos)) {
                throw new IllegalStateException("期望 " + word);
            }
            pos += word.length();
        }

        private char peek() {
            if (pos >= text.length()) {
                throw new IllegalStateException("JSON 意外结束");
            }
            return text.charAt(pos);
        }

        void skipWhitespace() {
            while (pos < text.length() && Character.isWhitespace(text.charAt(pos))) {
                pos++;
            }
        }
    }
}