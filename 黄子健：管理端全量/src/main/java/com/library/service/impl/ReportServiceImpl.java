package com.library.service.impl;

import com.library.dao.ReportDao;
import com.library.dao.impl.ReportDaoImpl;
import com.library.service.ReportService;

import java.util.List;
import java.util.Map;

/**
 * 管理端统计报表实现（模块 D）。
 *
 * <p>四条 SQL 全部在 {@link com.library.dao.impl.ReportDaoImpl} 里，本类只做口径兜底
 * （TOP N 与天数取值范围），不拼 SQL、不拿连接。</p>
 */
public class ReportServiceImpl implements ReportService {

    /** TOP 排行默认名次 */
    private static final int DEFAULT_TOP_N = 10;

    /** TOP 排行最大名次，防止一次拉全表 */
    private static final int MAX_TOP_N = 50;

    /** 按日趋势默认天数 */
    private static final int DEFAULT_DAYS = 14;

    /** 按日趋势最大天数（SQL 里 seq 生成到 60 天） */
    private static final int MAX_DAYS = 60;

    private final ReportDao reportDao = new ReportDaoImpl();

    @Override
    public List<Map<String, Object>> topBorrowedBooks(int topN) {
        int safeTopN = topN < 1 ? DEFAULT_TOP_N : (topN > MAX_TOP_N ? MAX_TOP_N : topN);
        return reportDao.findTopBorrowedBooks(safeTopN);
    }

    @Override
    public List<Map<String, Object>> overdueList() {
        return reportDao.findOverdueList();
    }

    @Override
    public List<Map<String, Object>> dailyBorrowStats(int days) {
        int safeDays = days < 1 ? DEFAULT_DAYS : (days > MAX_DAYS ? MAX_DAYS : days);
        return reportDao.findDailyBorrowStats(safeDays);
    }

    @Override
    public List<Map<String, Object>> stockVsBorrowed() {
        return reportDao.findStockVsBorrowed();
    }
}
