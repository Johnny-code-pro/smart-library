package com.library.servlet.admin;

import com.library.service.ReportService;
import com.library.service.impl.ReportServiceImpl;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import java.util.Map;

/**
 * 统计报表（模块 D · A09 四口径）：/admin/report/*
 *
 * <p>URL 与视图对应：</p>
 * <ul>
 *   <li>/admin/report/top     借阅排行 TOP N（默认 10，可传 20 / 30）</li>
 *   <li>/admin/report/overdue 逾期未还清单</li>
 *   <li>/admin/report/daily   近 N 天借还量趋势（默认 14 天，可传 7 / 30）</li>
 *   <li>/admin/report/stock   藏量 vs 在借量</li>
 * </ul>
 * <p>四个口径共用 report/index.jsp，靠 view 属性切换内容与页签选中态。</p>
 */
public class ReportServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    /** 统计天数上限，与 SQL 里 seq 生成的最大天数一致 */
    private static final int MAX_DAYS = 60;

    /** TOP 名次上限，防止一次拉全表 */
    private static final int MAX_TOP_N = 50;

    /** 默认统计天数 */
    private static final int DEFAULT_DAYS = 14;

    /** 默认 TOP 名次 */
    private static final int DEFAULT_TOP_N = 10;

    private final ReportService reportService = new ReportServiceImpl();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.setCharacterEncoding("UTF-8");

        String uri = request.getRequestURI();
        String view = "top";
        if (uri != null && uri.endsWith("/overdue")) {
            view = "overdue";
        } else if (uri != null && uri.endsWith("/daily")) {
            view = "daily";
        } else if (uri != null && uri.endsWith("/stock")) {
            view = "stock";
        }

        if ("overdue".equals(view)) {
            List<Map<String, Object>> overdueList = reportService.overdueList();
            request.setAttribute("overdueList", normalize(overdueList));
            request.setAttribute("overdueCount", Integer.valueOf(overdueList.size()));
        } else if ("daily".equals(view)) {
            // 越界（0、负数、超上限）一律回默认天数，服务层同口径，页面下拉也能正确回显
            int days = rangeOr(parseInt(request.getParameter("days"), DEFAULT_DAYS), 1, MAX_DAYS, DEFAULT_DAYS);
            List<Map<String, Object>> dailyList = normalize(reportService.dailyBorrowStats(days));
            request.setAttribute("dailyList", dailyList);
            request.setAttribute("days", Integer.valueOf(days));
            request.setAttribute("maxDaily", Integer.valueOf(maxDaily(dailyList)));
            request.setAttribute("sumBorrow", Integer.valueOf(sum(dailyList, "borrowCount")));
            request.setAttribute("sumReturn", Integer.valueOf(sum(dailyList, "returnCount")));
        } else if ("stock".equals(view)) {
            List<Map<String, Object>> stockList = reportService.stockVsBorrowed();
            request.setAttribute("stockList", stockList);
            request.setAttribute("stockBookCount", Integer.valueOf(stockList.size()));
        } else {
            int topN = rangeOr(parseInt(request.getParameter("topN"), DEFAULT_TOP_N), 1, MAX_TOP_N, DEFAULT_TOP_N);
            request.setAttribute("topList", reportService.topBorrowedBooks(topN));
            request.setAttribute("topN", Integer.valueOf(topN));
        }

        request.setAttribute("view", view);
        request.getRequestDispatcher("/WEB-INF/views/admin/report/index.jsp").forward(request, response);
    }

    /**
     * 把结果集里的 JDBC 8 时间类型转成 java.util.Date 家族，并补上可直接输出的文本列。
     *
     * <p>两件事一起做：</p>
     * <ol>
     *   <li>MySQL Connector/J 8 的 {@code rs.getObject()} 对 DATETIME 返回
     *       {@link java.time.LocalDateTime}、对 DATE 返回 {@link java.time.LocalDate}，
     *       这里统一转成 {@link java.sql.Timestamp} / {@link java.sql.Date}；</li>
     *   <li>页面需要的日期直接在这里格式化成字符串（borrowTimeText / dueTimeText /
     *       statDateShort / statDateFull），不依赖 JSTL 的 fmt 标签
     *       —— 本仓库下发的 JSTL 实现里该标签实测不生效。</li>
     * </ol>
     *
     * @param rows 报表原始行，可为 null
     * @return 处理后的行（原地修改并返回，便于链式调用）
     */
    private static List<Map<String, Object>> normalize(List<Map<String, Object>> rows) {
        if (rows == null) {
            return rows;
        }
        for (int i = 0; i < rows.size(); i++) {
            Map<String, Object> row = rows.get(i);
            for (Map.Entry<String, Object> entry : row.entrySet()) {
                Object value = entry.getValue();
                if (value instanceof java.time.LocalDateTime) {
                    entry.setValue(java.sql.Timestamp.valueOf((java.time.LocalDateTime) value));
                } else if (value instanceof java.time.LocalDate) {
                    entry.setValue(java.sql.Date.valueOf((java.time.LocalDate) value));
                }
            }
            putDateText(row, "borrowTimeText", TimeText.dateTime(dateOf(row.get("borrowTime"))));
            putDateText(row, "dueTimeText", TimeText.dateTime(dateOf(row.get("dueTime"))));
            putDateText(row, "statDateShort", TimeText.monthDay(dateOf(row.get("statDate"))));
            putDateText(row, "statDateFull", TimeText.date(dateOf(row.get("statDate"))));
        }
        return rows;
    }

    /**
     * 往行里放一个已格式化的日期文本列；源列为空时放空串，页面可直接输出。
     *
     * @param row    报表行
     * @param key    文本列名
     * @param text   已格式化的文本
     */
    private static void putDateText(Map<String, Object> row, String key, String text) {
        row.put(key, text == null ? "" : text);
    }

    /**
     * 把行里的时间值转成 {@link java.util.Date}，非日期类型返回 null。
     *
     * @param value 行里的值
     * @return Date 或 null
     */
    private static java.util.Date dateOf(Object value) {
        return value instanceof java.util.Date ? (java.util.Date) value : null;
    }

    /**
     * 取按日趋势里的最大值，供柱状图算高度百分比（分母至少为 1，避免除零）。
     *
     * @param rows 报表行
     * @return 借/还两个口径中的最大值
     */
    private static int maxDaily(List<Map<String, Object>> rows) {
        int max = 1;
        for (int i = 0; i < rows.size(); i++) {
            max = Math.max(max, intOf(rows.get(i).get("borrowCount")));
            max = Math.max(max, intOf(rows.get(i).get("returnCount")));
        }
        return max;
    }

    /**
     * 汇总某一列的合计值。
     *
     * @param rows 报表行
     * @param key  列名
     * @return 合计
     */
    private static int sum(List<Map<String, Object>> rows, String key) {
        int total = 0;
        for (int i = 0; i < rows.size(); i++) {
            total += intOf(rows.get(i).get(key));
        }
        return total;
    }

    private static int intOf(Object value) {
        return value instanceof Number ? ((Number) value).intValue() : 0;
    }

    private static int parseInt(String text, int defaultValue) {
        if (text == null || text.trim().length() == 0) {
            return defaultValue;
        }
        try {
            return Integer.parseInt(text.trim());
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    /**
     * 参数越界时回退到默认值，用于 TOP N / 天数这类下拉筛选，保证页面回显与服务层口径一致。
     *
     * @param value        原始值
     * @param min          下界
     * @param max          上界
     * @param defaultValue 越界时采用的默认值
     * @return 区间内的值或默认值
     */
    private static int rangeOr(int value, int min, int max, int defaultValue) {
        return value < min || value > max ? defaultValue : value;
    }
}
