package com.library.credit.bean;

import java.math.BigDecimal;

public class PenaltyCalculation {
    private final int overdueDays;
    private final BigDecimal amount;
    private final BigDecimal averageDailyRate;
    private final String ruleRemark;

    public PenaltyCalculation(int overdueDays, BigDecimal amount, BigDecimal averageDailyRate, String ruleRemark) {
        this.overdueDays = overdueDays;
        this.amount = amount;
        this.averageDailyRate = averageDailyRate;
        this.ruleRemark = ruleRemark;
    }

    public int getOverdueDays() {
        return overdueDays;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public BigDecimal getAverageDailyRate() {
        return averageDailyRate;
    }

    public String getRuleRemark() {
        return ruleRemark;
    }
}