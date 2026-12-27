package com.library.entity;

import java.sql.Timestamp;
import java.math.BigDecimal;
import java.io.Serializable;

/**
 * 罚金实体，对应表 penalty
 */
public class Penalty implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 罚金ID */
    private int penaltyId;
    /** 读者ID */
    private int readerId;
    /** 关联借阅ID */
    private Integer borrowId;
    /** 类型：1-逾期 2-污损 3-丢失 */
    private int penaltyType;
    /** 逾期天数 */
    private int overdueDays;
    /** 结算时的每日单价（元） */
    private BigDecimal dailyRate;
    /** 本笔罚金金额（元） */
    private BigDecimal amount;
    /** 缴费状态：0-未缴 1-已缴 */
    private int paidStatus;
    /** 缴费时间 */
    private Timestamp paidTime;
    /** 备注 */
    private String remark;
    /** 创建时间 */
    private Timestamp createTime;
    /** 非表字段，联表查询回填：读者姓名 */
    private String readerName;
    /** 非表字段，联表查询回填：书名 */
    private String bookTitle;

    public Penalty() {
    }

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

    public Timestamp getPaidTime() {
        return paidTime;
    }

    public void setPaidTime(Timestamp paidTime) {
        this.paidTime = paidTime;
    }

    public String getRemark() {
        return remark;
    }

    public void setRemark(String remark) {
        this.remark = remark;
    }

    public Timestamp getCreateTime() {
        return createTime;
    }

    public void setCreateTime(Timestamp createTime) {
        this.createTime = createTime;
    }

    public String getReaderName() {
        return readerName;
    }

    public void setReaderName(String readerName) {
        this.readerName = readerName;
    }

    public String getBookTitle() {
        return bookTitle;
    }

    public void setBookTitle(String bookTitle) {
        this.bookTitle = bookTitle;
    }

    @Override
    public String toString() {
        return "Penalty{" +
                "penaltyId=" + penaltyId +
                ", " +
                "readerId=" + readerId +
                ", " +
                "borrowId=" + borrowId +
                ", " +
                "penaltyType=" + penaltyType +
                ", " +
                "overdueDays=" + overdueDays +
                ", " +
                "dailyRate=" + dailyRate +
                ", " +
                "amount=" + amount +
                ", " +
                "paidStatus=" + paidStatus +
                ", " +
                "paidTime=" + paidTime +
                ", " +
                "remark=" + remark +
                ", " +
                "createTime=" + createTime +
                ", " +
                "readerName=" + readerName +
                ", " +
                "bookTitle=" + bookTitle +
                '}';
    }
}
