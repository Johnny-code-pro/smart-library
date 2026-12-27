package com.library.credit.bean;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class PenaltyView {
    private int penaltyId;
    private int readerId;
    private Integer borrowId;
    private int penaltyType;
    private String penaltyTypeLabel;
    private int overdueDays;
    private BigDecimal dailyRate;
    private BigDecimal amount;
    private int paidStatus;
    private LocalDateTime paidTime;
    private String remark;
    private LocalDateTime createTime;
    private LocalDateTime dueTime;
    private LocalDateTime returnTime;
    private String bookTitle;
    private String bookAuthor;

    public int getPenaltyId() {
        return penaltyId;
    }

    public void setPenaltyId(int penaltyId) {
        this.penaltyId = penaltyId;
    }

    public int getReaderId() {
        return readerId;
    }

    public void setReaderId(int readerId) {
        this.readerId = readerId;
    }

    public Integer getBorrowId() {
        return borrowId;
    }

    public void setBorrowId(Integer borrowId) {
        this.borrowId = borrowId;
    }

    public int getPenaltyType() {
        return penaltyType;
    }

    public void setPenaltyType(int penaltyType) {
        this.penaltyType = penaltyType;
    }

    public String getPenaltyTypeLabel() {
        return penaltyTypeLabel;
    }

    public void setPenaltyTypeLabel(String penaltyTypeLabel) {
        this.penaltyTypeLabel = penaltyTypeLabel;
    }

    public int getOverdueDays() {
        return overdueDays;
    }

    public void setOverdueDays(int overdueDays) {
        this.overdueDays = overdueDays;
    }

    public BigDecimal getDailyRate() {
        return dailyRate;
    }

    public void setDailyRate(BigDecimal dailyRate) {
        this.dailyRate = dailyRate;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = amount;
    }

    public int getPaidStatus() {
        return paidStatus;
    }

    public void setPaidStatus(int paidStatus) {
        this.paidStatus = paidStatus;
    }

    public LocalDateTime getPaidTime() {
        return paidTime;
    }

    public void setPaidTime(LocalDateTime paidTime) {
        this.paidTime = paidTime;
    }

    public String getRemark() {
        return remark;
    }

    public void setRemark(String remark) {
        this.remark = remark;
    }

    public LocalDateTime getCreateTime() {
        return createTime;
    }

    public void setCreateTime(LocalDateTime createTime) {
        this.createTime = createTime;
    }

    public LocalDateTime getDueTime() {
        return dueTime;
    }

    public void setDueTime(LocalDateTime dueTime) {
        this.dueTime = dueTime;
    }

    public LocalDateTime getReturnTime() {
        return returnTime;
    }

    public void setReturnTime(LocalDateTime returnTime) {
        this.returnTime = returnTime;
    }

    public String getBookTitle() {
        return bookTitle;
    }

    public void setBookTitle(String bookTitle) {
        this.bookTitle = bookTitle;
    }

    public String getBookAuthor() {
        return bookAuthor;
    }

    public void setBookAuthor(String bookAuthor) {
        this.bookAuthor = bookAuthor;
    }

    /**
     * 应还时间展示文本。
     *
     * @return yyyy-MM-dd HH:mm:ss 或 --
     */
    public String getDueTimeText() {
        return com.library.credit.util.DateUtil.formatDateTime(dueTime);
    }

    /**
     * 支付时间展示文本。
     *
     * @return yyyy-MM-dd HH:mm:ss 或 --
     */
    public String getPaidTimeText() {
        return com.library.credit.util.DateUtil.formatDateTime(paidTime);
    }

    /**
     * 金额展示文本，保留两位小数。
     *
     * @return 如 2.20
     */
    public String getAmountText() {
        return com.library.credit.util.DateUtil.formatMoney(amount);
    }

    /**
     * 每日单价展示文本，保留两位小数。
     *
     * @return 如 0.20
     */
    public String getDailyRateText() {
        return com.library.credit.util.DateUtil.formatMoney(dailyRate);
    }

    public boolean isUnpaid() {
        return paidStatus == 0;
    }
}