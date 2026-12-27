package com.library.credit.service;

import com.library.credit.bean.FinePageData;
import com.library.credit.bean.ReaderCreditAccount;
import com.library.credit.persistence.PenaltyRepository;
import com.library.credit.persistence.ReaderRepository;

import java.sql.SQLException;

public class FineService {
    private final ReaderRepository readerRepository = new ReaderRepository();
    private final PenaltyRepository penaltyRepository = new PenaltyRepository();

    public FinePageData load(int readerId) throws SQLException, BusinessException {
        ReaderCreditAccount account = readerRepository.findById(readerId);
        if (account == null) {
            throw new BusinessException("未找到当前读者，请检查登录会话。");
        }
        FinePageData data = new FinePageData();
        data.setAccount(account);
        data.setUnpaidFines(penaltyRepository.listByReader(readerId, 0));
        data.setPaidFines(penaltyRepository.listByReader(readerId, 1));
        return data;
    }
}