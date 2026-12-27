package com.library.util;

/**
 * HTML 转义工具。
 *
 * <p>注册、登录表单校验失败后要把用户填过的内容回填到 input 的 value 里，
 * 如果原样输出，用户输入 {@code "><script>} 这类内容会破坏页面结构。
 * 本类把 5 个特殊字符转成实体，保证回填安全。</p>
 */
public final class HtmlUtil {

    private HtmlUtil() {
    }

    /**
     * 转义 HTML 特殊字符。null 会被转成空串，便于直接放进 value 属性。
     *
     * @param text 原始文本
     * @return 转义后的文本
     */
    public static String escape(String text) {
        if (text == null || text.length() == 0) {
            return "";
        }
        StringBuilder sb = new StringBuilder(text.length() + 8);
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '&') {
                sb.append("&amp;");
            } else if (c == '<') {
                sb.append("&lt;");
            } else if (c == '>') {
                sb.append("&gt;");
            } else if (c == '"') {
                sb.append("&quot;");
            } else if (c == '\'') {
                sb.append("&#39;");
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }
}
