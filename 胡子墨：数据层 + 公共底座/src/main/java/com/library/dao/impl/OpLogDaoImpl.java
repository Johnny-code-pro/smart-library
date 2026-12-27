package com.library.dao.impl;

import com.library.dao.OpLogDao;
import com.library.entity.OpLog;
import com.library.util.DBUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

/**
 * OpLogDao 的 JDBC 实现。日志只增，只允许按时间清理历史。
 * 全部 PreparedStatement 参数化，禁止拼接。
 */
public class OpLogDaoImpl implements OpLogDao {

    private static final String SELECT_BASE =
            "SELECT o.log_id, o.admin_id, o.op_type, o.op_desc, o.ip, o.create_time, "
            + "a.real_name AS admin_name "
            + "FROM op_log o "
            + "LEFT JOIN admin a ON o.admin_id = a.admin_id "
            + "WHERE 1 = 1";

    @Override
    public OpLog findById(int logId) {
        List<Object> params = new ArrayList<Object>();
        params.add(logId);
        List<OpLog> list = queryList(SELECT_BASE + " AND o.log_id = ?", params);
        return list.isEmpty() ? null : list.get(0);
    }

    @Override
    public List<OpLog> findPage(Integer adminId, String opType, int pageNo, int pageSize) {
        StringBuilder sql = new StringBuilder(SELECT_BASE);
        List<Object> params = new ArrayList<Object>();
        if (adminId != null) {
            sql.append(" AND o.admin_id = ?");
            params.add(adminId);
        }
        if (opType != null && opType.trim().length() > 0) {
            sql.append(" AND o.op_type = ?");
            params.add(opType.trim());
        }
        sql.append(" ORDER BY o.log_id DESC LIMIT ?, ?");
        params.add(SqlHelper.offset(pageNo, pageSize));
        params.add(pageSize < 1 ? 10 : pageSize);
        return queryList(sql.toString(), params);
    }

    @Override
    public int count(Integer adminId, String opType) {
        StringBuilder sql = new StringBuilder("SELECT COUNT(*) FROM op_log o WHERE 1 = 1");
        List<Object> params = new ArrayList<Object>();
        if (adminId != null) {
            sql.append(" AND o.admin_id = ?");
            params.add(adminId);
        }
        if (opType != null && opType.trim().length() > 0) {
            sql.append(" AND o.op_type = ?");
            params.add(opType.trim());
        }
        return SqlHelper.queryInt(sql.toString(), params);
    }

    @Override
    public int insert(OpLog opLog) {
        String sql = "INSERT INTO op_log (admin_id, op_type, op_desc, ip, create_time) VALUES (?, ?, ?, ?, NOW())";
        Connection conn = null;
        PreparedStatement ps = null;
        ResultSet rs = null;
        try {
            conn = DBUtil.getConnection();
            ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            if (opLog.getAdminId() == null) {
                ps.setNull(1, Types.INTEGER);
            } else {
                ps.setInt(1, opLog.getAdminId().intValue());
            }
            ps.setString(2, opLog.getOpType() == null ? "" : opLog.getOpType());
            ps.setString(3, opLog.getOpDesc() == null ? "" : opLog.getOpDesc());
            ps.setString(4, opLog.getIp() == null ? "" : opLog.getIp());
            int rows = ps.executeUpdate();
            if (rows > 0) {
                rs = ps.getGeneratedKeys();
                if (rs.next()) {
                    opLog.setLogId(rs.getInt(1));
                }
            }
            return rows;
        } catch (SQLException e) {
            throw new RuntimeException("新增操作日志失败, opType=" + opLog.getOpType(), e);
        } finally {
            DBUtil.closeQuietly(rs, ps);
        }
    }

    @Override
    public int deleteBefore(Timestamp time) {
        List<Object> params = new ArrayList<Object>();
        params.add(time);
        return SqlHelper.update("DELETE FROM op_log WHERE create_time < ?", params);
    }

    private List<OpLog> queryList(String sql, List<Object> params) {
        Connection conn = null;
        PreparedStatement ps = null;
        ResultSet rs = null;
        List<OpLog> list = new ArrayList<OpLog>();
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
            throw new RuntimeException("查询操作日志失败: " + sql, e);
        } finally {
            DBUtil.closeQuietly(rs, ps);
        }
    }

    private OpLog mapRow(ResultSet rs) throws SQLException {
        OpLog o = new OpLog();
        o.setLogId(rs.getInt("log_id"));
        o.setAdminId(SqlHelper.getNullableInt(rs, "admin_id"));
        o.setOpType(rs.getString("op_type"));
        o.setOpDesc(rs.getString("op_desc"));
        o.setIp(rs.getString("ip"));
        o.setCreateTime(rs.getTimestamp("create_time"));
        o.setAdminName(rs.getString("admin_name"));
        return o;
    }
}
