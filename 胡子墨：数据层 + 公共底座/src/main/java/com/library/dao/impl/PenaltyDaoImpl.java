package com.library.dao.impl;

import com.library.dao.PenaltyDao;
import com.library.entity.Penalty;
import com.library.util.DBUtil;

import java.math.BigDecimal;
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
 * PenaltyDao 的 JDBC 实现。查询联表回填读者姓名与书名。
 * 全部 PreparedStatement 参数化，禁止拼接。
 */
public class PenaltyDaoImpl implements PenaltyDao {

    private static final String SELECT_BASE =
            "SELECT p.penalty_id, p.reader_id, p.borrow_id, p.penalty_type, p.overdue_days, p.daily_rate, "
            + "p.amount, p.paid_status, p.paid_time, p.remark, p.create_time, "
            + "r.real_name AS reader_name, bk.title AS book_title "
            + "FROM penalty p "
            + "LEFT JOIN reader r ON p.reader_id = r.reader_id "
            + "LEFT JOIN borrow b ON p.borrow_id = b.borrow_id "
            + "LEFT JOIN book bk ON b.book_id = bk.book_id "
            + "WHERE 1 = 1";

    @Override
    public Penalty findById(int penaltyId) {
        List<Object> params = new ArrayList<Object>();
        params.add(penaltyId);
        List<Penalty> list = queryList(SELECT_BASE + " AND p.penalty_id = ?", params);
        return list.isEmpty() ? null : list.get(0);
    }

    @Override
    public List<Penalty> findByReaderId(int readerId, Integer paidStatus) {
        StringBuilder sql = new StringBuilder(SELECT_BASE + " AND p.reader_id = ?");
        List<Object> params = new ArrayList<Object>();
        params.add(readerId);
        if (paidStatus != null) {
            sql.append(" AND p.paid_status = ?");
            params.add(paidStatus);
        }
        sql.append(" ORDER BY p.penalty_id DESC");
        return queryList(sql.toString(), params);
    }

    @Override
    public List<Penalty> findByBorrowId(int borrowId) {
        List<Object> params = new ArrayList<Object>();
        params.add(borrowId);
        return queryList(SELECT_BASE + " AND p.borrow_id = ? ORDER BY p.penalty_id ASC", params);
    }

    @Override
    public List<Penalty> findPage(Integer readerId, Integer paidStatus, int pageNo, int pageSize) {
        StringBuilder sql = new StringBuilder(SELECT_BASE);
        List<Object> params = new ArrayList<Object>();
        if (readerId != null) {
            sql.append(" AND p.reader_id = ?");
            params.add(readerId);
        }
        if (paidStatus != null) {
            sql.append(" AND p.paid_status = ?");
            params.add(paidStatus);
        }
        sql.append(" ORDER BY p.penalty_id DESC LIMIT ?, ?");
        params.add(SqlHelper.offset(pageNo, pageSize));
        params.add(pageSize < 1 ? 10 : pageSize);
        return queryList(sql.toString(), params);
    }

    @Override
    public int count(Integer readerId, Integer paidStatus) {
        StringBuilder sql = new StringBuilder("SELECT COUNT(*) FROM penalty p WHERE 1 = 1");
        List<Object> params = new ArrayList<Object>();
        if (readerId != null) {
            sql.append(" AND p.reader_id = ?");
            params.add(readerId);
        }
        if (paidStatus != null) {
            sql.append(" AND p.paid_status = ?");
            params.add(paidStatus);
        }
        return SqlHelper.queryInt(sql.toString(), params);
    }

    @Override
    public BigDecimal sumUnpaid(int readerId) {
        List<Object> params = new ArrayList<Object>();
        params.add(readerId);
        return SqlHelper.queryDecimal(
                "SELECT COALESCE(SUM(amount), 0) FROM penalty WHERE reader_id = ? AND paid_status = 0", params);
    }

    @Override
    public BigDecimal sumPaid(int readerId) {
        List<Object> params = new ArrayList<Object>();
        params.add(readerId);
        return SqlHelper.queryDecimal(
                "SELECT COALESCE(SUM(amount), 0) FROM penalty WHERE reader_id = ? AND paid_status = 1", params);
    }

    @Override
    public int insert(Penalty penalty) {
        String sql = "INSERT INTO penalty (reader_id, borrow_id, penalty_type, overdue_days, daily_rate, amount, "
                + "paid_status, paid_time, remark, create_time) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, NOW())";
        Connection conn = null;
        PreparedStatement ps = null;
        ResultSet rs = null;
        try {
            conn = DBUtil.getConnection();
            ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            ps.setInt(1, penalty.getReaderId());
            if (penalty.getBorrowId() == null) {
                ps.setNull(2, Types.INTEGER);
            } else {
                ps.setInt(2, penalty.getBorrowId().intValue());
            }
            ps.setInt(3, penalty.getPenaltyType());
            ps.setInt(4, penalty.getOverdueDays());
            ps.setBigDecimal(5, penalty.getDailyRate() == null ? BigDecimal.ZERO : penalty.getDailyRate());
            ps.setBigDecimal(6, penalty.getAmount() == null ? BigDecimal.ZERO : penalty.getAmount());
            ps.setInt(7, penalty.getPaidStatus());
            if (penalty.getPaidTime() == null) {
                ps.setNull(8, Types.TIMESTAMP);
            } else {
                ps.setTimestamp(8, penalty.getPaidTime());
            }
            ps.setString(9, penalty.getRemark() == null ? "" : penalty.getRemark());
            int rows = ps.executeUpdate();
            if (rows > 0) {
                rs = ps.getGeneratedKeys();
                if (rs.next()) {
                    penalty.setPenaltyId(rs.getInt(1));
                }
            }
            return rows;
        } catch (SQLException e) {
            throw new RuntimeException("新增罚金失败, readerId=" + penalty.getReaderId(), e);
        } finally {
            DBUtil.closeQuietly(rs, ps);
        }
    }

    @Override
    public int updatePaid(int penaltyId, Timestamp paidTime) {
        String sql = "UPDATE penalty SET paid_status = 1, paid_time = ? WHERE penalty_id = ?";
        List<Object> params = new ArrayList<Object>();
        params.add(paidTime == null ? new Timestamp(System.currentTimeMillis()) : paidTime);
        params.add(penaltyId);
        return SqlHelper.update(sql, params);
    }

    @Override
    public int updatePaidByBorrowId(int borrowId, Timestamp paidTime) {
        String sql = "UPDATE penalty SET paid_status = 1, paid_time = ? WHERE borrow_id = ? AND paid_status = 0";
        List<Object> params = new ArrayList<Object>();
        params.add(paidTime == null ? new Timestamp(System.currentTimeMillis()) : paidTime);
        params.add(borrowId);
        return SqlHelper.update(sql, params);
    }

    @Override
    public int delete(int penaltyId) {
        List<Object> params = new ArrayList<Object>();
        params.add(penaltyId);
        return SqlHelper.update("DELETE FROM penalty WHERE penalty_id = ?", params);
    }

    private List<Penalty> queryList(String sql, List<Object> params) {
        Connection conn = null;
        PreparedStatement ps = null;
        ResultSet rs = null;
        List<Penalty> list = new ArrayList<Penalty>();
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
            throw new RuntimeException("查询罚金失败: " + sql, e);
        } finally {
            DBUtil.closeQuietly(rs, ps);
        }
    }

    private Penalty mapRow(ResultSet rs) throws SQLException {
        Penalty p = new Penalty();
        p.setPenaltyId(rs.getInt("penalty_id"));
        p.setReaderId(rs.getInt("reader_id"));
        p.setBorrowId(SqlHelper.getNullableInt(rs, "borrow_id"));
        p.setPenaltyType(rs.getInt("penalty_type"));
        p.setOverdueDays(rs.getInt("overdue_days"));
        p.setDailyRate(rs.getBigDecimal("daily_rate"));
        p.setAmount(rs.getBigDecimal("amount"));
        p.setPaidStatus(rs.getInt("paid_status"));
        p.setPaidTime(rs.getTimestamp("paid_time"));
        p.setRemark(rs.getString("remark"));
        p.setCreateTime(rs.getTimestamp("create_time"));
        p.setReaderName(rs.getString("reader_name"));
        p.setBookTitle(rs.getString("book_title"));
        return p;
    }
}
