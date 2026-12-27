package com.library.service;

import java.math.BigDecimal;

/**
 * 罚金 / 信用分网关 —— <b>成员 D（徐翊晋：信用与罚金）负责实现</b>。
 *
 * <p>成员 C（借阅核心业务）只调用本接口，不直接写 penalty / credit_log 表，
 * 也不直接修改 reader.credit_score，避免与 D 的模块重复实现。</p>
 *
 * <p>还书时 C 需要把罚金金额写回 borrow.penalty_amount，
 * 因此本接口必须同步返回结算金额；罚金明细、信用分流水由 D 在实现类内部落库。</p>
 */
public interface PenaltyGateway {

    /**
     * 还书结算：按逾期天数计算本条借阅应记的罚金金额。
     *
     * @param borrowId    借阅记录主键
     * @param readerId    读者主键
     * @param overdueDays 逾期天数，0 表示按时归还
     * @return 罚金金额（写回 borrow.penalty_amount），未逾期返回 BigDecimal.ZERO
     */
    BigDecimal settleOverdue(int borrowId, int readerId, int overdueDays);

    /** 按时归还：信用分 +2（由 D 写 credit_log 并更新 reader.credit_score）。 */
    void onReturnOnTime(int readerId, int borrowId);

    /** 预约到书逾期未取：信用分 -5（由 D 处理）。 */
    void onReservationExpired(int readerId, int reserveId);
}
