package com.library.service;

import java.math.BigDecimal;

/**
 * 罚金网关的<b>联调桩</b>：只按 ER.md 阶梯计算金额，不写 penalty / credit_log 表。
 *
 * <p>用途：D 的实现尚未交付时，C 的借书/还书/逾期扫描流程仍可独立跑通，
 * 且 borrow.penalty_amount 金额正确。D 交付后只需调用一次
 * {@code AppContext.setPenaltyGateway(new XxxPenaltyGateway())}，C 的代码一行都不用改。</p>
 */
public class StubPenaltyGateway implements PenaltyGateway {

    @Override
    public BigDecimal settleOverdue(int borrowId, int readerId, int overdueDays) {
        return BorrowRules.calcFine(overdueDays);
    }

    @Override
    public void onReturnOnTime(int readerId, int borrowId) {
        // D 实现：按时归还 +2，写 credit_log
    }

    @Override
    public void onReservationExpired(int readerId, int reserveId) {
        // D 实现：预约违约 -5，写 credit_log
    }
}
