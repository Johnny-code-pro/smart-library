package com.library.dao.impl;

import com.library.util.DBUtil;

import java.math.BigDecimal;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.util.List;

/**
 * DaoImpl 内部共用的 JDBC 小工具：参数按序绑定、分页偏移量计算、可空值读取。
 * 只为消除各实现类里的重复样板，不对外暴露业务语义。
 */
final class SqlHelper {

    private SqlHelper() {
    }

    /**
     * 按 List 顺序给 PreparedStatement 的 1..n 个占位符绑定参数，null 走 setNull。
     *
     * @param ps     PreparedStatement
     * @param params 参数列表，允许为 null 或空
     * @throws SQLException 绑定失败
     */
    static void bind(PreparedStatement ps, List<Object> params) throws SQLException {
        if (params == null) {
            return;
        }
        for (int i = 0; i < params.size(); i++) {
            bindOne(ps, i + 1, params.get(i));
        }
    }

    /**
     * 给单个占位符绑定值，自动识别常用类型。
     *
     * @param ps    PreparedStatement
     * @param index 占位符下标，从 1 开始
     * @param value 值，可为 null
     * @throws SQLException 绑定失败
     */
    static void bindOne(PreparedStatement ps, int index, Object value) throws SQLException {
        if (value == null) {
            ps.setNull(index, Types.VARCHAR);
        } else if (value instanceof String) {
            ps.setString(index, (String) value);
        } else if (value instanceof Integer) {
            ps.setInt(index, (Integer) value);
        } else if (value instanceof Long) {
            ps.setLong(index, (Long) value);
        } else if (value instanceof BigDecimal) {
            ps.setBigDecimal(index, (BigDecimal) value);
        } else if (value instanceof Timestamp) {
            ps.setTimestamp(index, (Timestamp) value);
        } else if (value instanceof java.sql.Date) {
            ps.setDate(index, (java.sql.Date) value);
        } else if (value instanceof Boolean) {
            ps.setBoolean(index, (Boolean) value);
        } else {
            ps.setObject(index, value);
        }
    }

    /**
     * 计算分页偏移量，页码与每页条数非法时回落到 1 / 10。
     *
     * @param pageNo   页码，从 1 开始
     * @param pageSize 每页条数
     * @return offset 值
     */
    static int offset(int pageNo, int pageSize) {
        int page = pageNo < 1 ? 1 : pageNo;
        int size = pageSize < 1 ? 10 : pageSize;
        return (page - 1) * size;
    }

    /**
     * 读可空 int 列，SQL NULL 返回 null。
     *
     * @param rs     ResultSet
     * @param column 列名
     * @return 值或 null
     * @throws SQLException 读取失败
     */
    static Integer getNullableInt(ResultSet rs, String column) throws SQLException {
        int value = rs.getInt(column);
        return rs.wasNull() ? null : Integer.valueOf(value);
    }

    /**
     * 执行一条更新语句，返回影响行数。
     *
     * @param sql    SQL
     * @param params 参数列表
     * @return 影响行数
     */
    static int update(String sql, List<Object> params) {
        java.sql.Connection conn = null;
        PreparedStatement ps = null;
        try {
            conn = DBUtil.getConnection();
            ps = conn.prepareStatement(sql);
            bind(ps, params);
            return ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("执行更新失败: " + sql, e);
        } finally {
            DBUtil.closeQuietly(ps);
        }
    }

    /**
     * 执行一条统计语句，返回首行首列的 int 值，无结果返回 0。
     *
     * @param sql    SQL
     * @param params 参数列表
     * @return 统计值
     */
    static int queryInt(String sql, List<Object> params) {
        java.sql.Connection conn = null;
        PreparedStatement ps = null;
        ResultSet rs = null;
        try {
            conn = DBUtil.getConnection();
            ps = conn.prepareStatement(sql);
            bind(ps, params);
            rs = ps.executeQuery();
            if (rs.next()) {
                return rs.getInt(1);
            }
            return 0;
        } catch (SQLException e) {
            throw new RuntimeException("执行统计失败: " + sql, e);
        } finally {
            DBUtil.closeQuietly(rs, ps);
        }
    }

    /**
     * 执行一条统计语句，返回首行首列金额，无记录返回 0.00。
     *
     * @param sql    SQL
     * @param params 参数列表
     * @return 金额合计
     */
    static BigDecimal queryDecimal(String sql, List<Object> params) {
        java.sql.Connection conn = null;
        PreparedStatement ps = null;
        ResultSet rs = null;
        try {
            conn = DBUtil.getConnection();
            ps = conn.prepareStatement(sql);
            bind(ps, params);
            rs = ps.executeQuery();
            if (rs.next()) {
                BigDecimal value = rs.getBigDecimal(1);
                return value == null ? BigDecimal.ZERO : value;
            }
            return BigDecimal.ZERO;
        } catch (SQLException e) {
            throw new RuntimeException("执行金额统计失败: " + sql, e);
        } finally {
            DBUtil.closeQuietly(rs, ps);
        }
    }
}
