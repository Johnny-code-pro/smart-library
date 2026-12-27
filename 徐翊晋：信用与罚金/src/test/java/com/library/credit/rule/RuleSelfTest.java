package com.library.credit.rule;

import com.library.credit.bean.PenaltyCalculation;
import com.library.credit.bean.ReaderCreditAccount;

import java.math.BigDecimal;
import java.time.LocalDate;

public class RuleSelfTest {
    public static void main(String[] args) {
        assertPenalty(0, "0.00");
        assertPenalty(1, "0.50");
        assertPenalty(7, "3.50");
        assertPenalty(8, "4.50");
        assertPenalty(30, "26.50");
        assertPenalty(31, "28.50");
        assertPenalty(66, "98.50");
        assertPenalty(67, "100.00");

        assertLevel(0, "受限");
        assertLevel(59, "受限");
        assertLevel(60, "警示");
        assertLevel(74, "警示");
        assertLevel(75, "良好");
        assertLevel(89, "良好");
        assertLevel(90, "优秀");
        assertLevel(100, "优秀");

        check(CreditRule.applyChange(100, 2) == 100, "加分应封顶 100");
        check(CreditRule.applyChange(0, -5) == 0, "扣分应保底 0");
        check(CreditRule.applyChange(2, -5) == 0, "跨过下限时应停在 0");

        ReaderCreditAccount account = new ReaderCreditAccount();
        account.setMaxBorrow(5);
        account.setCurrentBorrowedCount(2);
        check(account.getCurrentAvailableBorrowCount() == 3, "可用额度应为 5 - 2 = 3");
        account.setCurrentBorrowedCount(8);
        check(account.getCurrentAvailableBorrowCount() == 0, "超借时可用额度应保底为 0");
        account.setCurrentBorrowedCount(-1);
        check(account.getCurrentBorrowedCount() == 0, "负数占用额度应归零");

        LocalDate due = LocalDate.of(2026, 12, 7);
        check(PenaltyUtil.calculateOverdueDays(due, due) == 0, "应还当日不算逾期");
        check(PenaltyUtil.calculateOverdueDays(due, due.plusDays(1)) == 1, "自然日差应为 1");
        check(PenaltyUtil.calculateOverdueDays(due, due.minusDays(1)) == 0, "提前归还不算逾期");

        System.out.println("RuleSelfTest PASS: penalty tiers, cap, credit boundary and dates.");
    }

    private static void assertPenalty(int days, String expectedAmount) {
        PenaltyCalculation calculation = PenaltyUtil.calculatePenalty(days);
        check(calculation.getOverdueDays() == days, "逾期天数回填错误: " + days);
        check(calculation.getAmount().compareTo(new BigDecimal(expectedAmount)) == 0,
                "逾期 " + days + " 天金额应为 " + expectedAmount + "，实际 " + calculation.getAmount());
    }

    private static void assertLevel(int score, String expectedLevel) {
        check(expectedLevel.equals(CreditRule.levelFor(score)),
                score + " 分等级应为 " + expectedLevel);
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}