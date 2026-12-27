package com.library.credit.bean;

import com.library.credit.rule.CreditRule;

public class ReaderCreditAccount {
    private int readerId;
    private String username;
    private String realName;
    private int creditScore;
    private int maxBorrow;
    private int currentBorrowedCount;
    private int status;

    public ReaderCreditAccount() {
    }

    public ReaderCreditAccount(int readerId, String username, String realName,
                               int creditScore, int maxBorrow, int status) {
        this.readerId = readerId;
        this.username = username;
        this.realName = realName;
        this.creditScore = creditScore;
        this.maxBorrow = maxBorrow;
        this.status = status;
    }

    public int getReaderId() {
        return readerId;
    }

    public void setReaderId(int readerId) {
        this.readerId = readerId;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getRealName() {
        return realName;
    }

    public void setRealName(String realName) {
        this.realName = realName;
    }

    public int getCreditScore() {
        return creditScore;
    }

    public void setCreditScore(int creditScore) {
        this.creditScore = creditScore;
    }

    /**
     * 基础额度：由 reader.max_borrow 保存的同时可借册数上限。
     */
    public int getMaxBorrow() {
        return maxBorrow;
    }

    public void setMaxBorrow(int maxBorrow) {
        this.maxBorrow = maxBorrow;
    }

    /**
     * 当前占用额度：读者尚未归还的借阅记录数。
     */
    public int getCurrentBorrowedCount() {
        return currentBorrowedCount;
    }

    public void setCurrentBorrowedCount(int currentBorrowedCount) {
        this.currentBorrowedCount = Math.max(0, currentBorrowedCount);
    }

    /**
     * 当前可用额度 = 基础额度 - 未归还借阅数，最低为 0。
     */
    public int getCurrentAvailableBorrowCount() {
        return Math.max(0, maxBorrow - currentBorrowedCount);
    }

    public int getStatus() {
        return status;
    }

    public void setStatus(int status) {
        this.status = status;
    }

    public String getCreditLevel() {
        return CreditRule.levelFor(creditScore);
    }

    public String getLevelCssClass() {
        return CreditRule.levelCssClassFor(creditScore);
    }

    public int getProgressPercent() {
        return Math.max(0, Math.min(100, creditScore));
    }
}