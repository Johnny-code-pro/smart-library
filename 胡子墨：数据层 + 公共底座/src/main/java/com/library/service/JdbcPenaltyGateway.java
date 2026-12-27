package com.library.service;

import com.library.credit.bean.PenaltyCalculation;
import com.library.credit.rule.CreditRule;
import com.library.credit.rule.PenaltyUtil;
import com.library.util.DBUtil;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 借阅模块使用的真实罚金网关。
 *
 * <p>所有罚金和信用变动都在调用方事务内完成。借阅核心业务已经开启事务时，
 * 本类复用同一连接，不提交、不回滚也不关闭连接；独立调用时由本类自行管理事务。</p>
 */
public class JdbcPenaltyGateway implements PenaltyGateway {

    private static final int TYPE_OVERDUE = 1;
    private static final int CHANGE_OVERDUE = 1;
    private static final int CHANGE_ON_TIME = 2;
    private static final int CHANGE_RESERVATION = 4;
    @Override
    public BigDecimal settleOverdue(int borrowId, int readerId, int overdueDays) {
        boolean ownTransaction = false;
        try {
            ownTransaction = beginTransactionIfNeeded();
            Connection connection = DBUtil.getConnection();

            LocalDateTime dueTime = lockBorrow(connection, borrowId, readerId);
            lockReader(connection, readerId);

            // 借阅模块按 24 小时向上取整，D 模块按自然日计算，这里以应还日期统一口径。
            int naturalOverdueDays = PenaltyUtil.calculateOverdueDays(
                    dueTime.toLocalDate(), LocalDate.now());
            if (naturalOverdueDays > 0) {
                PenaltyCalculation calculation = PenaltyUtil.calculatePenalty(naturalOverdueDays);
                upsertOverduePenalty(connection, borrowId, readerId, calculation);
                applyCreditOnce(connection, readerId, borrowId, CHANGE_OVERDUE,
                        CreditRule.LATE_CHANGE, "逾期 " + naturalOverdueDays + " 天，信用分 -5");
            }

            BigDecimal totalAmount = syncBorrowPenaltySummary(connection, borrowId, readerId);
            if (ownTransaction) {
                DBUtil.commit();
            }
            return totalAmount;
        } catch (SQLException e) {
            if (ownTransaction) {
                DBUtil.rollback();
            }
            throw new IllegalStateException("逾期罚金结算失败，borrowId=" + borrowId, e);
        } catch (RuntimeException e) {
            if (ownTransaction) {
                DBUtil.rollback();
            }
            throw e;
        } finally {
            if (ownTransaction) {
                DBUtil.close();
            }
        }
    }

    @Override
    public void onReturnOnTime(int readerId, int borrowId) {
        boolean ownTransaction = false;
        try {
            ownTransaction = beginTransactionIfNeeded();
            Connection connection = DBUtil.getConnection();

            lockBorrow(connection, borrowId, readerId);
            lockReader(connection, readerId);
            applyCreditOnce(connection, readerId, borrowId, CHANGE_ON_TIME,
                    CreditRule.ON_TIME_CHANGE, "按时或提前归还，信用分 +2");

            if (ownTransaction) {
                DBUtil.commit();
            }
        } catch (SQLException e) {
            if (ownTransaction) {
                DBUtil.rollback();
            }
            throw new IllegalStateException("按时归还信用加分失败，borrowId=" + borrowId, e);
        } catch (RuntimeException e) {
            if (ownTransaction) {
                DBUtil.rollback();
            }
            throw e;
        } finally {
            if (ownTransaction) {
                DBUtil.close();
            }
        }
    }

    @Override
    public void onReservationExpired(int readerId, int reserveId) {
        boolean ownTransaction = false;
        try {
            ownTransaction = beginTransactionIfNeeded();
            Connection connection = DBUtil.getConnection();

            lockReader(connection, readerId);
            if (!hasCreditChange(connection, readerId, reserveId, CHANGE_RESERVATION)) {
                applyCredit(connection, readerId, CreditRule.LATE_CHANGE,
                        "预约到书未取，信用分 -5", CHANGE_RESERVATION, Integer.valueOf(reserveId));
            }

            if (ownTransaction) {
                DBUtil.commit();
            }
        } catch (SQLException e) {
            if (ownTransaction) {
                DBUtil.rollback();
            }
            throw new IllegalStateException("预约违约信用扣分失败，reserveId=" + reserveId, e);
        } catch (RuntimeException e) {
            if (ownTransaction) {
                DBUtil.rollback();
            }
            throw e;
        } finally {
            if (ownTransaction) {
                DBUtil.close();
            }
        }
    }

    private boolean beginTransactionIfNeeded() throws SQLException {
        if (DBUtil.isTransactionActive()) {
            return false;
        }
        DBUtil.beginTransaction();
        return true;
    }

    private LocalDateTime lockBorrow(Connection connection, int borrowId, int readerId)
            throws SQLException {
        String sql = "SELECT due_time FROM borrow "
                + "WHERE borrow_id = ? AND reader_id = ? FOR UPDATE";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, borrowId);
            statement.setInt(2, readerId);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) {
                    throw new SQLException("借阅记录不存在或不属于该读者，borrowId=" + borrowId);
                }
                return resultSet.getTimestamp("due_time").toLocalDateTime();
            }
        }
    }

    private void lockReader(Connection connection, int readerId) throws SQLException {
        String sql = "SELECT reader_id FROM reader WHERE reader_id = ? FOR UPDATE";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, readerId);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) {
                    throw new SQLException("读者不存在，readerId=" + readerId);
                }
            }
        }
    }

    private void upsertOverduePenalty(Connection connection, int borrowId, int readerId,
                                      PenaltyCalculation calculation) throws SQLException {
        String selectSql = "SELECT penalty_id, reader_id, paid_status FROM penalty "
                + "WHERE borrow_id = ? AND penalty_type = ? FOR UPDATE";
        Integer penaltyId = null;
        boolean paid = false;
        try (PreparedStatement statement = connection.prepareStatement(selectSql)) {
            statement.setInt(1, borrowId);
            statement.setInt(2, TYPE_OVERDUE);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    int storedReaderId = resultSet.getInt("reader_id");
                    if (storedReaderId != readerId) {
                        throw new SQLException("逾期罚单归属读者不一致，borrowId=" + borrowId);
                    }
                    penaltyId = Integer.valueOf(resultSet.getInt("penalty_id"));
                    paid = resultSet.getInt("paid_status") == 1;
                }
            }
        }

        if (penaltyId == null) {
            insertOverduePenalty(connection, borrowId, readerId, calculation);
            return;
        }
        if (!paid) {
            updateUnpaidOverduePenalty(connection, penaltyId, readerId, calculation);
        }
    }

    private void insertOverduePenalty(Connection connection, int borrowId, int readerId,
                                      PenaltyCalculation calculation) throws SQLException {
        String sql = "INSERT INTO penalty "
                + "(reader_id, borrow_id, penalty_type, overdue_days, daily_rate, amount, "
                + "paid_status, paid_time, remark, create_time) "
                + "VALUES (?, ?, ?, ?, ?, ?, 0, NULL, ?, NOW())";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, readerId);
            statement.setInt(2, borrowId);
            statement.setInt(3, TYPE_OVERDUE);
            statement.setInt(4, calculation.getOverdueDays());
            statement.setBigDecimal(5, calculation.getAverageDailyRate());
            statement.setBigDecimal(6, calculation.getAmount());
            statement.setString(7, "阶梯罚金：" + calculation.getRuleRemark());
            if (statement.executeUpdate() != 1) {
                throw new SQLException("逾期罚单写入失败，borrowId=" + borrowId);
            }
        }
    }

    private void updateUnpaidOverduePenalty(Connection connection, int penaltyId, int readerId,
                                            PenaltyCalculation calculation) throws SQLException {
        String sql = "UPDATE penalty SET overdue_days = ?, daily_rate = ?, amount = ?, remark = ? "
                + "WHERE penalty_id = ? AND reader_id = ? AND penalty_type = ? AND paid_status = 0";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, calculation.getOverdueDays());
            statement.setBigDecimal(2, calculation.getAverageDailyRate());
            statement.setBigDecimal(3, calculation.getAmount());
            statement.setString(4, "阶梯罚金：" + calculation.getRuleRemark());
            statement.setInt(5, penaltyId);
            statement.setInt(6, readerId);
            statement.setInt(7, TYPE_OVERDUE);
            statement.executeUpdate();
        }
    }

    private BigDecimal syncBorrowPenaltySummary(Connection connection, int borrowId, int readerId)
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

        String updateSql = "UPDATE borrow SET penalty_amount = ?, penalty_paid = ? "
                + "WHERE borrow_id = ? AND reader_id = ?";
        try (PreparedStatement statement = connection.prepareStatement(updateSql)) {
            statement.setBigDecimal(1, totalAmount);
            statement.setInt(2, penaltyCount > 0 && unpaidCount == 0 ? 1 : 0);
            statement.setInt(3, borrowId);
            statement.setInt(4, readerId);
            if (statement.executeUpdate() != 1) {
                throw new SQLException("借阅罚金汇总更新失败，borrowId=" + borrowId);
            }
        }
        return totalAmount;
    }

    private void applyCreditOnce(Connection connection, int readerId, int borrowId,
                                 int changeType, int delta, String reason) throws SQLException {
        if (hasReturnCreditChange(connection, readerId, borrowId)) {
            return;
        }
        applyCredit(connection, readerId, delta, reason, changeType, Integer.valueOf(borrowId));
    }

    private boolean hasReturnCreditChange(Connection connection, int readerId, int borrowId)
            throws SQLException {
        String sql = "SELECT 1 FROM credit_log "
                + "WHERE reader_id = ? AND ref_id = ? AND change_type IN (1, 2) LIMIT 1";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, readerId);
            statement.setInt(2, borrowId);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next();
            }
        }
    }

    private boolean hasCreditChange(Connection connection, int readerId,
                                    int refId, int changeType) throws SQLException {
        String sql = "SELECT 1 FROM credit_log "
                + "WHERE reader_id = ? AND ref_id = ? AND change_type = ? LIMIT 1";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, readerId);
            statement.setInt(2, refId);
            statement.setInt(3, changeType);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next();
            }
        }
    }

    private void applyCredit(Connection connection, int readerId, int delta, String reason,
                             int changeType, Integer refId) throws SQLException {
        int beforeScore;
        String selectSql = "SELECT credit_score FROM reader WHERE reader_id = ? FOR UPDATE";
        try (PreparedStatement statement = connection.prepareStatement(selectSql)) {
            statement.setInt(1, readerId);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) {
                    throw new SQLException("读者不存在，readerId=" + readerId);
                }
                beforeScore = resultSet.getInt("credit_score");
            }
        }

        int afterScore = CreditRule.applyChange(beforeScore, delta);
        int actualChange = afterScore - beforeScore;
        if (actualChange != 0) {
            String updateSql = "UPDATE reader SET credit_score = ? WHERE reader_id = ?";
            try (PreparedStatement statement = connection.prepareStatement(updateSql)) {
                statement.setInt(1, afterScore);
                statement.setInt(2, readerId);
                if (statement.executeUpdate() != 1) {
                    throw new SQLException("信用分更新失败，readerId=" + readerId);
                }
            }
        }

        // 分值为 0 的流水也保留，作为该业务动作已处理过的幂等标记。
        String logSql = "INSERT INTO credit_log "
                + "(reader_id, change_score, before_score, after_score, change_type, "
                + "reason, ref_id, operator_id, create_time) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, NULL, NOW())";
        try (PreparedStatement statement = connection.prepareStatement(logSql)) {
            statement.setInt(1, readerId);
            statement.setInt(2, actualChange);
            statement.setInt(3, beforeScore);
            statement.setInt(4, afterScore);
            statement.setInt(5, changeType);
            statement.setString(6, reason);
            statement.setInt(7, refId.intValue());
            if (statement.executeUpdate() != 1) {
                throw new SQLException("信用流水写入失败，readerId=" + readerId);
            }
        }
    }
}
