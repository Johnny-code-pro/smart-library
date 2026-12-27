package com.library.service.support;

import com.library.dao.BookDao;
import com.library.dao.BorrowDao;
import com.library.dao.PenaltyDao;
import com.library.dao.ReaderDao;
import com.library.dao.ReservationDao;
import com.library.entity.Book;
import com.library.entity.Borrow;
import com.library.entity.Penalty;
import com.library.entity.Reader;
import com.library.entity.Reservation;
import com.library.util.DBUtil;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * <b>精简 JDBC 自测桩</b>（成员 C 自带，位于自己的目录，不占用 A 的包）。
 *
 * <p>背景：组长 README 第 9 节说明「DaoImpl 尚未实现（D2 交付）」，仓库里只有 8 个接口。
 * 为了让成员 C 的借还流程在 D1 就能连真实数据库跑通，这里提供 5 个 DAO 的
 * <b>最小可用实现</b>，只覆盖借阅模块实际调用的方法；后台分页等与 C 无关的方法
 * 返回空结果并标注，等待 A 的正式实现。</p>
 *
 * <p><b>严格遵循 DBUtil 规矩</b>：所有连接取自 {@code DBUtil.getConnection()}；
 * 只关闭 ResultSet / PreparedStatement，<b>绝不关闭 Connection</b>；
 * 事务由 BorrowService 通过 DBUtil 统一控制。</p>
 *
 * <p>本文件只是联调期间的过渡件：A 交付 {@code com.library.dao.impl.*DaoImpl} 后，
 * {@code DaoProvider} 会自动切换，本文件可整体删除，业务代码一行不用改。</p>
 */
public final class SimpleJdbcDaos {

    private SimpleJdbcDaos() {
    }

    /** 按接口类型创建对应桩实现；未支持的接口返回 null。 */
    public static <T> T create(Class<T> iface) {
        if (iface == ReaderDao.class) {
            return iface.cast(new ReaderDaoStub());
        }
        if (iface == BookDao.class) {
            return iface.cast(new BookDaoStub());
        }
        if (iface == BorrowDao.class) {
            return iface.cast(new BorrowDaoStub());
        }
        if (iface == ReservationDao.class) {
            return iface.cast(new ReservationDaoStub());
        }
        if (iface == PenaltyDao.class) {
            return iface.cast(new PenaltyDaoStub());
        }
        return null;
    }

    // =====================================================================
    // 通用 JDBC 辅助：连接一律来自 DBUtil，绝不关闭 Connection
    // =====================================================================

    private interface Mapper<T> {
        T map(ResultSet rs) throws SQLException;
    }

    private static final class Jdbc {

        private Jdbc() {
        }

        static <T> List<T> list(String sql, Mapper<T> mapper, Object... params) {
            PreparedStatement ps = null;
            ResultSet rs = null;
            try {
                Connection c = DBUtil.getConnection();
                ps = c.prepareStatement(sql);
                bind(ps, params);
                rs = ps.executeQuery();
                List<T> result = new ArrayList<T>();
                while (rs.next()) {
                    result.add(mapper.map(rs));
                }
                return result;
            } catch (SQLException e) {
                throw new RuntimeException("[自测桩] 查询失败: " + sql, e);
            } finally {
                DBUtil.closeQuietly(rs, ps);
            }
        }

        static <T> T one(String sql, Mapper<T> mapper, Object... params) {
            List<T> l = list(sql, mapper, params);
            return l.isEmpty() ? null : l.get(0);
        }

        static int update(String sql, Object... params) {
            PreparedStatement ps = null;
            try {
                Connection c = DBUtil.getConnection();
                ps = c.prepareStatement(sql);
                bind(ps, params);
                return ps.executeUpdate();
            } catch (SQLException e) {
                throw new RuntimeException("[自测桩] 更新失败: " + sql, e);
            } finally {
                DBUtil.closeQuietly(ps);
            }
        }

        /** 插入并回填自增主键。 */
        static int insertGetId(String sql, Object... params) {
            PreparedStatement ps = null;
            ResultSet rs = null;
            try {
                Connection c = DBUtil.getConnection();
                ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
                bind(ps, params);
                ps.executeUpdate();
                rs = ps.getGeneratedKeys();
                if (rs != null && rs.next()) {
                    return rs.getInt(1);
                }
                return 0;
            } catch (SQLException e) {
                throw new RuntimeException("[自测桩] 新增失败: " + sql, e);
            } finally {
                DBUtil.closeQuietly(rs, ps);
            }
        }

        static Integer oneInt(String sql, Object... params) {
            return one(sql, new Mapper<Integer>() {
                @Override
                public Integer map(ResultSet rs) throws SQLException {
                    return Integer.valueOf(rs.getInt(1));
                }
            }, params);
        }

        static BigDecimal oneDecimal(String sql, Object... params) {
            return one(sql, new Mapper<BigDecimal>() {
                @Override
                public BigDecimal map(ResultSet rs) throws SQLException {
                    return rs.getBigDecimal(1);
                }
            }, params);
        }

        private static void bind(PreparedStatement ps, Object[] params) throws SQLException {
            if (params == null) {
                return;
            }
            for (int i = 0; i < params.length; i++) {
                ps.setObject(i + 1, params[i]);
            }
        }
    }

    private static int intOrZero(Integer v) {
        return v == null ? 0 : v.intValue();
    }

    private static Integer boxedInt(ResultSet rs, String col) throws SQLException {
        Object o = rs.getObject(col);
        return o == null ? null : Integer.valueOf(((Number) o).intValue());
    }

    // =====================================================================
    // RowMapper：把 ResultSet 映射成组长 com.library.entity 的实体
    // =====================================================================

    private static final String BORROW_SELECT =
            "SELECT b.*, r.real_name AS reader_name, k.title AS book_title "
                    + "FROM borrow b "
                    + "LEFT JOIN reader r ON b.reader_id = r.reader_id "
                    + "LEFT JOIN book k ON b.book_id = k.book_id ";

    private static final String RES_SELECT =
            "SELECT s.*, r.real_name AS reader_name, k.title AS book_title "
                    + "FROM reservation s "
                    + "LEFT JOIN reader r ON s.reader_id = r.reader_id "
                    + "LEFT JOIN book k ON s.book_id = k.book_id ";

    private static final Mapper<Reader> READER_MAP = new Mapper<Reader>() {
        @Override
        public Reader map(ResultSet rs) throws SQLException {
            Reader r = new Reader();
            r.setReaderId(rs.getInt("reader_id"));
            r.setCardNo(rs.getString("card_no"));
            r.setUsername(rs.getString("username"));
            r.setPassword(rs.getString("password"));
            r.setRealName(rs.getString("real_name"));
            r.setGender(rs.getInt("gender"));
            r.setPhone(rs.getString("phone"));
            r.setEmail(rs.getString("email"));
            r.setReaderType(rs.getInt("reader_type"));
            r.setCreditScore(rs.getInt("credit_score"));
            r.setMaxBorrow(rs.getInt("max_borrow"));
            r.setStatus(rs.getInt("status"));
            r.setRegisterTime(rs.getTimestamp("register_time"));
            r.setUpdateTime(rs.getTimestamp("update_time"));
            return r;
        }
    };

    private static final Mapper<Book> BOOK_MAP = new Mapper<Book>() {
        @Override
        public Book map(ResultSet rs) throws SQLException {
            Book b = new Book();
            b.setBookId(rs.getInt("book_id"));
            b.setIsbn(rs.getString("isbn"));
            b.setTitle(rs.getString("title"));
            b.setAuthor(rs.getString("author"));
            b.setPublisher(rs.getString("publisher"));
            b.setPublishDate(rs.getDate("publish_date"));
            b.setCategoryName(rs.getString("category_name"));
            b.setPrice(rs.getBigDecimal("price"));
            b.setLocation(rs.getString("location"));
            b.setTotalCount(rs.getInt("total_count"));
            b.setAvailableCount(rs.getInt("available_count"));
            b.setCoverPath(rs.getString("cover_path"));
            b.setSummary(rs.getString("summary"));
            b.setStatus(rs.getInt("status"));
            b.setCreateTime(rs.getTimestamp("create_time"));
            b.setUpdateTime(rs.getTimestamp("update_time"));
            return b;
        }
    };

    private static final Mapper<Borrow> BORROW_MAP = new Mapper<Borrow>() {
        @Override
        public Borrow map(ResultSet rs) throws SQLException {
            Borrow b = new Borrow();
            b.setBorrowId(rs.getInt("borrow_id"));
            b.setReaderId(rs.getInt("reader_id"));
            b.setBookId(rs.getInt("book_id"));
            b.setBorrowTime(rs.getTimestamp("borrow_time"));
            b.setDueTime(rs.getTimestamp("due_time"));
            b.setReturnTime(rs.getTimestamp("return_time"));
            b.setRenewCount(rs.getInt("renew_count"));
            b.setStatus(rs.getInt("status"));
            b.setPenaltyAmount(rs.getBigDecimal("penalty_amount"));
            b.setPenaltyPaid(rs.getInt("penalty_paid"));
            b.setOperatorId(boxedInt(rs, "operator_id"));
            b.setRemark(rs.getString("remark"));
            b.setCreateTime(rs.getTimestamp("create_time"));
            b.setUpdateTime(rs.getTimestamp("update_time"));
            b.setReaderName(rs.getString("reader_name"));
            b.setBookTitle(rs.getString("book_title"));
            return b;
        }
    };

    private static final Mapper<Reservation> RES_MAP = new Mapper<Reservation>() {
        @Override
        public Reservation map(ResultSet rs) throws SQLException {
            Reservation s = new Reservation();
            s.setReserveId(rs.getInt("reserve_id"));
            s.setReaderId(rs.getInt("reader_id"));
            s.setBookId(rs.getInt("book_id"));
            s.setReserveTime(rs.getTimestamp("reserve_time"));
            s.setExpireTime(rs.getTimestamp("expire_time"));
            s.setQueueNo(rs.getInt("queue_no"));
            s.setStatus(rs.getInt("status"));
            s.setNotifyTime(rs.getTimestamp("notify_time"));
            s.setCancelTime(rs.getTimestamp("cancel_time"));
            s.setRemark(rs.getString("remark"));
            s.setCreateTime(rs.getTimestamp("create_time"));
            s.setUpdateTime(rs.getTimestamp("update_time"));
            s.setReaderName(rs.getString("reader_name"));
            s.setBookTitle(rs.getString("book_title"));
            return s;
        }
    };

    private static final Mapper<Penalty> PENALTY_MAP = new Mapper<Penalty>() {
        @Override
        public Penalty map(ResultSet rs) throws SQLException {
            Penalty p = new Penalty();
            p.setPenaltyId(rs.getInt("penalty_id"));
            p.setReaderId(rs.getInt("reader_id"));
            p.setBorrowId(boxedInt(rs, "borrow_id"));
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
    };

    // =====================================================================
    // ReaderDao
    // =====================================================================

    public static final class ReaderDaoStub implements ReaderDao {
        @Override
        public Reader findById(int readerId) {
            return Jdbc.one("SELECT * FROM reader WHERE reader_id=?", READER_MAP,
                    Integer.valueOf(readerId));
        }

        @Override
        public Reader findByCardNo(String cardNo) {
            return Jdbc.one("SELECT * FROM reader WHERE card_no=?", READER_MAP, cardNo);
        }

        @Override
        public Reader findByUsername(String username) {
            return Jdbc.one("SELECT * FROM reader WHERE username=?", READER_MAP, username);
        }

        @Override
        public List<Reader> findPage(String keyword, Integer status, int pageNo, int pageSize) {
            return Collections.emptyList();   // 后台分页由 A 的实现提供
        }

        @Override
        public int count(String keyword, Integer status) {
            return 0;
        }

        @Override
        public int insert(Reader reader) {
            throw new UnsupportedOperationException("[自测桩] ReaderDao.insert 由 A 实现");
        }

        @Override
        public int update(Reader reader) {
            throw new UnsupportedOperationException("[自测桩] ReaderDao.update 由 A 实现");
        }

        @Override
        public int updatePassword(int readerId, String password) {
            throw new UnsupportedOperationException("[自测桩] ReaderDao.updatePassword 由 A 实现");
        }

        @Override
        public int updateCreditScore(int readerId, int creditScore) {
            // 信用分归 D，但保留可写实现，便于联调
            return Jdbc.update("UPDATE reader SET credit_score=? WHERE reader_id=?",
                    Integer.valueOf(creditScore), Integer.valueOf(readerId));
        }

        @Override
        public int updateStatus(int readerId, int status) {
            return Jdbc.update("UPDATE reader SET status=? WHERE reader_id=?",
                    Integer.valueOf(status), Integer.valueOf(readerId));
        }

        @Override
        public int delete(int readerId) {
            throw new UnsupportedOperationException("[自测桩] ReaderDao.delete 由 A 实现");
        }
    }

    // =====================================================================
    // BookDao
    // =====================================================================

    public static final class BookDaoStub implements BookDao {
        @Override
        public Book findById(int bookId) {
            return Jdbc.one("SELECT * FROM book WHERE book_id=?", BOOK_MAP,
                    Integer.valueOf(bookId));
        }

        @Override
        public Book findByIsbn(String isbn) {
            return Jdbc.one("SELECT * FROM book WHERE isbn=?", BOOK_MAP, isbn);
        }

        @Override
        public List<Book> findPage(String keyword, String categoryName, Integer status,
                                   int pageNo, int pageSize) {
            return Collections.emptyList();
        }

        @Override
        public int count(String keyword, String categoryName, Integer status) {
            return 0;
        }

        @Override
        public List<Book> findDeletedPage(String keyword, String categoryName, Integer status,
                                          int pageNo, int pageSize) {
            return Collections.emptyList();
        }

        @Override
        public int findDeletedCount(String keyword, String categoryName, Integer status) {
            return 0;
        }

        @Override
        public List<String> findAllCategories() {
            return Collections.emptyList();
        }

        @Override
        public List<Book> findAvailable(String keyword, int limit) {
            return Jdbc.list("SELECT * FROM book WHERE deleted=0 AND status=1 AND available_count>0 "
                    + "ORDER BY book_id LIMIT ?", BOOK_MAP, Integer.valueOf(limit));
        }

        @Override
        public List<Book> findByKeyword(String keyword, int limit) {
            // 与 BookDaoImpl 保持一致：关键词匹配 title / author / isbn，空关键词则不过滤
            if (keyword != null && keyword.trim().length() > 0) {
                String like = "%" + keyword.trim() + "%";
                return Jdbc.list("SELECT * FROM book WHERE deleted=0 AND status=1 "
                                + "AND (title LIKE ? OR author LIKE ? OR isbn LIKE ?) "
                                + "ORDER BY create_time DESC LIMIT ?",
                        BOOK_MAP, like, like, like, Integer.valueOf(limit < 1 ? 10 : limit));
            }
            return Jdbc.list("SELECT * FROM book WHERE deleted=0 AND status=1 "
                            + "ORDER BY create_time DESC LIMIT ?",
                    BOOK_MAP, Integer.valueOf(limit < 1 ? 10 : limit));
        }

        @Override
        public int insert(Book book) {
            throw new UnsupportedOperationException("[自测桩] BookDao.insert 由 A 实现");
        }

        @Override
        public int update(Book book) {
            throw new UnsupportedOperationException("[自测桩] BookDao.update 由 A 实现");
        }

        @Override
        public int updateAvailableCount(int bookId, int delta) {
            // 原子更新 + 防止扣成负数，避免并发超借
            return Jdbc.update("UPDATE book SET available_count = available_count + ? "
                            + "WHERE book_id=? AND available_count + ? >= 0",
                    Integer.valueOf(delta), Integer.valueOf(bookId), Integer.valueOf(delta));
        }

        @Override
        public int updateStatus(int bookId, int status) {
            return Jdbc.update("UPDATE book SET status=? WHERE book_id=?",
                    Integer.valueOf(status), Integer.valueOf(bookId));
        }

        @Override
        public int delete(int bookId) {
            throw new UnsupportedOperationException("[自测桩] BookDao.delete 由 A 实现");
        }

        @Override
        public int restore(int bookId) {
            throw new UnsupportedOperationException("[自测桩] BookDao.restore 由 A 实现");
        }
    }

    // =====================================================================
    // BorrowDao
    // =====================================================================

    public static final class BorrowDaoStub implements BorrowDao {
        @Override
        public Borrow findById(int borrowId) {
            return Jdbc.one(BORROW_SELECT + "WHERE b.borrow_id=?", BORROW_MAP,
                    Integer.valueOf(borrowId));
        }

        @Override
        public List<Borrow> findPage(Integer readerId, Integer status, String keyword,
                                     int pageNo, int pageSize) {
            return Collections.emptyList();   // 后台分页由 A 的实现提供
        }

        @Override
        public int count(Integer readerId, Integer status, String keyword) {
            return 0;
        }

        @Override
        public List<Borrow> findByReaderId(int readerId, Integer status,
                                           int pageNo, int pageSize) {
            StringBuilder sql = new StringBuilder(BORROW_SELECT).append("WHERE b.reader_id=? ");
            List<Object> p = new ArrayList<Object>();
            p.add(Integer.valueOf(readerId));
            if (status != null) {
                sql.append("AND b.status=? ");
                p.add(status);
            }
            sql.append("ORDER BY b.borrow_time DESC LIMIT ?,?");
            p.add(Integer.valueOf((pageNo - 1) * pageSize));
            p.add(Integer.valueOf(pageSize));
            return Jdbc.list(sql.toString(), BORROW_MAP, p.toArray());
        }

        @Override
        public int countByReaderId(int readerId, Integer status) {
            if (status == null) {
                return intOrZero(Jdbc.oneInt(
                        "SELECT COUNT(*) FROM borrow WHERE reader_id=?",
                        Integer.valueOf(readerId)));
            }
            return intOrZero(Jdbc.oneInt(
                    "SELECT COUNT(*) FROM borrow WHERE reader_id=? AND status=?",
                    Integer.valueOf(readerId), status));
        }

        @Override
        public Borrow findUnreturned(int readerId, int bookId) {
            return Jdbc.one(BORROW_SELECT
                            + "WHERE b.reader_id=? AND b.book_id=? AND b.status IN (0,2) "
                            + "ORDER BY b.borrow_id DESC LIMIT 1",
                    BORROW_MAP, Integer.valueOf(readerId), Integer.valueOf(bookId));
        }

        @Override
        public int countBorrowing(int readerId) {
            return intOrZero(Jdbc.oneInt(
                    "SELECT COUNT(*) FROM borrow WHERE reader_id=? AND status IN (0,2)",
                    Integer.valueOf(readerId)));
        }

        @Override
        public List<Borrow> findOverdue(Timestamp now) {
            return Jdbc.list(BORROW_SELECT
                            + "WHERE b.status=0 AND b.due_time < ? ORDER BY b.due_time",
                    BORROW_MAP, now);
        }

        @Override
        public int insert(Borrow borrow) {
            int id = Jdbc.insertGetId(
                    "INSERT INTO borrow(reader_id,book_id,borrow_time,due_time,return_time,"
                            + "renew_count,status,penalty_amount,penalty_paid,operator_id,remark) "
                            + "VALUES(?,?,?,?,?,?,?,?,?,?,?)",
                    Integer.valueOf(borrow.getReaderId()),
                    Integer.valueOf(borrow.getBookId()),
                    borrow.getBorrowTime(), borrow.getDueTime(), borrow.getReturnTime(),
                    Integer.valueOf(borrow.getRenewCount()),
                    Integer.valueOf(borrow.getStatus()),
                    borrow.getPenaltyAmount() == null ? BigDecimal.ZERO : borrow.getPenaltyAmount(),
                    Integer.valueOf(borrow.getPenaltyPaid()),
                    borrow.getOperatorId(), borrow.getRemark());
            if (id > 0) {
                borrow.setBorrowId(id);   // 按接口契约回填自增主键
            }
            return id > 0 ? 1 : 0;
        }

        @Override
        public int updateReturn(int borrowId, Timestamp returnTime, int status,
                                BigDecimal penaltyAmount) {
            return Jdbc.update("UPDATE borrow SET return_time=?, status=?, penalty_amount=? "
                            + "WHERE borrow_id=?",
                    returnTime, Integer.valueOf(status),
                    penaltyAmount == null ? BigDecimal.ZERO : penaltyAmount,
                    Integer.valueOf(borrowId));
        }

        @Override
        public int updateRenew(int borrowId, Timestamp dueTime, int renewCount) {
            return Jdbc.update("UPDATE borrow SET due_time=?, renew_count=? WHERE borrow_id=?",
                    dueTime, Integer.valueOf(renewCount), Integer.valueOf(borrowId));
        }

        @Override
        public int updateStatus(int borrowId, int status) {
            return Jdbc.update("UPDATE borrow SET status=? WHERE borrow_id=?",
                    Integer.valueOf(status), Integer.valueOf(borrowId));
        }

        @Override
        public int updatePenaltyPaid(int borrowId, int penaltyPaid) {
            return Jdbc.update("UPDATE borrow SET penalty_paid=? WHERE borrow_id=?",
                    Integer.valueOf(penaltyPaid), Integer.valueOf(borrowId));
        }

        @Override
        public int delete(int borrowId) {
            throw new UnsupportedOperationException("[自测桩] BorrowDao.delete 由 A 实现");
        }
    }

    // =====================================================================
    // ReservationDao
    // =====================================================================

    public static final class ReservationDaoStub implements ReservationDao {
        @Override
        public Reservation findById(int reserveId) {
            return Jdbc.one(RES_SELECT + "WHERE s.reserve_id=?", RES_MAP,
                    Integer.valueOf(reserveId));
        }

        @Override
        public List<Reservation> findPage(Integer readerId, Integer status,
                                          int pageNo, int pageSize) {
            return Collections.emptyList();
        }

        @Override
        public int count(Integer readerId, Integer status) {
            return 0;
        }

        @Override
        public List<Reservation> findByReaderId(int readerId, Integer status) {
            if (status == null) {
                return Jdbc.list(RES_SELECT
                                + "WHERE s.reader_id=? ORDER BY s.reserve_time DESC",
                        RES_MAP, Integer.valueOf(readerId));
            }
            return Jdbc.list(RES_SELECT
                            + "WHERE s.reader_id=? AND s.status=? ORDER BY s.reserve_time DESC",
                    RES_MAP, Integer.valueOf(readerId), status);
        }

        @Override
        public List<Reservation> findByBookId(int bookId, Integer status) {
            if (status == null) {
                return Jdbc.list(RES_SELECT
                                + "WHERE s.book_id=? ORDER BY s.queue_no, s.reserve_id",
                        RES_MAP, Integer.valueOf(bookId));
            }
            return Jdbc.list(RES_SELECT
                            + "WHERE s.book_id=? AND s.status=? ORDER BY s.queue_no, s.reserve_id",
                    RES_MAP, Integer.valueOf(bookId), status);
        }

        @Override
        public Reservation findActive(int readerId, int bookId) {
            return Jdbc.one(RES_SELECT
                            + "WHERE s.reader_id=? AND s.book_id=? AND s.status IN (0,1) "
                            + "ORDER BY s.reserve_id DESC LIMIT 1",
                    RES_MAP, Integer.valueOf(readerId), Integer.valueOf(bookId));
        }

        @Override
        public int countWaiting(int bookId) {
            return intOrZero(Jdbc.oneInt(
                    "SELECT COUNT(*) FROM reservation WHERE book_id=? AND status=0",
                    Integer.valueOf(bookId)));
        }

        @Override
        public int maxQueueNo(int bookId) {
            return intOrZero(Jdbc.oneInt(
                    "SELECT COALESCE(MAX(queue_no),0) FROM reservation "
                            + "WHERE book_id=? AND status IN (0,1)",
                    Integer.valueOf(bookId)));
        }

        @Override
        public int insert(Reservation reservation) {
            int id = Jdbc.insertGetId(
                    "INSERT INTO reservation(reader_id,book_id,reserve_time,expire_time,"
                            + "queue_no,status,notify_time,cancel_time,remark) "
                            + "VALUES(?,?,?,?,?,?,?,?,?)",
                    Integer.valueOf(reservation.getReaderId()),
                    Integer.valueOf(reservation.getBookId()),
                    reservation.getReserveTime(), reservation.getExpireTime(),
                    Integer.valueOf(reservation.getQueueNo()),
                    Integer.valueOf(reservation.getStatus()),
                    reservation.getNotifyTime(), reservation.getCancelTime(),
                    reservation.getRemark());
            if (id > 0) {
                reservation.setReserveId(id);
            }
            return id > 0 ? 1 : 0;
        }

        @Override
        public int updateStatus(int reserveId, int status, Timestamp cancelTime) {
            return Jdbc.update("UPDATE reservation SET status=?, cancel_time=? "
                            + "WHERE reserve_id=?",
                    Integer.valueOf(status), cancelTime, Integer.valueOf(reserveId));
        }

        @Override
        public int updateNotify(int reserveId, Timestamp notifyTime, Timestamp expireTime) {
            return Jdbc.update("UPDATE reservation SET notify_time=?, expire_time=? "
                            + "WHERE reserve_id=?",
                    notifyTime, expireTime, Integer.valueOf(reserveId));
        }

        @Override
        public int updateQueueNo(int reserveId, int queueNo) {
            return Jdbc.update("UPDATE reservation SET queue_no=? WHERE reserve_id=?",
                    Integer.valueOf(queueNo), Integer.valueOf(reserveId));
        }

        @Override
        public List<Reservation> findExpired(Timestamp now) {
            return Jdbc.list(RES_SELECT
                            + "WHERE s.status=1 AND s.expire_time IS NOT NULL "
                            + "AND s.expire_time < ? ORDER BY s.expire_time",
                    RES_MAP, now);
        }

        @Override
        public int delete(int reserveId) {
            throw new UnsupportedOperationException("[自测桩] ReservationDao.delete 由 A 实现");
        }
    }

    // =====================================================================
    // PenaltyDao（C 只用到 sumUnpaid）
    // =====================================================================

    public static final class PenaltyDaoStub implements PenaltyDao {
        @Override
        public Penalty findById(int penaltyId) {
            return Jdbc.one("SELECT p.*, r.real_name AS reader_name, k.title AS book_title "
                            + "FROM penalty p LEFT JOIN reader r ON p.reader_id=r.reader_id "
                            + "LEFT JOIN borrow b ON p.borrow_id=b.borrow_id "
                            + "LEFT JOIN book k ON b.book_id=k.book_id WHERE p.penalty_id=?",
                    PENALTY_MAP, Integer.valueOf(penaltyId));
        }

        @Override
        public List<Penalty> findByReaderId(int readerId, Integer paidStatus) {
            return Collections.emptyList();
        }

        @Override
        public List<Penalty> findByBorrowId(int borrowId) {
            return Collections.emptyList();
        }

        @Override
        public List<Penalty> findPage(Integer readerId, Integer paidStatus,
                                      int pageNo, int pageSize) {
            return Collections.emptyList();
        }

        @Override
        public int count(Integer readerId, Integer paidStatus) {
            return 0;
        }

        @Override
        public BigDecimal sumUnpaid(int readerId) {
            BigDecimal v = Jdbc.oneDecimal(
                    "SELECT COALESCE(SUM(amount),0) FROM penalty "
                            + "WHERE reader_id=? AND paid_status=0",
                    Integer.valueOf(readerId));
            return v == null ? BigDecimal.ZERO : v;
        }

        @Override
        public BigDecimal sumPaid(int readerId) {
            BigDecimal v = Jdbc.oneDecimal(
                    "SELECT COALESCE(SUM(amount),0) FROM penalty "
                            + "WHERE reader_id=? AND paid_status=1",
                    Integer.valueOf(readerId));
            return v == null ? BigDecimal.ZERO : v;
        }

        @Override
        public int insert(Penalty penalty) {
            // 罚金明细归 D；桩只保证不阻断 C 的流程
            throw new UnsupportedOperationException("[自测桩] PenaltyDao.insert 由 D 实现");
        }

        @Override
        public int updatePaid(int penaltyId, Timestamp paidTime) {
            throw new UnsupportedOperationException("[自测桩] PenaltyDao.updatePaid 由 D 实现");
        }

        @Override
        public int updatePaidByBorrowId(int borrowId, Timestamp paidTime) {
            throw new UnsupportedOperationException("[自测桩] PenaltyDao.updatePaidByBorrowId 由 D 实现");
        }

        @Override
        public int delete(int penaltyId) {
            throw new UnsupportedOperationException("[自测桩] PenaltyDao.delete 由 D 实现");
        }
    }
}
