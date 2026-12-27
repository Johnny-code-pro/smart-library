package com.library.credit.bean;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public class PaymentResult implements Serializable {
    private static final long serialVersionUID = 1L;

    private int penaltyId;
    private BigDecimal amount;
    private String paymentMethod;
    private String paymentMethodLabel;
    private String transactionNo;
    private LocalDateTime paidTime;
    private String bookTitle;

    public int getPenaltyId() {
        return penaltyId;
    }

    public void setPenaltyId(int penaltyId) {
        this.penaltyId = penaltyId;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = amount;
    }

    public String getPaymentMethod() {
        return paymentMethod;
    }

    public void setPaymentMethod(String paymentMethod) {
        this.paymentMethod = paymentMethod;
    }

    public String getPaymentMethodLabel() {
        return paymentMethodLabel;
    }

    public void setPaymentMethodLabel(String paymentMethodLabel) {
        this.paymentMethodLabel = paymentMethodLabel;
    }

    public String getTransactionNo() {
        return transactionNo;
    }

    public void setTransactionNo(String transactionNo) {
        this.transactionNo = transactionNo;
    }

    public LocalDateTime getPaidTime() {
        return paidTime;
    }

    public void setPaidTime(LocalDateTime paidTime) {
        this.paidTime = paidTime;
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
     * 支付时间展示文本。
     *
     * @return yyyy-MM-dd HH:mm:ss 或 --
     */
    public String getPaidTimeText() {
        return com.library.credit.util.DateUtil.formatDateTime(paidTime);
    }

    public String getBookTitle() {
        return bookTitle;
    }

    public void setBookTitle(String bookTitle) {
        this.bookTitle = bookTitle;
    }
}