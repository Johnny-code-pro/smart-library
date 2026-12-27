package com.library.service.impl;

import com.library.dao.OpLogDao;
import com.library.dao.impl.OpLogDaoImpl;
import com.library.entity.OpLog;
import com.library.service.OpLogQueryService;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * 管理端操作日志查询实现（模块 D）。
 *
 * <p>纯读操作，不套事务、不写库；DAO 查不到返回空集合，分页兜底交给 DAO。</p>
 */
public class OpLogQueryServiceImpl implements OpLogQueryService {

    /** 单页默认条数上限 */
    private static final int MAX_PAGE_SIZE = 100;

    /** 操作类型清单：图书 / 读者 / 管理员 / 借还 / 预约，与各模块写日志时的 op_type 对应 */
    private static final List<String> OP_TYPES = Collections.unmodifiableList(Arrays.asList(
            "BOOK_ADD", "BOOK_UPDATE", "BOOK_DELETE", "BOOK_RESTORE", "BOOK_ON", "BOOK_OFF", "BOOK_COVER",
            "BOOK_STOCK_ADD", "BOOK_LOST", "BOOK_DAMAGED",
            "READER_FREEZE", "READER_UNFREEZE", "READER_CREDIT", "READER_DELETE",
            "ADMIN_ADD", "ADMIN_UPDATE", "ADMIN_ENABLE", "ADMIN_DISABLE", "ADMIN_RESET_PWD", "ADMIN_DELETE",
            "BORROW", "RETURN", "RENEW", "RESERVE", "RESERVE_CANCEL", "PENALTY_PAY"));

    private final OpLogDao opLogDao = new OpLogDaoImpl();

    @Override
    public List<OpLog> findPage(Integer adminId, String opType, int pageNo, int pageSize) {
        int safePageNo = pageNo < 1 ? 1 : pageNo;
        int safePageSize = pageSize < 1 ? 20 : (pageSize > MAX_PAGE_SIZE ? MAX_PAGE_SIZE : pageSize);
        return opLogDao.findPage(adminId, trimToNull(opType), safePageNo, safePageSize);
    }

    @Override
    public int count(Integer adminId, String opType) {
        return opLogDao.count(adminId, trimToNull(opType));
    }

    @Override
    public List<String> opTypeOptions() {
        return new ArrayList<String>(OP_TYPES);
    }

    private static String trimToNull(String text) {
        if (text == null) {
            return null;
        }
        String trimmed = text.trim();
        return trimmed.length() == 0 ? null : trimmed;
    }
}
