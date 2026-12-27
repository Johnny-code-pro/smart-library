package com.library.web;

import com.library.dao.ReportDao;
import com.library.dao.impl.ReportDaoImpl;
import com.library.util.DBUtil;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.List;
import java.util.Map;

/**
 * 公开统计接口，供登录页做大屏数据可视化使用。
 *
 * <p>只输出聚合数字（图书种数、馆藏册数、读者数、借阅排行等），
 * <b>不含任何个人信息</b>，因此放在登录白名单内可未登录访问。</p>
 *
 * <p>响应为 UTF-8 JSON，结构见 {@link #buildJson(List, Map, List)}。</p>
 */
public class PublicStatsServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    private final ReportDao reportDao = new ReportDaoImpl();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        response.setContentType("application/json;charset=UTF-8");
        response.setHeader("Cache-Control", "no-store");
        PrintWriter out = response.getWriter();

        try {
            Map<String, Object> overview = reportDao.findOverview();
            List<Map<String, Object>> top = reportDao.findTopBorrowedBooks(5);
            List<Map<String, Object>> daily = reportDao.findDailyBorrowStats(7);
            out.write(buildJson(top, overview, daily));
        } catch (RuntimeException e) {
            // 统计失败不应让登录页报错，返回空结构由前端降级显示
            out.write("{\"ok\":false,\"message\":\"统计数据暂不可用\"}");
        } finally {
            DBUtil.close();
            out.flush();
        }
    }

    /**
     * 组装 JSON。
     *
     * @param top      借阅排行
     * @param overview 概览聚合
     * @param daily    近 7 日借还
     * @return JSON 字符串
     */
    private String buildJson(List<Map<String, Object>> top,
                             Map<String, Object> overview,
                             List<Map<String, Object>> daily) {
        StringBuilder sb = new StringBuilder(1024);
        sb.append("{\"ok\":true,\"overview\":{");
        appendNumber(sb, "bookKinds", overview.get("bookKinds"), true);
        appendNumber(sb, "totalCopies", overview.get("totalCopies"), false);
        appendNumber(sb, "availCopies", overview.get("availCopies"), false);
        appendNumber(sb, "readerCount", overview.get("readerCount"), false);
        appendNumber(sb, "borrowTotal", overview.get("borrowTotal"), false);
        appendNumber(sb, "todayBorrow", overview.get("todayBorrow"), false);
        appendNumber(sb, "todayReturn", overview.get("todayReturn"), false);
        appendNumber(sb, "reserveActive", overview.get("reserveActive"), false);
        appendNumber(sb, "categoryCount", overview.get("categoryCount"), false);
        sb.append("},\"top\":[");

        boolean first = true;
        if (top != null) {
            for (Map<String, Object> row : top) {
                if (!first) {
                    sb.append(',');
                }
                first = false;
                sb.append("{\"title\":\"").append(escape(asText(row.get("title")))).append("\",");
                sb.append("\"author\":\"").append(escape(asText(row.get("author")))).append("\",");
                sb.append("\"category\":\"").append(escape(asText(row.get("categoryName")))).append("\",");
                sb.append("\"count\":").append(asNumber(row.get("borrowCount"))).append('}');
            }
        }
        sb.append("],\"daily\":[");

        first = true;
        if (daily != null) {
            for (Map<String, Object> row : daily) {
                if (!first) {
                    sb.append(',');
                }
                first = false;
                sb.append("{\"date\":\"").append(escape(asText(row.get("statDate")))).append("\",");
                sb.append("\"borrow\":").append(asNumber(row.get("borrowCount"))).append(',');
                sb.append("\"ret\":").append(asNumber(row.get("returnCount"))).append('}');
            }
        }
        sb.append("]}");
        return sb.toString();
    }

    /**
     * 追加一个数值字段。
     *
     * @param sb    JSON 缓冲
     * @param key   字段名
     * @param value 值
     * @param first 是否首个字段
     */
    private void appendNumber(StringBuilder sb, String key, Object value, boolean first) {
        if (!first) {
            sb.append(',');
        }
        sb.append('"').append(key).append("\":").append(asNumber(value));
    }

    /**
     * 把任意数值对象转成 JSON 数字，null 视为 0。
     *
     * @param value 原值
     * @return 数字字符串
     */
    private String asNumber(Object value) {
        if (value == null) {
            return "0";
        }
        if (value instanceof Number) {
            return String.valueOf(((Number) value).longValue());
        }
        try {
            return String.valueOf(Long.parseLong(value.toString().trim()));
        } catch (NumberFormatException e) {
            return "0";
        }
    }

    /**
     * 取字符串值，null 返回空串。
     *
     * @param value 原值
     * @return 文本
     */
    private String asText(Object value) {
        return value == null ? "" : value.toString();
    }

    /**
     * 转义 JSON 字符串中的双引号、反斜杠与控制字符。
     *
     * @param text 原文
     * @return 转义后的文本
     */
    private String escape(String text) {
        if (text == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder(text.length() + 8);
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
}
