package com.library.dao.impl;

import com.library.dao.CreditLogDao;
import com.library.entity.CreditLog;
import com.library.util.DBUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

/**
 * CreditLogDao 的 JDBC 实现。流水只增不改，无 update / delete。
 * 全部 PreparedStatement 参数化，禁止拼接。
 */
public class CreditLogDaoImpl implements CreditLogDao {

    private static final String SELECT_BASE =
            "SELECT c.log_id, c.reader_id, c.change_score, c.before_score, c.after_score, c.change_type, "
            + "c.reason, c.ref_id, c.operator_id, c.create_time, r.real_name AS reader_name "
            + "FROM credit_log c "
            + "LEFT JOIN reader r ON c.reader_id = r.reader_id "
            + "WHERE 1 = 1";

    @Override
    public CreditLog findById(int logId) {
        List<Object> params = new ArrayList<Object>();
        params.add(logId);
        List<CreditLog> list = queryList(SELECT_BASE + " AND c.log_id = ?", params);
        return list.isEmpty() ? null : list.get(0);
    }

    @Override
    public List<CreditLog> findByReaderId(int readerId, int pageNo, int pageSize) {
        String sql = SELECT_BASE + " AND c.reader_id = ? ORDER BY c.log_id DESC LIMIT ?, ?";
        List<Object> params = new ArrayList<Object>();
        params.add(readerId);
        params.add(SqlHelper.offset(pageNo, pageSize));
        params.add(pageSize < 1 ? 10 : pageSize);
        return queryList(sql, params);
    }

    @Override
    public int countByReaderId(int readerId) {
        List<Object> params = new ArrayList<Object>();
        params.add(readerId);
        return SqlHelper.queryInt("SELECT COUNT(*) FROM credit_log WHERE reader_id = ?", params);
    }

    @Override
    public List<CreditLog> findPage(Integer readerId, Integer changeType, int pageNo, int pageSize) {
        StringBuilder sql = new StringBuilder(SELECT_BASE);
        List<Object> params = new ArrayList<Object>();
        if (readerId != null) {
            sql.append(" AND c.reader_id = ?");
            params.add(readerId);
        }
        if (changeType != null) {
            sql.append(" AND c.change_type = ?");
            params.add(changeType);
        }
        sql.append(" ORDER BY c.log_id DESC LIMIT ?, ?");
        params.add(SqlHelper.offset(pageNo, pageSize));
        params.add(pageSize < 1 ? 10 : pageSize);
        return queryList(sql.toString(), params);
    }

    @Override
    public int count(Integer readerId, Integer changeType) {
        StringBuilder sql = new StringBuilder("SELECT COUNT(*) FROM credit_log c WHERE 1 = 1");
        List<Object> params = new ArrayList<Object>();
        if (readerId != null) {
            sql.append(" AND c.reader_id = ?");
            params.add(readerId);
        }
        if (changeType != null) {
            sql.append(" AND c.change_type = ?");
            params.add(changeType);
        }
        return SqlHelper.queryInt(sql.toString(), params);
    }

    @Override
    public int insert(CreditLog creditLog) {
        String sql = "INSERT INTO credit_log (reader_id, change_score, before_score, after_score, change_type, "
                + "reason, ref_id, operator_id, create_time) VALUES (?, ?, ?, ?, ?, ?, ?, ?, NOW())";
        Connection conn = null;
        PreparedStatement ps = null;
        ResultSet rs = null;
        try {
            conn = DBUtil.getConnection();
            ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            ps.setInt(1, creditLog.getReaderId());
            ps.setInt(2, creditLog.getChangeScore());
            ps.setInt(3, creditLog.getBeforeScore());
            ps.setInt(4, creditLog.getAfterScore());
            ps.setInt(5, creditLog.getChangeType());
            ps.setString(6, creditLog.getReason() == null ? "" : creditLog.getReason());
            if (creditLog.getRefId() == null) {
                ps.setNull(7, Types.INTEGER);
            } else {
                ps.setInt(7, creditLog.getRefId().intValue());
            }
            if (creditLog.getOperatorId() == null) {
                ps.setNull(8, Types.INTEGER);
            } else {
                ps.setInt(8, creditLog.getOperatorId().intValue());
            }
            int rows = ps.executeUpdate();
            if (rows > 0) {
                rs = ps.getGeneratedKeys();
                if (rs.next()) {
                    creditLog.setLogId(rs.getInt(1));
                }
            }
            return rows;
        } catch (SQLException e) {
            throw new RuntimeException("新增信用流水失败, readerId=" + creditLog.getReaderId(), e);
        } finally {
            DBUtil.closeQuietly(rs, ps);
        }
    }

    private List<CreditLog> queryList(String sql, List<Object> params) {
        Connection conn = null;
        PreparedStatement ps = null;
        ResultSet rs = null;
        List<CreditLog> list = new ArrayList<CreditLog>();
        try {
            conn = DBUtil.getConnection();
            ps = conn.prepareStatement(sql);
            SqlHelper.bind(ps, params);
            rs = ps.executeQuery();
            while (rs.next()) {
                list.add(mapRow(rs));
            }
            return list;
        } catch (SQLException e) {
            throw new RuntimeException("查询信用流水失败: " + sql, e);
        } finally {
            DBUtil.closeQuietly(rs, ps);
        }
    }

    private CreditLog mapRow(ResultSet rs) throws SQLException {
        CreditLog c = new CreditLog();
        c.setLogId(rs.getInt("log_id"));
        c.setReaderId(rs.getInt("reader_id"));
        c.setChangeScore(rs.getInt("change_score"));
        c.setBeforeScore(rs.getInt("before_score"));
        c.setAfterScore(rs.getInt("after_score"));
        c.setChangeType(rs.getInt("change_type"));
        c.setReason(rs.getString("reason"));
        c.setRefId(SqlHelper.getNullableInt(rs, "ref_id"));
        c.setOperatorId(SqlHelper.getNullableInt(rs, "operator_id"));
        c.setCreateTime(rs.getTimestamp("create_time"));
        c.setReaderName(rs.getString("reader_name"));
        return c;
    }
}
