package com.library.dao.impl;

import com.library.dao.BorrowDao;
import com.library.entity.Borrow;
import com.library.util.DBUtil;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;

/**
 * BorrowDao 的 JDBC 实现。查询列表联表回填读者姓名与书名。
 * 全部 PreparedStatement 参数化，禁止拼接。
 */
public class BorrowDaoImpl implements BorrowDao {

    /** 借阅表字段 + 联表回填字段，子查询 as b / r / bk 别名固定 */
    private static final String SELECT_BASE =
            "SELECT b.borrow_id, b.reader_id, b.book_id, b.borrow_time, b.due_time, b.return_time, "
            + "b.renew_count, b.status, b.penalty_amount, b.penalty_paid, b.operator_id, b.remark, "
            + "b.create_time, b.update_time, r.real_name AS reader_name, bk.title AS book_title "
            + "FROM borrow b "
            + "LEFT JOIN reader r ON b.reader_id = r.reader_id "
            + "LEFT JOIN book bk ON b.book_id = bk.book_id "
            + "WHERE 1 = 1";

    @Override
    public Borrow findById(int borrowId) {
        List<Object> params = new ArrayList<Object>();
        params.add(borrowId);
        List<Borrow> list = queryList(SELECT_BASE + " AND b.borrow_id = ?", params);
        return list.isEmpty() ? null : list.get(0);
    }

    @Override
    public List<Borrow> findPage(Integer readerId, Integer status, String keyword, int pageNo, int pageSize) {
        StringBuilder sql = new StringBuilder(SELECT_BASE);
        List<Object> params = new ArrayList<Object>();
        appendConditions(sql, params, readerId, status, keyword);
        sql.append(" ORDER BY b.borrow_id DESC LIMIT ?, ?");
        params.add(SqlHelper.offset(pageNo, pageSize));
        params.add(pageSize < 1 ? 10 : pageSize);
        return queryList(sql.toString(), params);
    }

    @Override
    public int count(Integer readerId, Integer status, String keyword) {
        StringBuilder sql = new StringBuilder("SELECT COUNT(*) FROM borrow b "
                + "LEFT JOIN reader r ON b.reader_id = r.reader_id "
                + "LEFT JOIN book bk ON b.book_id = bk.book_id WHERE 1 = 1");
        List<Object> params = new ArrayList<Object>();
        appendConditions(sql, params, readerId, status, keyword);
        return SqlHelper.queryInt(sql.toString(), params);
    }

    @Override
    public List<Borrow> findByReaderId(int readerId, Integer status, int pageNo, int pageSize) {
        return findPage(Integer.valueOf(readerId), status, null, pageNo, pageSize);
    }

    @Override
    public int countByReaderId(int readerId, Integer status) {
        return count(Integer.valueOf(readerId), status, null);
    }

    @Override
    public Borrow findUnreturned(int readerId, int bookId) {
        String sql = SELECT_BASE + " AND b.reader_id = ? AND b.book_id = ? AND b.status IN (0, 2)";
        List<Object> params = new ArrayList<Object>();
        params.add(readerId);
        params.add(bookId);
        List<Borrow> list = queryList(sql, params);
        return list.isEmpty() ? null : list.get(0);
    }

    @Override
    public int countBorrowing(int readerId) {
        List<Object> params = new ArrayList<Object>();
        params.add(readerId);
        return SqlHelper.queryInt("SELECT COUNT(*) FROM borrow WHERE reader_id = ? AND status IN (0, 2)", params);
    }

    @Override
    public List<Borrow> findOverdue(Timestamp now) {
        String sql = SELECT_BASE + " AND b.status IN (0, 2) AND b.due_time < ? ORDER BY b.due_time ASC";
        List<Object> params = new ArrayList<Object>();
        params.add(now == null ? new Timestamp(System.currentTimeMillis()) : now);
        return queryList(sql, params);
    }

    @Override
    public int insert(Borrow borrow) {
        String sql = "INSERT INTO borrow (reader_id, book_id, borrow_time, due_time, return_time, renew_count, "
                + "status, penalty_amount, penalty_paid, operator_id, remark, create_time) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, NOW())";
        Connection conn = null;
        PreparedStatement ps = null;
        ResultSet rs = null;
        try {
            conn = DBUtil.getConnection();
            ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            ps.setInt(1, borrow.getReaderId());
            ps.setInt(2, borrow.getBookId());
            ps.setTimestamp(3, borrow.getBorrowTime() == null
                    ? new Timestamp(System.currentTimeMillis()) : borrow.getBorrowTime());
            ps.setTimestamp(4, borrow.getDueTime());
            if (borrow.getReturnTime() == null) {
                ps.setNull(5, java.sql.Types.TIMESTAMP);
            } else {
                ps.setTimestamp(5, borrow.getReturnTime());
            }
            ps.setInt(6, borrow.getRenewCount());
            ps.setInt(7, borrow.getStatus());
            ps.setBigDecimal(8, borrow.getPenaltyAmount() == null ? BigDecimal.ZERO : borrow.getPenaltyAmount());
            ps.setInt(9, borrow.getPenaltyPaid());
            if (borrow.getOperatorId() == null) {
                ps.setNull(10, java.sql.Types.INTEGER);
            } else {
                ps.setInt(10, borrow.getOperatorId().intValue());
            }
            ps.setString(11, borrow.getRemark() == null ? "" : borrow.getRemark());
            int rows = ps.executeUpdate();
            if (rows > 0) {
                rs = ps.getGeneratedKeys();
                if (rs.next()) {
                    borrow.setBorrowId(rs.getInt(1));
                }
            }
            return rows;
        } catch (SQLException e) {
            throw new RuntimeException("新增借阅记录失败, readerId=" + borrow.getReaderId()
                    + ", bookId=" + borrow.getBookId(), e);
        } finally {
            DBUtil.closeQuietly(rs, ps);
        }
    }

    @Override
    public int updateReturn(int borrowId, Timestamp returnTime, int status, BigDecimal penaltyAmount) {
        String sql = "UPDATE borrow SET return_time = ?, status = ?, penalty_amount = ? WHERE borrow_id = ?";
        List<Object> params = new ArrayList<Object>();
        params.add(returnTime == null ? new Timestamp(System.currentTimeMillis()) : returnTime);
        params.add(status);
        params.add(penaltyAmount == null ? BigDecimal.ZERO : penaltyAmount);
        params.add(borrowId);
        return SqlHelper.update(sql, params);
    }

    @Override
    public int updateRenew(int borrowId, Timestamp dueTime, int renewCount) {
        String sql = "UPDATE borrow SET due_time = ?, renew_count = ? WHERE borrow_id = ?";
        List<Object> params = new ArrayList<Object>();
        params.add(dueTime);
        params.add(renewCount);
        params.add(borrowId);
        return SqlHelper.update(sql, params);
    }

    @Override
    public int updateStatus(int borrowId, int status) {
        List<Object> params = new ArrayList<Object>();
        params.add(status);
        params.add(borrowId);
        return SqlHelper.update("UPDATE borrow SET status = ? WHERE borrow_id = ?", params);
    }

    /**
     * 仅更新罚金金额，不动归还时间与状态（逾期扫描专用）。
     *
     * @param borrowId      借阅记录主键
     * @param penaltyAmount 罚金金额
     * @return 影响行数
     */
    @Override
    public int updatePenaltyAmount(int borrowId, BigDecimal penaltyAmount) {
        String sql = "UPDATE borrow SET penalty_amount = ? WHERE borrow_id = ?";
        List<Object> params = new ArrayList<Object>();
        params.add(penaltyAmount == null ? BigDecimal.ZERO : penaltyAmount);
        params.add(borrowId);
        return SqlHelper.update(sql, params);
    }

    @Override
    public int updatePenaltyPaid(int borrowId, int penaltyPaid) {
        List<Object> params = new ArrayList<Object>();
        params.add(penaltyPaid);
        params.add(borrowId);
        return SqlHelper.update("UPDATE borrow SET penalty_paid = ? WHERE borrow_id = ?", params);
    }

    @Override
    public int delete(int borrowId) {
        List<Object> params = new ArrayList<Object>();
        params.add(borrowId);
        return SqlHelper.update("DELETE FROM borrow WHERE borrow_id = ?", params);
    }

    private void appendConditions(StringBuilder sql, List<Object> params,
                                  Integer readerId, Integer status, String keyword) {
        if (readerId != null) {
            sql.append(" AND b.reader_id = ?");
            params.add(readerId);
        }
        if (status != null) {
            sql.append(" AND b.status = ?");
            params.add(status);
        }
        if (keyword != null && keyword.trim().length() > 0) {
            sql.append(" AND (bk.title LIKE ? OR r.card_no LIKE ? OR r.real_name LIKE ?)");
            String like = "%" + keyword.trim() + "%";
            params.add(like);
            params.add(like);
            params.add(like);
        }
    }

    private List<Borrow> queryList(String sql, List<Object> params) {
        Connection conn = null;
        PreparedStatement ps = null;
        ResultSet rs = null;
        List<Borrow> list = new ArrayList<Borrow>();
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
            throw new RuntimeException("查询借阅记录失败: " + sql, e);
        } finally {
            DBUtil.closeQuietly(rs, ps);
        }
    }

    private Borrow mapRow(ResultSet rs) throws SQLException {
        Borrow borrow = new Borrow();
        borrow.setBorrowId(rs.getInt("borrow_id"));
        borrow.setReaderId(rs.getInt("reader_id"));
        borrow.setBookId(rs.getInt("book_id"));
        borrow.setBorrowTime(rs.getTimestamp("borrow_time"));
        borrow.setDueTime(rs.getTimestamp("due_time"));
        borrow.setReturnTime(rs.getTimestamp("return_time"));
        borrow.setRenewCount(rs.getInt("renew_count"));
        borrow.setStatus(rs.getInt("status"));
        borrow.setPenaltyAmount(rs.getBigDecimal("penalty_amount"));
        borrow.setPenaltyPaid(rs.getInt("penalty_paid"));
        borrow.setOperatorId(SqlHelper.getNullableInt(rs, "operator_id"));
        borrow.setRemark(rs.getString("remark"));
        borrow.setCreateTime(rs.getTimestamp("create_time"));
        borrow.setUpdateTime(rs.getTimestamp("update_time"));
        borrow.setReaderName(rs.getString("reader_name"));
        borrow.setBookTitle(rs.getString("book_title"));
        return borrow;
    }
}
