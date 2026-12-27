package com.library.credit.bean;

import java.util.ArrayList;
import java.util.List;

public class FinePageData {
    private ReaderCreditAccount account;
    private List<PenaltyView> unpaidFines = new ArrayList<PenaltyView>();
    private List<PenaltyView> paidFines = new ArrayList<PenaltyView>();

    public ReaderCreditAccount getAccount() {
        return account;
    }

    public void setAccount(ReaderCreditAccount account) {
        this.account = account;
    }

    public List<PenaltyView> getUnpaidFines() {
        return unpaidFines;
    }

    public void setUnpaidFines(List<PenaltyView> unpaidFines) {
        this.unpaidFines = unpaidFines;
    }

    public List<PenaltyView> getPaidFines() {
        return paidFines;
    }

    public void setPaidFines(List<PenaltyView> paidFines) {
        this.paidFines = paidFines;
    }
}