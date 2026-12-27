package com.library.dao.impl;

import com.library.dao.ReaderDao;
import com.library.entity.Reader;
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
 * ReaderDao 的 JDBC 实现。全部 PreparedStatement 参数化，禁止拼接。
 * 只关闭 ResultSet 与 PreparedStatement，连接由 Service 层 DBUtil.close() 释放。
 */
public class ReaderDaoImpl implements ReaderDao {

    private static final String COLUMNS = "reader_id, card_no, username, password, real_name, college, gender, phone, email, avatar, "
            + "reader_type, credit_score, max_borrow, status, register_time, update_time";

    @Override
    public Reader findById(int readerId) {
        List<Object> params = new ArrayList<Object>();
        params.add(readerId);
        return queryOne("SELECT " + COLUMNS + " FROM reader WHERE reader_id = ?", params);
    }

    @Override
    public Reader findByCardNo(String cardNo) {
        List<Object> params = new ArrayList<Object>();
        params.add(cardNo);
        return queryOne("SELECT " + COLUMNS + " FROM reader WHERE card_no = ?", params);
    }

    @Override
    public Reader findByUsername(String username) {
        List<Object> params = new ArrayList<Object>();
        params.add(username);
        return queryOne("SELECT " + COLUMNS + " FROM reader WHERE username = ?", params);
    }

    @Override
    public List<Reader> findPage(String keyword, Integer status, int pageNo, int pageSize) {
        StringBuilder sql = new StringBuilder("SELECT " + COLUMNS + " FROM reader WHERE 1 = 1");
        List<Object> params = new ArrayList<Object>();
        appendConditions(sql, params, keyword, status);
        sql.append(" ORDER BY reader_id ASC LIMIT ?, ?");
        params.add(SqlHelper.offset(pageNo, pageSize));
        params.add(pageSize < 1 ? 10 : pageSize);
        return queryList(sql.toString(), params);
    }

    @Override
    public int count(String keyword, Integer status) {
        StringBuilder sql = new StringBuilder("SELECT COUNT(*) FROM reader WHERE 1 = 1");
        List<Object> params = new ArrayList<Object>();
        appendConditions(sql, params, keyword, status);
        return SqlHelper.queryInt(sql.toString(), params);
    }

    @Override
    public int insert(Reader reader) {
        String sql = "INSERT INTO reader (card_no, username, password, real_name, college, gender, phone, email, avatar, "
                + "reader_type, credit_score, max_borrow, status, register_time) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        Connection conn = null;
        PreparedStatement ps = null;
        ResultSet rs = null;
        try {
            conn = DBUtil.getConnection();
            ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, reader.getCardNo());
            ps.setString(2, reader.getUsername());
            ps.setString(3, reader.getPassword());
            ps.setString(4, reader.getRealName());
            ps.setString(5, reader.getCollege() == null ? "" : reader.getCollege());
            ps.setInt(6, reader.getGender());
            ps.setString(7, reader.getPhone() == null ? "" : reader.getPhone());
            ps.setString(8, reader.getEmail() == null ? "" : reader.getEmail());
            ps.setString(9, reader.getAvatar() == null ? "" : reader.getAvatar());
            ps.setInt(10, reader.getReaderType());
            ps.setInt(11, reader.getCreditScore());
            ps.setInt(12, reader.getMaxBorrow());
            ps.setInt(13, reader.getStatus());
            ps.setTimestamp(14, reader.getRegisterTime() == null
                    ? new Timestamp(System.currentTimeMillis()) : reader.getRegisterTime());
            int rows = ps.executeUpdate();
            if (rows > 0) {
                rs = ps.getGeneratedKeys();
                if (rs.next()) {
                    reader.setReaderId(rs.getInt(1));
                }
            }
            return rows;
        } catch (SQLException e) {
            throw new RuntimeException("新增读者失败, username=" + reader.getUsername(), e);
        } finally {
            DBUtil.closeQuietly(rs, ps);
        }
    }

    @Override
    public int update(Reader reader) {
        String sql = "UPDATE reader SET card_no = ?, username = ?, real_name = ?, college = ?, gender = ?, phone = ?, email = ?, "
                + "reader_type = ?, max_borrow = ?, status = ? WHERE reader_id = ?";
        List<Object> params = new ArrayList<Object>();
        params.add(reader.getCardNo());
        params.add(reader.getUsername());
        params.add(reader.getRealName());
        params.add(reader.getCollege() == null ? "" : reader.getCollege());
        params.add(reader.getGender());
        params.add(reader.getPhone() == null ? "" : reader.getPhone());
        params.add(reader.getEmail() == null ? "" : reader.getEmail());
        params.add(reader.getReaderType());
        params.add(reader.getMaxBorrow());
        params.add(reader.getStatus());
        params.add(reader.getReaderId());
        return SqlHelper.update(sql, params);
    }

    @Override
    public int updatePassword(int readerId, String password) {
        List<Object> params = new ArrayList<Object>();
        params.add(password);
        params.add(readerId);
        return SqlHelper.update("UPDATE reader SET password = ? WHERE reader_id = ?", params);
    }

    @Override
    public int updateCreditScore(int readerId, int creditScore) {
        List<Object> params = new ArrayList<Object>();
        params.add(creditScore);
        params.add(readerId);
        return SqlHelper.update("UPDATE reader SET credit_score = ? WHERE reader_id = ?", params);
    }

    @Override
    public int updateStatus(int readerId, int status) {
        List<Object> params = new ArrayList<Object>();
        params.add(status);
        params.add(readerId);
        return SqlHelper.update("UPDATE reader SET status = ? WHERE reader_id = ?", params);
    }

    @Override
    public int updateAvatar(int readerId, String avatar) {
        List<Object> params = new ArrayList<Object>();
        params.add(avatar == null ? "" : avatar);
        params.add(readerId);
        return SqlHelper.update("UPDATE reader SET avatar = ? WHERE reader_id = ?", params);
    }

    @Override
    public int delete(int readerId) {
        List<Object> params = new ArrayList<Object>();
        params.add(readerId);
        return SqlHelper.update("DELETE FROM reader WHERE reader_id = ?", params);
    }

    /**
     * 拼接 where 条件（无学院筛选），委托给带学院的重载。
     *
     * @param sql     SQL 构造器
     * @param params  参数列表
     * @param keyword 关键字，可为 null
     * @param status  状态过滤，可为 null
     */
    private void appendConditions(StringBuilder sql, List<Object> params, String keyword, Integer status) {
        appendConditions(sql, params, keyword, null, status);
    }

    /**
     * 拼接 where 条件，支持关键字、学院、状态三者组合。
     *
     * @param sql     SQL 构造器
     * @param params  参数列表
     * @param keyword 关键字，可为 null
     * @param college 学院精确匹配，可为 null
     * @param status  状态过滤，可为 null
     */
    private void appendConditions(StringBuilder sql, List<Object> params, String keyword,
                                  String college, Integer status) {
        if (keyword != null && keyword.trim().length() > 0) {
            sql.append(" AND (card_no LIKE ? OR username LIKE ? OR real_name LIKE ?)");
            String like = "%" + keyword.trim() + "%";
            params.add(like);
            params.add(like);
            params.add(like);
        }
        if (college != null && college.trim().length() > 0) {
            sql.append(" AND college = ?");
            params.add(college.trim());
        }
        if (status != null) {
            sql.append(" AND status = ?");
            params.add(status);
        }
    }

    /**
     * 分页查询读者（支持按学院筛选），对应任务书 A05「卡号/姓名/学院组合查询」。
     *
     * @param keyword  关键字，匹配 card_no、username、real_name，可为 null
     * @param college  学院精确匹配，可为 null 表示不限
     * @param status   状态过滤，可为 null 表示不限
     * @param pageNo   页码，从 1 开始
     * @param pageSize 每页条数
     * @return 读者列表
     */
    @Override
    public List<Reader> findPage(String keyword, String college, Integer status, int pageNo, int pageSize) {
        StringBuilder sql = new StringBuilder("SELECT " + COLUMNS + " FROM reader WHERE 1 = 1");
        List<Object> params = new ArrayList<Object>();
        appendConditions(sql, params, keyword, college, status);
        sql.append(" ORDER BY reader_id ASC LIMIT ?, ?");
        params.add(SqlHelper.offset(pageNo, pageSize));
        params.add(pageSize < 1 ? 10 : pageSize);
        return queryList(sql.toString(), params);
    }

    /**
     * 统计读者数量（支持按学院筛选）。
     *
     * @param keyword 关键字，可为 null
     * @param college 学院精确匹配，可为 null
     * @param status  状态过滤，可为 null
     * @return 记录数
     */
    @Override
    public int count(String keyword, String college, Integer status) {
        StringBuilder sql = new StringBuilder("SELECT COUNT(*) FROM reader WHERE 1 = 1");
        List<Object> params = new ArrayList<Object>();
        appendConditions(sql, params, keyword, college, status);
        return SqlHelper.queryInt(sql.toString(), params);
    }

    /**
     * 查询全部学院名称，供读者管理筛选下拉框使用。
     *
     * @return 学院名称列表，去重升序，空串不计入
     */
    @Override
    public List<String> findAllColleges() {
        String sql = "SELECT DISTINCT college FROM reader WHERE college <> '' ORDER BY college ASC";
        Connection conn = null;
        PreparedStatement ps = null;
        ResultSet rs = null;
        List<String> list = new ArrayList<String>();
        try {
            conn = DBUtil.getConnection();
            ps = conn.prepareStatement(sql);
            rs = ps.executeQuery();
            while (rs.next()) {
                list.add(rs.getString(1));
            }
            return list;
        } catch (SQLException e) {
            throw new RuntimeException("查询学院列表失败", e);
        } finally {
            DBUtil.closeQuietly(rs, ps);
        }
    }

    private Reader queryOne(String sql, List<Object> params) {
        List<Reader> list = queryList(sql, params);
        return list.isEmpty() ? null : list.get(0);
    }

    private List<Reader> queryList(String sql, List<Object> params) {
        Connection conn = null;
        PreparedStatement ps = null;
        ResultSet rs = null;
        List<Reader> list = new ArrayList<Reader>();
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
            throw new RuntimeException("查询读者失败: " + sql, e);
        } finally {
            DBUtil.closeQuietly(rs, ps);
        }
    }

    private Reader mapRow(ResultSet rs) throws SQLException {
        Reader reader = new Reader();
        reader.setReaderId(rs.getInt("reader_id"));
        reader.setCardNo(rs.getString("card_no"));
        reader.setUsername(rs.getString("username"));
        reader.setPassword(rs.getString("password"));
        reader.setRealName(rs.getString("real_name"));
        reader.setCollege(rs.getString("college"));
        reader.setGender(rs.getInt("gender"));
        reader.setPhone(rs.getString("phone"));
        reader.setEmail(rs.getString("email"));
        reader.setAvatar(rs.getString("avatar"));
        reader.setReaderType(rs.getInt("reader_type"));
        reader.setCreditScore(rs.getInt("credit_score"));
        reader.setMaxBorrow(rs.getInt("max_borrow"));
        reader.setStatus(rs.getInt("status"));
        reader.setRegisterTime(rs.getTimestamp("register_time"));
        reader.setUpdateTime(rs.getTimestamp("update_time"));
        return reader;
    }
}
