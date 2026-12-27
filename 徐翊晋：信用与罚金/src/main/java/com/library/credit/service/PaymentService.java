package com.library.credit.service;

import com.library.credit.bean.PaymentResult;
import com.library.credit.bean.PenaltyView;
import com.library.util.DBUtil;
import com.library.credit.persistence.PenaltyRepository;

import java.security.SecureRandom;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

public class PaymentService {
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final DateTimeFormatter TRANSACTION_TIME =
            DateTimeFormatter.ofPattern("yyyyMMddHHmmssSSS");

    private final PenaltyRepository penaltyRepository = new PenaltyRepository();

    public PaymentResult pay(int readerId, int penaltyId, String paymentMethod)
            throws SQLException, BusinessException {
        String method = normalizeMethod(paymentMethod);
        LocalDateTime paidTime = LocalDateTime.now();

        boolean ownTransaction = false;
        try {
            ownTransaction = !DBUtil.isTransactionActive();
            if (ownTransaction) {
                DBUtil.beginTransaction();
            }
            Connection connection = DBUtil.getConnection();

            PenaltyView candidate = penaltyRepository.findPaymentCandidate(
                    connection, penaltyId, readerId);
            if (candidate == null) {
                throw new BusinessException("罚单不存在，或不属于当前读者。");
            }
            if (candidate.getPaidStatus() != 0) {
                throw new BusinessException("该罚单已支付，请勿重复提交。");
            }

            Integer candidateBorrowId = candidate.getBorrowId();
            if (candidateBorrowId != null
                    && !penaltyRepository.lockBorrowForPenaltyUpdate(
                            connection, candidateBorrowId, readerId)) {
                throw new BusinessException("罚单关联的借阅记录不存在或不属于当前读者。");
            }

            PenaltyView penalty = penaltyRepository.findForPaymentForUpdate(
                    connection, penaltyId, readerId);
            if (penalty == null) {
                throw new BusinessException("罚单不存在，或已不属于当前读者。");
            }
            if (penalty.getPaidStatus() != 0) {
                throw new BusinessException("该罚单已支付，请勿重复提交。");
            }
            if (!sameBorrowId(candidateBorrowId, penalty.getBorrowId())) {
                throw new BusinessException("罚单关联借阅已变化，请刷新页面后重试。");
            }

            int affected = penaltyRepository.markPenaltyPaid(connection, penaltyId, readerId, paidTime);
            if (affected != 1) {
                throw new BusinessException("支付状态已变化，请刷新页面后重试。");
            }
            if (penalty.getBorrowId() != null) {
                int synced = penaltyRepository.syncBorrowPenaltyStatus(
                        connection, penalty.getBorrowId(), readerId);
                if (synced != 1) {
                    throw new SQLException("借阅罚金汇总同步失败，borrowId=" + penalty.getBorrowId());
                }
            }

            PaymentResult result = new PaymentResult();
            result.setPenaltyId(penaltyId);
            result.setAmount(penalty.getAmount());
            result.setPaymentMethod(method);
            result.setPaymentMethodLabel(paymentMethodLabel(method));
            result.setTransactionNo(generateTransactionNo(paidTime));
            result.setPaidTime(paidTime);
            result.setBookTitle(candidate.getBookTitle());

            if (ownTransaction) {
                DBUtil.commit();
            }
            return result;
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

    private boolean sameBorrowId(Integer first, Integer second) {
        return first == null ? second == null : first.equals(second);
    }

    private String normalizeMethod(String paymentMethod) throws BusinessException {
        if (paymentMethod == null) {
            throw new BusinessException("请选择支付方式。");
        }
        String method = paymentMethod.trim().toUpperCase(Locale.ROOT);
        if (!"ALIPAY".equals(method) && !"WECHAT".equals(method)) {
            throw new BusinessException("不支持的支付方式。");
        }
        return method;
    }

    private String paymentMethodLabel(String method) {
        return "ALIPAY".equals(method) ? "支付宝（模拟）" : "微信支付（模拟）";
    }

    private String generateTransactionNo(LocalDateTime paidTime) {
        StringBuilder suffix = new StringBuilder(8);
        for (int i = 0; i < 8; i++) {
            suffix.append(ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length())));
        }
        return "MOCK-" + TRANSACTION_TIME.format(paidTime) + "-" + suffix;
    }
}
