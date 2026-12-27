package com.library.credit.service;

import com.library.credit.bean.BorrowRecord;
import com.library.credit.bean.PenaltyCalculation;
import com.library.credit.bean.PenaltyView;
import com.library.credit.bean.ReaderCreditAccount;
import com.library.credit.bean.ReturnOutcome;
import com.library.util.DBUtil;
import com.library.credit.persistence.PenaltyRepository;
import com.library.credit.persistence.ReaderRepository;
import com.library.credit.rule.CreditRule;
import com.library.credit.rule.PenaltyUtil;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDateTime;

public class ReturnPenaltyService {
    private static final int OVERDUE_PENALTY_TYPE = 1;
    private static final int LATE_CREDIT_TYPE = 1;
    private static final int ON_TIME_CREDIT_TYPE = 2;

    private final ReaderRepository readerRepository = new ReaderRepository();
    private final PenaltyRepository penaltyRepository = new PenaltyRepository();

    /**
     * D 模块提供给还书流程的内部服务。借阅行被加锁，且通过唯一罚单和信用流水检查保证重试幂等。
     */
    public ReturnOutcome returnBook(int readerId, int borrowId, LocalDateTime returnedAt)
            throws SQLException, BusinessException {
        LocalDateTime requestedReturnTime = returnedAt == null ? LocalDateTime.now() : returnedAt;
        boolean ownTransaction = false;
        try {
            ownTransaction = !DBUtil.isTransactionActive();
            if (ownTransaction) {
                DBUtil.beginTransaction();
            }
            Connection connection = DBUtil.getConnection();

            BorrowRecord borrow = penaltyRepository.findBorrowForReturnForUpdate(connection, borrowId, readerId);
            if (borrow == null) {
                throw new BusinessException("借阅记录不存在，或不属于当前读者。");
            }
            ReaderCreditAccount reader = readerRepository.findById(connection, readerId, true);
            if (reader == null) {
                throw new BusinessException("未找到当前读者。");
            }

            LocalDateTime actualReturnTime = borrow.getReturnTime() == null
                    ? requestedReturnTime : borrow.getReturnTime();
            int overdueDays = PenaltyUtil.calculateOverdueDays(
                    borrow.getDueTime().toLocalDate(), actualReturnTime.toLocalDate());
            PenaltyCalculation calculation = PenaltyUtil.calculatePenalty(overdueDays);

            if (borrow.getReturnTime() == null) {
                int marked = penaltyRepository.markBorrowReturned(
                        connection, borrowId, readerId, actualReturnTime);
                if (marked != 1) {
                    throw new SQLException("借阅记录归还状态更新失败，borrowId=" + borrowId);
                }
            }

            ReturnOutcome outcome = new ReturnOutcome();
            outcome.setBorrowId(borrowId);
            outcome.setOverdueDays(overdueDays);
            outcome.setPenaltyAmount(calculation.getAmount());

            boolean penaltyCreated = false;
            Integer penaltyId = null;
            if (overdueDays > 0) {
                PenaltyView existing = penaltyRepository.findByBorrowAndTypeForUpdate(
                        connection, readerId, borrowId, OVERDUE_PENALTY_TYPE);
                if (existing == null) {
                    String remark = "阶梯罚金：" + calculation.getRuleRemark();
                    penaltyId = penaltyRepository.insertOverduePenalty(
                            connection, readerId, borrowId, overdueDays,
                            calculation.getAverageDailyRate(), calculation.getAmount(),
                            remark, LocalDateTime.now());
                    penaltyCreated = true;
                } else {
                    penaltyId = existing.getPenaltyId();
                    if (existing.getPaidStatus() == 0) {
                        int refreshed = penaltyRepository.updateUnpaidOverduePenalty(
                                connection, readerId, borrowId, overdueDays,
                                calculation.getAverageDailyRate(), calculation.getAmount(),
                                "阶梯罚金：" + calculation.getRuleRemark());
                        if (refreshed > 1) {
                            throw new SQLException("未缴逾期罚单更新异常，borrowId=" + borrowId);
                        }
                    } else {
                        outcome.setPenaltyAmount(existing.getAmount());
                    }
                }
            }
            outcome.setPenaltyCreated(penaltyCreated);
            outcome.setPenaltyId(penaltyId);

            int synced = penaltyRepository.syncBorrowPenaltyStatus(connection, borrowId, readerId);
            if (synced != 1) {
                throw new SQLException("借阅罚金汇总同步失败，borrowId=" + borrowId);
            }

            if (!readerRepository.hasReturnCreditChange(connection, readerId, borrowId)) {
                int beforeScore = reader.getCreditScore();
                int change = CreditRule.changeForReturn(overdueDays);
                int afterScore = CreditRule.applyChange(beforeScore, change);
                int actualChange = afterScore - beforeScore;
                if (actualChange != 0) {
                    int updated = readerRepository.updateCreditScore(connection, readerId, afterScore);
                    if (updated != 1) {
                        throw new SQLException("信用分更新失败，readerId=" + readerId);
                    }
                }
                int changeType = overdueDays > 0 ? LATE_CREDIT_TYPE : ON_TIME_CREDIT_TYPE;
                String reason = overdueDays > 0
                        ? "逾期归还，逾期 " + overdueDays + " 天"
                        : "按时或提前归还";
                int logged = readerRepository.insertCreditLog(
                        connection, readerId, actualChange,
                        beforeScore, afterScore, changeType, reason, borrowId);
                if (logged != 1) {
                    throw new SQLException("信用流水写入失败，borrowId=" + borrowId);
                }
                outcome.setCreditChanged(actualChange != 0);
                outcome.setBeforeScore(beforeScore);
                outcome.setAfterScore(afterScore);
                outcome.setCreditChange(actualChange);
            } else {
                outcome.setBeforeScore(reader.getCreditScore());
                outcome.setAfterScore(reader.getCreditScore());
                outcome.setCreditChange(0);
            }

            if (ownTransaction) {
                DBUtil.commit();
            }
            return outcome;
        } catch (BusinessException e) {
            if (ownTransaction) {
                DBUtil.rollback();
            }
            throw e;
        } catch (SQLException e) {
            if (ownTransaction) {
                DBUtil.rollback();
            }
            throw e;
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
}
