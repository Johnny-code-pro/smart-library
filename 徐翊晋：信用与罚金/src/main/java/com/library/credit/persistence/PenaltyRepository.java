package com.library.credit.persistence;

import com.library.credit.bean.BorrowRecord;
import com.library.credit.bean.PenaltyView;
import com.library.util.DBUtil;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class PenaltyRepository {
    private static final String PENALTY_ONLY_SELECT =
            "SELECT penalty_id, reader_id, borrow_id, penalty_type, overdue_days, daily_rate, amount, "
                    + "paid_status, paid_time, remark, create_time FROM penalty ";
    private static final String PENALTY_VIEW_SELECT =
            "SELECT p.penalty_id, p.reader_id, p.borrow_id, p.penalty_type, p.overdue_days, "
                    + "p.daily_rate, p.amount, p.paid_status, p.paid_time, p.remark, p.create_time, "
                    + "b.due_time, b.return_time, bk.title AS book_title, bk.author AS book_author "
                    + "FROM penalty p "
                    + "LEFT JOIN borrow b ON b.borrow_id = p.borrow_id "
                    + "LEFT JOIN book bk ON bk.book_id = b.book_id ";

    public List<PenaltyView> listByReader(int readerId, int paidStatus) throws SQLException {
        String sql = PENALTY_VIEW_SELECT
                + "WHERE p.reader_id = ? AND p.paid_status = ? "
                + "ORDER BY p.create_time DESC, p.penalty_id DESC";
        List<PenaltyView> fines = new ArrayList<PenaltyView>();
        try (Connection connection = DBUtil.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, readerId);
            statement.setInt(2, paidStatus);
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    fines.add(mapPenalty(resultSet));
                }
            }
        }
        return fines;
    }

    /**
     * 支付前的无锁快照，只用于确定后续统一加锁顺序中的 borrow_id。
     */
    public PenaltyView findPaymentCandidate(Connection connection, int penaltyId, int readerId)
            throws SQLException {
        String sql = PENALTY_VIEW_SELECT
                + "WHERE p.penalty_id = ? AND p.reader_id = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, penaltyId);
            statement.setInt(2, readerId);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? mapPenalty(resultSet) : null;
            }
        }
    }

    /**
     * 支付与还书统一先锁借阅行，再锁罚单行，避免相反锁顺序造成死锁。
     */
    public boolean lockBorrowForPenaltyUpdate(Connection connection, int borrowId, int readerId)
            throws SQLException {
        String sql = "SELECT borrow_id FROM borrow "
                + "WHERE borrow_id = ? AND reader_id = ? FOR UPDATE";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, borrowId);
            statement.setInt(2, readerId);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next();
            }
        }
    }

    public PenaltyView findForPaymentForUpdate(Connection connection, int penaltyId, int readerId)
            throws SQLException {
        String sql = PENALTY_ONLY_SELECT + "WHERE penalty_id = ? AND reader_id = ? FOR UPDATE";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, penaltyId);
            statement.setInt(2, readerId);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? mapPenaltyCore(resultSet) : null;
            }
        }
    }

    public PenaltyView findByBorrowAndTypeForUpdate(Connection connection, int readerId,
                                                    int borrowId, int penaltyType)
            throws SQLException {
        String sql = PENALTY_ONLY_SELECT
                + "WHERE reader_id = ? AND borrow_id = ? AND penalty_type = ? LIMIT 1 FOR UPDATE";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, readerId);
            statement.setInt(2, borrowId);
            statement.setInt(3, penaltyType);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? mapPenaltyCore(resultSet) : null;
            }
        }
    }

    /**
     * 扫描阶段生成的未缴逾期罚单，在最终还书时按实际逾期天数刷新。
     * 已缴罚单保存支付时快照，不允许再改金额。
     *
     * @return 匹配的未缴罚单行数
     */
    public int updateUnpaidOverduePenalty(Connection connection, int readerId, int borrowId,
                                          int overdueDays, BigDecimal dailyRate, BigDecimal amount,
                                          String remark) throws SQLException {
        String sql = "UPDATE penalty SET overdue_days = ?, daily_rate = ?, amount = ?, remark = ? "
                + "WHERE reader_id = ? AND borrow_id = ? AND penalty_type = 1 AND paid_status = 0";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, overdueDays);
            statement.setBigDecimal(2, dailyRate);
            statement.setBigDecimal(3, amount);
            statement.setString(4, remark);
            statement.setInt(5, readerId);
            statement.setInt(6, borrowId);
            return statement.executeUpdate();
        }
    }

    public int insertOverduePenalty(Connection connection, int readerId, int borrowId,
                                    int overdueDays, BigDecimal dailyRate, BigDecimal amount,
                                    String remark, LocalDateTime createTime) throws SQLException {
        String sql = "INSERT INTO penalty "
                + "(reader_id, borrow_id, penalty_type, overdue_days, daily_rate, amount, "
                + "paid_status, paid_time, remark, create_time) "
                + "VALUES (?, ?, 1, ?, ?, ?, 0, NULL, ?, ?)";
        try (PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setInt(1, readerId);
            statement.setInt(2, borrowId);
            statement.setInt(3, overdueDays);
            statement.setBigDecimal(4, dailyRate);
            statement.setBigDecimal(5, amount);
            statement.setString(6, remark);
            statement.setTimestamp(7, Timestamp.valueOf(createTime));
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new SQLException("罚单插入后未返回主键");
                }
                return keys.getInt(1);
            }
        }
    }

    public int markPenaltyPaid(Connection connection, int penaltyId, int readerId, LocalDateTime paidTime)
            throws SQLException {
        String sql = "UPDATE penalty SET paid_status = 1, paid_time = ? "
                + "WHERE penalty_id = ? AND reader_id = ? AND paid_status = 0";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setTimestamp(1, Timestamp.valueOf(paidTime));
            statement.setInt(2, penaltyId);
            statement.setInt(3, readerId);
            return statement.executeUpdate();
        }
    }

    /**
     * 按该借阅名下全部罚单重新汇总金额和缴纳状态。
     * 只要还有任意一笔未缴罚单，borrow.penalty_paid 就保持未缴。
     *
     * @return 借阅行影响数；借阅不存在或不属于该读者时返回 0
     */
    public int syncBorrowPenaltyStatus(Connection connection, int borrowId, int readerId)
            throws SQLException {
        String summarySql = "SELECT COUNT(*) AS penalty_count, "
                + "COALESCE(SUM(amount), 0.00) AS total_amount, "
                + "COALESCE(SUM(CASE WHEN paid_status = 0 THEN 1 ELSE 0 END), 0) AS unpaid_count "
                + "FROM penalty WHERE borrow_id = ? AND reader_id = ?";
        int penaltyCount;
        BigDecimal totalAmount;
        int unpaidCount;
        try (PreparedStatement statement = connection.prepareStatement(summarySql)) {
            statement.setInt(1, borrowId);
            statement.setInt(2, readerId);
            try (ResultSet resultSet = statement.executeQuery()) {
                resultSet.next();
                penaltyCount = resultSet.getInt("penalty_count");
                totalAmount = resultSet.getBigDecimal("total_amount");
                unpaidCount = resultSet.getInt("unpaid_count");
            }
        }

        String updateSql = penaltyCount > 0
                ? "UPDATE borrow SET penalty_amount = ?, penalty_paid = ? WHERE borrow_id = ? AND reader_id = ?"
                : "UPDATE borrow SET penalty_amount = 0.00, penalty_paid = 0 "
                        + "WHERE borrow_id = ? AND reader_id = ?";
        try (PreparedStatement statement = connection.prepareStatement(updateSql)) {
            if (penaltyCount > 0) {
                statement.setBigDecimal(1, totalAmount);
                statement.setInt(2, unpaidCount > 0 ? 0 : 1);
                statement.setInt(3, borrowId);
                statement.setInt(4, readerId);
            } else {
                statement.setInt(1, borrowId);
                statement.setInt(2, readerId);
            }
            return statement.executeUpdate();
        }
    }

    public BorrowRecord findBorrowForReturnForUpdate(Connection connection, int borrowId, int readerId)
            throws SQLException {
        String sql = "SELECT borrow_id, reader_id, book_id, due_time, return_time, status, "
                + "penalty_amount, penalty_paid FROM borrow "
                + "WHERE borrow_id = ? AND reader_id = ? FOR UPDATE";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, borrowId);
            statement.setInt(2, readerId);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) {
                    return null;
                }
                BorrowRecord record = new BorrowRecord();
                record.setBorrowId(resultSet.getInt("borrow_id"));
                record.setReaderId(resultSet.getInt("reader_id"));
                record.setBookId(resultSet.getInt("book_id"));
                record.setDueTime(resultSet.getTimestamp("due_time").toLocalDateTime());
                Timestamp returnTimestamp = resultSet.getTimestamp("return_time");
                record.setReturnTime(returnTimestamp == null ? null : returnTimestamp.toLocalDateTime());
                record.setStatus(resultSet.getInt("status"));
                record.setPenaltyAmount(resultSet.getBigDecimal("penalty_amount"));
                record.setPenaltyPaid(resultSet.getInt("penalty_paid"));
                return record;
            }
        }
    }

    public int markBorrowReturned(Connection connection, int borrowId, int readerId,
                                   LocalDateTime returnTime) throws SQLException {
        String sql = "UPDATE borrow SET return_time = ?, status = 1 "
                + "WHERE borrow_id = ? AND reader_id = ? AND return_time IS NULL";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setTimestamp(1, Timestamp.valueOf(returnTime));
            statement.setInt(2, borrowId);
            statement.setInt(3, readerId);
            return statement.executeUpdate();
        }
    }

    private PenaltyView mapPenalty(ResultSet resultSet) throws SQLException {
        PenaltyView view = mapPenaltyCore(resultSet);
        Timestamp dueTimestamp = resultSet.getTimestamp("due_time");
        view.setDueTime(dueTimestamp == null ? null : dueTimestamp.toLocalDateTime());
        Timestamp returnTimestamp = resultSet.getTimestamp("return_time");
        view.setReturnTime(returnTimestamp == null ? null : returnTimestamp.toLocalDateTime());
        view.setBookTitle(resultSet.getString("book_title"));
        view.setBookAuthor(resultSet.getString("book_author"));
        return view;
    }

    private PenaltyView mapPenaltyCore(ResultSet resultSet) throws SQLException {
        PenaltyView view = new PenaltyView();
        view.setPenaltyId(resultSet.getInt("penalty_id"));
        view.setReaderId(resultSet.getInt("reader_id"));
        Integer borrowId = getNullableInt(resultSet, "borrow_id");
        view.setBorrowId(borrowId);
        view.setPenaltyType(resultSet.getInt("penalty_type"));
        view.setPenaltyTypeLabel(penaltyTypeLabel(view.getPenaltyType()));
        view.setOverdueDays(resultSet.getInt("overdue_days"));
        view.setDailyRate(resultSet.getBigDecimal("daily_rate"));
        view.setAmount(resultSet.getBigDecimal("amount"));
        view.setPaidStatus(resultSet.getInt("paid_status"));
        Timestamp paidTimestamp = resultSet.getTimestamp("paid_time");
        view.setPaidTime(paidTimestamp == null ? null : paidTimestamp.toLocalDateTime());
        view.setRemark(resultSet.getString("remark"));
        Timestamp createdTimestamp = resultSet.getTimestamp("create_time");
        view.setCreateTime(createdTimestamp == null ? null : createdTimestamp.toLocalDateTime());
        return view;
    }

    private Integer getNullableInt(ResultSet resultSet, String column) throws SQLException {
        int value = resultSet.getInt(column);
        return resultSet.wasNull() ? null : value;
    }

    private String penaltyTypeLabel(int penaltyType) {
        switch (penaltyType) {
            case 1:
                return "逾期";
            case 2:
                return "污损";
            case 3:
                return "丢失";
            default:
                return "其他";
        }
    }
}
