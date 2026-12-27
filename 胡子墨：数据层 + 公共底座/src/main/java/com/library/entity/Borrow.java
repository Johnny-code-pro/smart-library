package com.library.entity;

import java.sql.Timestamp;
import java.math.BigDecimal;
import java.io.Serializable;

/**
 * 借阅记录实体，对应表 borrow
 */
public class Borrow implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 借阅ID */
    private int borrowId;
    /** 读者ID */
    private int readerId;
    /** 图书ID */
    private int bookId;
    /** 借出时间 */
    private Timestamp borrowTime;
    /** 应还时间 */
    private Timestamp dueTime;
    /** 实际归还时间 */
    private Timestamp returnTime;
    /** 已续借次数 */
    private int renewCount;
    /** 状态：0-借出 1-已还 2-逾期 */
    private int status;
    /** 本条产生的罚金（元） */
    private BigDecimal penaltyAmount;
    /** 罚金是否已缴：0-未缴 1-已缴 */
    private int penaltyPaid;
    /** 办理管理员ID */
    private Integer operatorId;
    /** 备注 */
    private String remark;
    /** 创建时间 */
    private Timestamp createTime;
    /** 更新时间 */
    private Timestamp updateTime;
    /** 非表字段，联表查询回填：读者姓名 */
    private String readerName;
    /** 非表字段，联表查询回填：书名 */
    private String bookTitle;

    public Borrow() {
    }

    public int getBorrowId() {
        return borrowId;
    }

    public void setBorrowId(int borrowId) {
        this.borrowId = borrowId;
    }

    public int getReaderId() {
        return readerId;
    }

    public void setReaderId(int readerId) {
        this.readerId = readerId;
    }

    public int getBookId() {
        return bookId;
    }

    public void setBookId(int bookId) {
        this.bookId = bookId;
    }

    public Timestamp getBorrowTime() {
        return borrowTime;
    }

    public void setBorrowTime(Timestamp borrowTime) {
        this.borrowTime = borrowTime;
    }

    public Timestamp getDueTime() {
        return dueTime;
    }

    public void setDueTime(Timestamp dueTime) {
        this.dueTime = dueTime;
    }

    public Timestamp getReturnTime() {
        return returnTime;
    }

    public void setReturnTime(Timestamp returnTime) {
        this.returnTime = returnTime;
    }

    public int getRenewCount() {
        return renewCount;
    }

    public void setRenewCount(int renewCount) {
        this.renewCount = renewCount;
    }

    public int getStatus() {
        return status;
    }

    public void setStatus(int status) {
        this.status = status;
    }

    public BigDecimal getPenaltyAmount() {
        return penaltyAmount;
    }

    public void setPenaltyAmount(BigDecimal penaltyAmount) {
        this.penaltyAmount = penaltyAmount;
    }

    public int getPenaltyPaid() {
        return penaltyPaid;
    }

    public void setPenaltyPaid(int penaltyPaid) {
        this.penaltyPaid = penaltyPaid;
    }

    public Integer getOperatorId() {
        return operatorId;
    }

    public void setOperatorId(Integer operatorId) {
        this.operatorId = operatorId;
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

    public Timestamp getUpdateTime() {
        return updateTime;
    }

    public void setUpdateTime(Timestamp updateTime) {
        this.updateTime = updateTime;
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
        return "Borrow{" +
                "borrowId=" + borrowId +
                ", " +
                "readerId=" + readerId +
                ", " +
                "bookId=" + bookId +
                ", " +
                "borrowTime=" + borrowTime +
                ", " +
                "dueTime=" + dueTime +
                ", " +
                "returnTime=" + returnTime +
                ", " +
                "renewCount=" + renewCount +
                ", " +
                "status=" + status +
                ", " +
                "penaltyAmount=" + penaltyAmount +
                ", " +
                "penaltyPaid=" + penaltyPaid +
                ", " +
                "operatorId=" + operatorId +
                ", " +
                "remark=" + remark +
                ", " +
                "createTime=" + createTime +
                ", " +
                "updateTime=" + updateTime +
                ", " +
                "readerName=" + readerName +
                ", " +
                "bookTitle=" + bookTitle +
                '}';
    }
}
