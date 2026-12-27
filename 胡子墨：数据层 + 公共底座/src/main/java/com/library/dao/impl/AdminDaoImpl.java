package com.library.dao.impl;

import com.library.dao.AdminDao;
import com.library.entity.Admin;
import com.library.util.DBUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;

/**
 * AdminDao 的 JDBC 实现。全部使用 PreparedStatement 参数化，禁止字符串拼接。
 * 本类只关闭 ResultSet 与 PreparedStatement，连接由 Service 层通过 DBUtil.close() 释放。
 */
public class AdminDaoImpl implements AdminDao {

    private static final String COLUMNS =
            "admin_id, username, password, real_name, phone, role, status, create_time, last_login_time";

    @Override
    public Admin findById(int adminId) {
        List<Object> params = new ArrayList<Object>();
        params.add(adminId);
        String sql = "SELECT " + COLUMNS + " FROM admin WHERE admin_id = ?";
        return queryOne(sql, params);
    }

    @Override
    public Admin findByUsername(String username) {
        List<Object> params = new ArrayList<Object>();
        params.add(username);
        String sql = "SELECT " + COLUMNS + " FROM admin WHERE username = ?";
        return queryOne(sql, params);
    }

    @Override
    public List<Admin> findPage(String keyword, Integer role, Integer status, int pageNo, int pageSize) {
        StringBuilder sql = new StringBuilder("SELECT " + COLUMNS + " FROM admin WHERE 1 = 1");
        List<Object> params = new ArrayList<Object>();
        appendConditions(sql, params, keyword, role, status);
        sql.append(" ORDER BY admin_id ASC LIMIT ?, ?");
        params.add(SqlHelper.offset(pageNo, pageSize));
        params.add(pageSize < 1 ? 10 : pageSize);
        return queryList(sql.toString(), params);
    }

    @Override
    public int count(String keyword, Integer role, Integer status) {
        StringBuilder sql = new StringBuilder("SELECT COUNT(*) FROM admin WHERE 1 = 1");
        List<Object> params = new ArrayList<Object>();
        appendConditions(sql, params, keyword, role, status);
        return SqlHelper.queryInt(sql.toString(), params);
    }

    @Override
    public int insert(Admin admin) {
        String sql = "INSERT INTO admin (username, password, real_name, phone, role, status, create_time) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?)";
        Connection conn = null;
        PreparedStatement ps = null;
        ResultSet rs = null;
        try {
            conn = DBUtil.getConnection();
            ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, admin.getUsername());
            ps.setString(2, admin.getPassword());
            ps.setString(3, admin.getRealName() == null ? "" : admin.getRealName());
            ps.setString(4, admin.getPhone() == null ? "" : admin.getPhone());
            ps.setInt(5, admin.getRole());
            ps.setInt(6, admin.getStatus());
            ps.setTimestamp(7, admin.getCreateTime() == null
                    ? new Timestamp(System.currentTimeMillis()) : admin.getCreateTime());
            int rows = ps.executeUpdate();
            if (rows > 0) {
                rs = ps.getGeneratedKeys();
                if (rs.next()) {
                    admin.setAdminId(rs.getInt(1));
                }
            }
            return rows;
        } catch (SQLException e) {
            throw new RuntimeException("新增管理员失败, username=" + admin.getUsername(), e);
        } finally {
            DBUtil.closeQuietly(rs, ps);
        }
    }

    @Override
    public int update(Admin admin) {
        String sql = "UPDATE admin SET username = ?, real_name = ?, phone = ?, role = ?, status = ? WHERE admin_id = ?";
        List<Object> params = new ArrayList<Object>();
        params.add(admin.getUsername());
        params.add(admin.getRealName() == null ? "" : admin.getRealName());
        params.add(admin.getPhone() == null ? "" : admin.getPhone());
        params.add(admin.getRole());
        params.add(admin.getStatus());
        params.add(admin.getAdminId());
        return SqlHelper.update(sql, params);
    }

    @Override
    public int updatePassword(int adminId, String password) {
        String sql = "UPDATE admin SET password = ? WHERE admin_id = ?";
        List<Object> params = new ArrayList<Object>();
        params.add(password);
        params.add(adminId);
        return SqlHelper.update(sql, params);
    }

    @Override
    public int updateLastLoginTime(int adminId, Timestamp lastLoginTime) {
        String sql = "UPDATE admin SET last_login_time = ? WHERE admin_id = ?";
        List<Object> params = new ArrayList<Object>();
        params.add(lastLoginTime == null ? new Timestamp(System.currentTimeMillis()) : lastLoginTime);
        params.add(adminId);
        return SqlHelper.update(sql, params);
    }

    @Override
    public int delete(int adminId) {
        String sql = "DELETE FROM admin WHERE admin_id = ?";
        List<Object> params = new ArrayList<Object>();
        params.add(adminId);
        return SqlHelper.update(sql, params);
    }

    private void appendConditions(StringBuilder sql, List<Object> params,
                                  String keyword, Integer role, Integer status) {
        if (keyword != null && keyword.trim().length() > 0) {
            sql.append(" AND (username LIKE ? OR real_name LIKE ?)");
            String like = "%" + keyword.trim() + "%";
            params.add(like);
            params.add(like);
        }
        if (role != null) {
            sql.append(" AND role = ?");
            params.add(role);
        }
        if (status != null) {
            sql.append(" AND status = ?");
            params.add(status);
        }
    }

    private Admin queryOne(String sql, List<Object> params) {
        List<Admin> list = queryList(sql, params);
        return list.isEmpty() ? null : list.get(0);
    }

    private List<Admin> queryList(String sql, List<Object> params) {
        Connection conn = null;
        PreparedStatement ps = null;
        ResultSet rs = null;
        List<Admin> list = new ArrayList<Admin>();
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
            throw new RuntimeException("查询管理员失败: " + sql, e);
        } finally {
            DBUtil.closeQuietly(rs, ps);
        }
    }

    private Admin mapRow(ResultSet rs) throws SQLException {
        Admin admin = new Admin();
        admin.setAdminId(rs.getInt("admin_id"));
        admin.setUsername(rs.getString("username"));
        admin.setPassword(rs.getString("password"));
        admin.setRealName(rs.getString("real_name"));
        admin.setPhone(rs.getString("phone"));
        admin.setRole(rs.getInt("role"));
        admin.setStatus(rs.getInt("status"));
        admin.setCreateTime(rs.getTimestamp("create_time"));
        admin.setLastLoginTime(rs.getTimestamp("last_login_time"));
        return admin;
    }
}
