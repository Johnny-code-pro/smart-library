package com.library.credit.service;

import com.library.credit.bean.CreditPageData;
import com.library.credit.bean.ReaderCreditAccount;
import com.library.credit.persistence.ReaderRepository;

import java.sql.SQLException;

public class CreditService {
    private final ReaderRepository readerRepository = new ReaderRepository();

    public CreditPageData load(int readerId) throws SQLException, BusinessException {
        ReaderCreditAccount account = readerRepository.findById(readerId);
        if (account == null) {
            throw new BusinessException("未找到当前读者，请检查登录会话。");
        }
        account.setCurrentBorrowedCount(readerRepository.countUnreturnedBorrows(readerId));
        CreditPageData data = new CreditPageData();
        data.setAccount(account);
        data.setLogs(readerRepository.findCreditLogs(readerId));
        return data;
    }
}