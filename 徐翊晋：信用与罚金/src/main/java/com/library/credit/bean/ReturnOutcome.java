package com.library.credit.bean;

import java.math.BigDecimal;

public class ReturnOutcome {
    private int borrowId;
    private int overdueDays;
    private BigDecimal penaltyAmount = BigDecimal.ZERO;
    private boolean penaltyCreated;
    private Integer penaltyId;
    private boolean creditChanged;
    private int beforeScore;
    private int afterScore;
    private int creditChange;

    public int getBorrowId() {
        return borrowId;
    }

    public void setBorrowId(int borrowId) {
        this.borrowId = borrowId;
    }

    public int getOverdueDays() {
        return overdueDays;
    }

    public void setOverdueDays(int overdueDays) {
        this.overdueDays = overdueDays;
    }

    public BigDecimal getPenaltyAmount() {
        return penaltyAmount;
    }

    public void setPenaltyAmount(BigDecimal penaltyAmount) {
        this.penaltyAmount = penaltyAmount;
    }

    public boolean isPenaltyCreated() {
        return penaltyCreated;
    }

    public void setPenaltyCreated(boolean penaltyCreated) {
        this.penaltyCreated = penaltyCreated;
    }

    public Integer getPenaltyId() {
        return penaltyId;
    }

    public void setPenaltyId(Integer penaltyId) {
        this.penaltyId = penaltyId;
    }

    public boolean isCreditChanged() {
        return creditChanged;
    }

    public void setCreditChanged(boolean creditChanged) {
        this.creditChanged = creditChanged;
    }

    public int getBeforeScore() {
        return beforeScore;
    }

    public void setBeforeScore(int beforeScore) {
        this.beforeScore = beforeScore;
    }

    public int getAfterScore() {
        return afterScore;
    }

    public void setAfterScore(int afterScore) {
        this.afterScore = afterScore;
    }

    public int getCreditChange() {
        return creditChange;
    }

    public void setCreditChange(int creditChange) {
        this.creditChange = creditChange;
    }
}