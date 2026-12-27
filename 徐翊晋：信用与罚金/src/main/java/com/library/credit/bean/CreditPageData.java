package com.library.credit.bean;

import java.util.ArrayList;
import java.util.List;

public class CreditPageData {
    private ReaderCreditAccount account;
    private List<CreditLogEntry> logs = new ArrayList<CreditLogEntry>();

    public ReaderCreditAccount getAccount() {
        return account;
    }

    public void setAccount(ReaderCreditAccount account) {
        this.account = account;
    }

    public List<CreditLogEntry> getLogs() {
        return logs;
    }

    public void setLogs(List<CreditLogEntry> logs) {
        this.logs = logs;
    }
}