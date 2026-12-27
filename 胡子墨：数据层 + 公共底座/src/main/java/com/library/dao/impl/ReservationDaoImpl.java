package com.library.dao.impl;

import com.library.dao.ReservationDao;
import com.library.entity.Reservation;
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
 * ReservationDao 的 JDBC 实现。查询联表回填读者姓名与书名。
 * 全部 PreparedStatement 参数化，禁止拼接。
 */
public class ReservationDaoImpl implements ReservationDao {

    private static final String SELECT_BASE =
            "SELECT rs.reserve_id, rs.reader_id, rs.book_id, rs.reserve_time, rs.expire_time, rs.queue_no, "
            + "rs.status, rs.notify_time, rs.cancel_time, rs.remark, rs.create_time, rs.update_time, "
            + "r.real_name AS reader_name, bk.title AS book_title "
            + "FROM reservation rs "
            + "LEFT JOIN reader r ON rs.reader_id = r.reader_id "
            + "LEFT JOIN book bk ON rs.book_id = bk.book_id "
            + "WHERE 1 = 1";

    @Override
    public Reservation findById(int reserveId) {
        List<Object> params = new ArrayList<Object>();
        params.add(reserveId);
        List<Reservation> list = queryList(SELECT_BASE + " AND rs.reserve_id = ?", params);
        return list.isEmpty() ? null : list.get(0);
    }

    @Override
    public List<Reservation> findPage(Integer readerId, Integer status, int pageNo, int pageSize) {
        StringBuilder sql = new StringBuilder(SELECT_BASE);
        List<Object> params = new ArrayList<Object>();
        if (readerId != null) {
            sql.append(" AND rs.reader_id = ?");
            params.add(readerId);
        }
        if (status != null) {
            sql.append(" AND rs.status = ?");
            params.add(status);
        }
        sql.append(" ORDER BY rs.reserve_id DESC LIMIT ?, ?");
        params.add(SqlHelper.offset(pageNo, pageSize));
        params.add(pageSize < 1 ? 10 : pageSize);
        return queryList(sql.toString(), params);
    }

    @Override
    public int count(Integer readerId, Integer status) {
        StringBuilder sql = new StringBuilder("SELECT COUNT(*) FROM reservation rs WHERE 1 = 1");
        List<Object> params = new ArrayList<Object>();
        if (readerId != null) {
            sql.append(" AND rs.reader_id = ?");
            params.add(readerId);
        }
        if (status != null) {
            sql.append(" AND rs.status = ?");
            params.add(status);
        }
        return SqlHelper.queryInt(sql.toString(), params);
    }

    @Override
    public List<Reservation> findByReaderId(int readerId, Integer status) {
        StringBuilder sql = new StringBuilder(SELECT_BASE + " AND rs.reader_id = ?");
        List<Object> params = new ArrayList<Object>();
        params.add(readerId);
        if (status != null) {
            sql.append(" AND rs.status = ?");
            params.add(status);
        }
        sql.append(" ORDER BY rs.reserve_id DESC");
        return queryList(sql.toString(), params);
    }

    @Override
    public List<Reservation> findByBookId(int bookId, Integer status) {
        StringBuilder sql = new StringBuilder(SELECT_BASE + " AND rs.book_id = ?");
        List<Object> params = new ArrayList<Object>();
        params.add(bookId);
        if (status != null) {
            sql.append(" AND rs.status = ?");
            params.add(status);
        }
        sql.append(" ORDER BY rs.queue_no ASC");
        return queryList(sql.toString(), params);
    }

    @Override
    public Reservation findActive(int readerId, int bookId) {
        String sql = SELECT_BASE + " AND rs.reader_id = ? AND rs.book_id = ? AND rs.status IN (0, 1)";
        List<Object> params = new ArrayList<Object>();
        params.add(readerId);
        params.add(bookId);
        List<Reservation> list = queryList(sql, params);
        return list.isEmpty() ? null : list.get(0);
    }

    @Override
    public int countWaiting(int bookId) {
        List<Object> params = new ArrayList<Object>();
        params.add(bookId);
        return SqlHelper.queryInt("SELECT COUNT(*) FROM reservation WHERE book_id = ? AND status = 0", params);
    }

    @Override
    public int maxQueueNo(int bookId) {
        List<Object> params = new ArrayList<Object>();
        params.add(bookId);
        return SqlHelper.queryInt("SELECT COALESCE(MAX(queue_no), 0) FROM reservation WHERE book_id = ?", params);
    }

    @Override
    public int insert(Reservation reservation) {
        String sql = "INSERT INTO reservation (reader_id, book_id, reserve_time, expire_time, queue_no, status, "
                + "notify_time, cancel_time, remark, create_time) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, NOW())";
        Connection conn = null;
        PreparedStatement ps = null;
        ResultSet rs = null;
        try {
            conn = DBUtil.getConnection();
            ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            ps.setInt(1, reservation.getReaderId());
            ps.setInt(2, reservation.getBookId());
            ps.setTimestamp(3, reservation.getReserveTime() == null
                    ? new Timestamp(System.currentTimeMillis()) : reservation.getReserveTime());
            setNullableTimestamp(ps, 4, reservation.getExpireTime());
            ps.setInt(5, reservation.getQueueNo());
            ps.setInt(6, reservation.getStatus());
            setNullableTimestamp(ps, 7, reservation.getNotifyTime());
            setNullableTimestamp(ps, 8, reservation.getCancelTime());
            ps.setString(9, reservation.getRemark() == null ? "" : reservation.getRemark());
            int rows = ps.executeUpdate();
            if (rows > 0) {
                rs = ps.getGeneratedKeys();
                if (rs.next()) {
                    reservation.setReserveId(rs.getInt(1));
                }
            }
            return rows;
        } catch (SQLException e) {
            throw new RuntimeException("新增预约失败, readerId=" + reservation.getReaderId()
                    + ", bookId=" + reservation.getBookId(), e);
        } finally {
            DBUtil.closeQuietly(rs, ps);
        }
    }

    @Override
    public int updateStatus(int reserveId, int status, Timestamp cancelTime) {
        String sql = "UPDATE reservation SET status = ?" + (cancelTime == null ? "" : ", cancel_time = ?")
                + " WHERE reserve_id = ?";
        List<Object> params = new ArrayList<Object>();
        params.add(status);
        if (cancelTime != null) {
            params.add(cancelTime);
        }
        params.add(reserveId);
        return SqlHelper.update(sql, params);
    }

    @Override
    public int updateNotify(int reserveId, Timestamp notifyTime, Timestamp expireTime) {
        String sql = "UPDATE reservation SET status = 1, notify_time = ?, expire_time = ? WHERE reserve_id = ?";
        List<Object> params = new ArrayList<Object>();
        params.add(notifyTime == null ? new Timestamp(System.currentTimeMillis()) : notifyTime);
        params.add(expireTime);
        params.add(reserveId);
        return SqlHelper.update(sql, params);
    }

    @Override
    public int updateQueueNo(int reserveId, int queueNo) {
        List<Object> params = new ArrayList<Object>();
        params.add(queueNo);
        params.add(reserveId);
        return SqlHelper.update("UPDATE reservation SET queue_no = ? WHERE reserve_id = ?", params);
    }

    @Override
    public List<Reservation> findExpired(Timestamp now) {
        String sql = SELECT_BASE + " AND rs.status = 1 AND rs.expire_time IS NOT NULL AND rs.expire_time < ?";
        List<Object> params = new ArrayList<Object>();
        params.add(now == null ? new Timestamp(System.currentTimeMillis()) : now);
        return queryList(sql, params);
    }

    @Override
    public int delete(int reserveId) {
        List<Object> params = new ArrayList<Object>();
        params.add(reserveId);
        return SqlHelper.update("DELETE FROM reservation WHERE reserve_id = ?", params);
    }

    private void setNullableTimestamp(PreparedStatement ps, int index, Timestamp value) throws SQLException {
        if (value == null) {
            ps.setNull(index, Types.TIMESTAMP);
        } else {
            ps.setTimestamp(index, value);
        }
    }

    private List<Reservation> queryList(String sql, List<Object> params) {
        Connection conn = null;
        PreparedStatement ps = null;
        ResultSet rs = null;
        List<Reservation> list = new ArrayList<Reservation>();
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
            throw new RuntimeException("查询预约失败: " + sql, e);
        } finally {
            DBUtil.closeQuietly(rs, ps);
        }
    }

    private Reservation mapRow(ResultSet rs) throws SQLException {
        Reservation r = new Reservation();
        r.setReserveId(rs.getInt("reserve_id"));
        r.setReaderId(rs.getInt("reader_id"));
        r.setBookId(rs.getInt("book_id"));
        r.setReserveTime(rs.getTimestamp("reserve_time"));
        r.setExpireTime(rs.getTimestamp("expire_time"));
        r.setQueueNo(rs.getInt("queue_no"));
        r.setStatus(rs.getInt("status"));
        r.setNotifyTime(rs.getTimestamp("notify_time"));
        r.setCancelTime(rs.getTimestamp("cancel_time"));
        r.setRemark(rs.getString("remark"));
        r.setCreateTime(rs.getTimestamp("create_time"));
        r.setUpdateTime(rs.getTimestamp("update_time"));
        r.setReaderName(rs.getString("reader_name"));
        r.setBookTitle(rs.getString("book_title"));
        return r;
    }
}
