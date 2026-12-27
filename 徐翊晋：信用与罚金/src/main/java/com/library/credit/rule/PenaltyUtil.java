package com.library.credit.rule;

import com.library.credit.bean.PenaltyCalculation;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

public final class PenaltyUtil {
    public static final BigDecimal TIER_ONE_RATE = new BigDecimal("0.50");
    public static final BigDecimal TIER_TWO_RATE = new BigDecimal("1.00");
    public static final BigDecimal TIER_THREE_RATE = new BigDecimal("2.00");
    public static final BigDecimal MAX_AMOUNT = new BigDecimal("100.00");
    public static final String RULE_REMARK =
            "1-7天0.50元/天；8-30天1.00元/天；31天起2.00元/天；封顶100.00元";

    private PenaltyUtil() {
    }

    /**
     * 应还当日不算逾期，按自然日日期差计算。
     */
    public static int calculateOverdueDays(LocalDate dueDate, LocalDate actualDate) {
        if (dueDate == null) {
            throw new IllegalArgumentException("应还日期不能为空");
        }
        if (actualDate == null) {
            throw new IllegalArgumentException("归还日期不能为空");
        }
        long days = ChronoUnit.DAYS.between(dueDate, actualDate);
        return days > 0 ? (int) days : 0;
    }

    public static PenaltyCalculation calculatePenalty(int overdueDays) {
        if (overdueDays <= 0) {
            return new PenaltyCalculation(0, BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                    BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP), RULE_REMARK);
        }

        int firstTierDays = Math.min(overdueDays, 7);
        int secondTierDays = Math.min(Math.max(overdueDays - 7, 0), 23);
        int thirdTierDays = Math.max(overdueDays - 30, 0);

        BigDecimal amount = TIER_ONE_RATE.multiply(BigDecimal.valueOf(firstTierDays))
                .add(TIER_TWO_RATE.multiply(BigDecimal.valueOf(secondTierDays)))
                .add(TIER_THREE_RATE.multiply(BigDecimal.valueOf(thirdTierDays)))
                .setScale(2, RoundingMode.HALF_UP);
        amount = amount.min(MAX_AMOUNT);
        BigDecimal averageDailyRate = amount.divide(BigDecimal.valueOf(overdueDays), 2, RoundingMode.HALF_UP);
        return new PenaltyCalculation(overdueDays, amount, averageDailyRate, RULE_REMARK);
    }
}