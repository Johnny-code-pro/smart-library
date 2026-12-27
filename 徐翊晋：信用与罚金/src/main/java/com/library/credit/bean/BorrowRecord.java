package com.library.credit.bean;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class BorrowRecord {
    private int borrowId;
    private int readerId;
    private int bookId;
    private LocalDateTime dueTime;
    private LocalDateTime returnTime;
    private int status;
    private BigDecimal penaltyAmount;
    private int penaltyPaid;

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
}