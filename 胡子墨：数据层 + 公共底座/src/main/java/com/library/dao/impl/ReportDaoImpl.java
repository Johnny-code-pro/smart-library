package com.library.dao.impl;

import com.library.dao.ReportDao;
import com.library.util.DBUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * ReportDao 的 JDBC 实现。四条统计 SQL 全部 PreparedStatement 参数化。
 * 结果集转「列标签 -> 值」有序 Map，JSP 直接用表达式语言取 row 的 key 即可。
 */
public class ReportDaoImpl implements ReportDao {

    /** 报表一：借阅 TOP N */
    private static final String SQL_TOP_BORROWED =
            "SELECT bk.book_id         AS bookId, "
            + "       bk.title           AS title, "
            + "       bk.author          AS author, "
            + "       bk.category_name   AS categoryName, "
            + "       COUNT(b.borrow_id) AS borrowCount "
            + "FROM borrow b "
            + "INNER JOIN book bk ON b.book_id = bk.book_id "
            + "WHERE bk.deleted = 0 "
            + "GROUP BY bk.book_id, bk.title, bk.author, bk.category_name "
            + "ORDER BY borrowCount DESC, bk.book_id ASC "
            + "LIMIT ?";

    /** 报表二：逾期未还清单 */
    private static final String SQL_OVERDUE_LIST =
            "SELECT b.borrow_id                 AS borrowId, "
            + "       r.card_no                   AS cardNo, "
            + "       r.real_name                 AS readerName, "
            + "       r.phone                     AS phone, "
            + "       bk.title                    AS title, "
            + "       b.borrow_time               AS borrowTime, "
            + "       b.due_time                  AS dueTime, "
            + "       DATEDIFF(NOW(), b.due_time) AS overdueDays "
            + "FROM borrow b "
            + "INNER JOIN reader r ON b.reader_id = r.reader_id "
            + "INNER JOIN book bk ON b.book_id = bk.book_id "
            + "WHERE b.status IN (0, 2) AND b.due_time < NOW() "
            + "ORDER BY overdueDays DESC, b.borrow_id ASC";

    /** 报表三：按日借还量，seq 生成连续日期，无记录的天也返回 0 */
    private static final String SQL_DAILY_STATS =
            "SELECT d.stat_date AS statDate, "
            + "       (SELECT COUNT(*) FROM borrow b WHERE DATE(b.borrow_time) = d.stat_date) AS borrowCount, "
            + "       (SELECT COUNT(*) FROM borrow b WHERE b.return_time IS NOT NULL "
            + "          AND DATE(b.return_time) = d.stat_date) AS returnCount "
            + "FROM ( "
            + "    SELECT DATE_SUB(CURDATE(), INTERVAL seq DAY) AS stat_date "
            + "    FROM ( "
            + "        SELECT 0 AS seq UNION ALL SELECT 1 UNION ALL SELECT 2 UNION ALL SELECT 3 "
            + "        UNION ALL SELECT 4 UNION ALL SELECT 5 UNION ALL SELECT 6 UNION ALL SELECT 7 "
            + "        UNION ALL SELECT 8 UNION ALL SELECT 9 UNION ALL SELECT 10 UNION ALL SELECT 11 "
            + "        UNION ALL SELECT 12 UNION ALL SELECT 13 UNION ALL SELECT 14 UNION ALL SELECT 15 "
            + "        UNION ALL SELECT 16 UNION ALL SELECT 17 UNION ALL SELECT 18 UNION ALL SELECT 19 "
            + "        UNION ALL SELECT 20 UNION ALL SELECT 21 UNION ALL SELECT 22 UNION ALL SELECT 23 "
            + "        UNION ALL SELECT 24 UNION ALL SELECT 25 UNION ALL SELECT 26 UNION ALL SELECT 27 "
            + "        UNION ALL SELECT 28 UNION ALL SELECT 29 UNION ALL SELECT 30 UNION ALL SELECT 31 "
            + "        UNION ALL SELECT 32 UNION ALL SELECT 33 UNION ALL SELECT 34 UNION ALL SELECT 35 "
            + "        UNION ALL SELECT 36 UNION ALL SELECT 37 UNION ALL SELECT 38 UNION ALL SELECT 39 "
            + "        UNION ALL SELECT 40 UNION ALL SELECT 41 UNION ALL SELECT 42 UNION ALL SELECT 43 "
            + "        UNION ALL SELECT 44 UNION ALL SELECT 45 UNION ALL SELECT 46 UNION ALL SELECT 47 "
            + "        UNION ALL SELECT 48 UNION ALL SELECT 49 UNION ALL SELECT 50 UNION ALL SELECT 51 "
            + "        UNION ALL SELECT 52 UNION ALL SELECT 53 UNION ALL SELECT 54 UNION ALL SELECT 55 "
            + "        UNION ALL SELECT 56 UNION ALL SELECT 57 UNION ALL SELECT 58 UNION ALL SELECT 59 "
            + "        UNION ALL SELECT 60 "
            + "    ) AS seqs "
            + ") d "
            + "WHERE d.stat_date > DATE_SUB(CURDATE(), INTERVAL ? DAY) "
            + "ORDER BY d.stat_date ASC";

    /** 报表四：藏量 vs 在借量 */
    private static final String SQL_STOCK_VS_BORROWED =
            "SELECT bk.book_id           AS bookId, "
            + "       bk.title             AS title, "
            + "       bk.category_name     AS categoryName, "
            + "       bk.total_count       AS totalCount, "
            + "       bk.total_count - bk.available_count AS borrowedCount, "
            + "       bk.available_count   AS availableCount, "
            + "       ROUND((bk.total_count - bk.available_count) * 100.0 / bk.total_count, 1) AS borrowRate "
            + "FROM book bk "
            + "WHERE bk.total_count > 0 AND bk.deleted = 0 "
            + "ORDER BY borrowedCount DESC, bk.book_id ASC";

    /** 概览统计：单条 SQL 聚合，避免多次往返 */
    private static final String SQL_OVERVIEW =
            "SELECT (SELECT COUNT(*) FROM book WHERE deleted = 0)        AS bookKinds, "
            + "       COALESCE((SELECT SUM(total_count) FROM book WHERE deleted = 0), 0)     AS totalCopies, "
            + "       COALESCE((SELECT SUM(available_count) FROM book WHERE deleted = 0), 0) AS availCopies, "
            + "       (SELECT COUNT(*) FROM reader)                        AS readerCount, "
            + "       (SELECT COUNT(*) FROM borrow)                        AS borrowTotal, "
            + "       (SELECT COUNT(*) FROM borrow WHERE DATE(borrow_time) = CURDATE()) AS todayBorrow, "
            + "       (SELECT COUNT(*) FROM borrow WHERE return_time IS NOT NULL "
            + "          AND DATE(return_time) = CURDATE())                AS todayReturn, "
            + "       (SELECT COUNT(*) FROM reservation WHERE status IN (0, 1)) AS reserveActive, "
            + "       (SELECT COUNT(DISTINCT category_name) FROM book WHERE category_name <> '' AND deleted = 0) AS categoryCount";

    @Override
    public Map<String, Object> findOverview() {
        List<Map<String, Object>> list = query(SQL_OVERVIEW, new ArrayList<Object>());
        return list.isEmpty() ? new LinkedHashMap<String, Object>() : list.get(0);
    }

    @Override
    public List<Map<String, Object>> findTopBorrowedBooks(int topN) {
        List<Object> params = new ArrayList<Object>();
        params.add(topN < 1 ? 10 : topN);
        return query(SQL_TOP_BORROWED, params);
    }

    @Override
    public List<Map<String, Object>> findOverdueList() {
        return query(SQL_OVERDUE_LIST, new ArrayList<Object>());
    }

    @Override
    public List<Map<String, Object>> findDailyBorrowStats(int days) {
        List<Object> params = new ArrayList<Object>();
        params.add(days < 1 ? 30 : days);
        return query(SQL_DAILY_STATS, params);
    }

    @Override
    public List<Map<String, Object>> findStockVsBorrowed() {
        return query(SQL_STOCK_VS_BORROWED, new ArrayList<Object>());
    }

    /**
     * 把 JDBC 8 驱动返回的 java.time 类型统一转成 java.sql 类型。
     *
     * <p>MySQL Connector/J 8.x 的 {@code getObject()} 对 DATETIME 返回
     * {@link java.time.LocalDateTime}、对 DATE 返回 {@link java.time.LocalDate}，
     * 而 JSP 的 {@code <fmt:formatDate>} 只接受 {@link java.util.Date}，
     * 不转换会抛 ELException。直接在 DAO 出口统一，页面无需关心。</p>
     *
     * @param value 原始列值
     * @return 转换后的值，非时间类型原样返回
     */
    private Object normalize(Object value) {
        if (value instanceof java.time.LocalDateTime) {
            return java.sql.Timestamp.valueOf((java.time.LocalDateTime) value);
        }
        if (value instanceof java.time.LocalDate) {
            return java.sql.Date.valueOf((java.time.LocalDate) value);
        }
        if (value instanceof java.time.LocalTime) {
            return java.sql.Time.valueOf((java.time.LocalTime) value);
        }
        return value;
    }

    private List<Map<String, Object>> query(String sql, List<Object> params) {
        Connection conn = null;
        PreparedStatement ps = null;
        ResultSet rs = null;
        List<Map<String, Object>> list = new ArrayList<Map<String, Object>>();
        try {
            conn = DBUtil.getConnection();
            ps = conn.prepareStatement(sql);
            SqlHelper.bind(ps, params);
            rs = ps.executeQuery();
            ResultSetMetaData meta = rs.getMetaData();
            int count = meta.getColumnCount();
            while (rs.next()) {
                Map<String, Object> row = new LinkedHashMap<String, Object>();
                for (int i = 1; i <= count; i++) {
                    row.put(meta.getColumnLabel(i), normalize(rs.getObject(i)));
                }
                list.add(row);
            }
            return list;
        } catch (SQLException e) {
            throw new RuntimeException("执行报表查询失败: " + sql, e);
        } finally {
            DBUtil.closeQuietly(rs, ps);
        }
    }
}
