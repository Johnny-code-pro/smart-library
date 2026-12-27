package com.library.service.impl;

import com.library.dao.BorrowDao;
import com.library.dao.CreditLogDao;
import com.library.dao.OpLogDao;
import com.library.dao.PenaltyDao;
import com.library.dao.ReaderDao;
import com.library.dao.ReservationDao;
import com.library.dao.impl.BorrowDaoImpl;
import com.library.dao.impl.CreditLogDaoImpl;
import com.library.dao.impl.OpLogDaoImpl;
import com.library.dao.impl.PenaltyDaoImpl;
import com.library.dao.impl.ReaderDaoImpl;
import com.library.dao.impl.ReservationDaoImpl;
import com.library.entity.CreditLog;
import com.library.entity.OpLog;
import com.library.entity.Reader;
import com.library.exception.BizException;
import com.library.service.ReaderManageService;
import com.library.util.DBUtil;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 管理端读者管理业务实现（模块 D）。
 *
 * <p>写操作统一走 DBUtil 事务：业务动作 + 信用分流水 + 操作日志一起提交，
 * 任一环节异常回滚后抛 BizException，finally 中 DBUtil.close() 归还连接。</p>
 */
public class ReaderManageServiceImpl implements ReaderManageService {

    /** 信用分区间下限 */
    private static final int MIN_SCORE = 0;

    /** 信用分区间上限 */
    private static final int MAX_SCORE = 100;

    /** 低于该分值视为不可借，冻结阈值 */
    private static final int FREEZE_THRESHOLD = 60;

    /** 单页默认条数上限，防止前端传超大 pageSize 拖库 */
    private static final int MAX_PAGE_SIZE = 100;

    /** credit_log.change_type：5 = 管理员调整 */
    private static final int CHANGE_TYPE_ADMIN = 5;

    /** credit_log.reason 列宽 */
    private static final int MAX_REASON_LENGTH = 200;

    /** op_log.op_desc 列宽 */
    private static final int MAX_DESC_LENGTH = 500;

    private final ReaderDao readerDao = new ReaderDaoImpl();
    private final BorrowDao borrowDao = new BorrowDaoImpl();
    private final PenaltyDao penaltyDao = new PenaltyDaoImpl();
    private final ReservationDao reservationDao = new ReservationDaoImpl();
    private final CreditLogDao creditLogDao = new CreditLogDaoImpl();
    private final OpLogDao opLogDao = new OpLogDaoImpl();

    @Override
    public List<Reader> findPage(String keyword, Integer status, int pageNo, int pageSize) {
        int safePageNo = pageNo < 1 ? 1 : pageNo;
        int safePageSize = pageSize < 1 ? 10 : (pageSize > MAX_PAGE_SIZE ? MAX_PAGE_SIZE : pageSize);
        return readerDao.findPage(trimToNull(keyword), status, safePageNo, safePageSize);
    }

    @Override
    public int count(String keyword, Integer status) {
        return readerDao.count(trimToNull(keyword), status);
    }

    @Override
    public Reader getById(int readerId) {
        if (readerId <= 0) {
            return null;
        }
        return readerDao.findById(readerId);
    }

    @Override
    public Map<Integer, Integer> borrowingCounts(List<Reader> readers) {
        Map<Integer, Integer> result = new HashMap<Integer, Integer>();
        if (readers == null) {
            return result;
        }
        for (int i = 0; i < readers.size(); i++) {
            Reader reader = readers.get(i);
            result.put(Integer.valueOf(reader.getReaderId()),
                    Integer.valueOf(borrowDao.countBorrowing(reader.getReaderId())));
        }
        return result;
    }

    @Override
    public Map<Integer, BigDecimal> unpaidTotals(List<Reader> readers) {
        Map<Integer, BigDecimal> result = new HashMap<Integer, BigDecimal>();
        if (readers == null) {
            return result;
        }
        for (int i = 0; i < readers.size(); i++) {
            Reader reader = readers.get(i);
            BigDecimal amount = penaltyDao.sumUnpaid(reader.getReaderId());
            result.put(Integer.valueOf(reader.getReaderId()),
                    amount == null ? BigDecimal.ZERO : amount);
        }
        return result;
    }

    @Override
    public void freeze(int readerId, Integer operatorId, String ip) {
        changeStatus(readerId, 0, operatorId, ip);
    }

    @Override
    public void unfreeze(int readerId, Integer operatorId, String ip) {
        changeStatus(readerId, 1, operatorId, ip);
    }

    /**
     * 冻结/解冻的公共实现：同一事务内改状态并写操作日志。
     *
     * @param readerId   读者ID
     * @param status     目标状态，1 正常 / 0 冻结
     * @param operatorId 操作管理员ID
     * @param ip         操作IP
     */
    private void changeStatus(int readerId, int status, Integer operatorId, String ip) {
        if (readerId <= 0) {
            throw new BizException("读者ID不合法");
        }
        try {
            DBUtil.beginTransaction();
            Reader reader = readerDao.findById(readerId);
            if (reader == null) {
                throw new BizException("读者不存在或已被删除");
            }
            if (reader.getStatus() == status) {
                throw new BizException(status == 1
                        ? "该读者当前已是正常状态，无需解冻"
                        : "该读者当前已是冻结状态，无需重复冻结");
            }
            readerDao.updateStatus(readerId, status);
            String action = status == 1 ? "解冻读者" : "冻结读者";
            writeLog(operatorId, status == 1 ? "READER_UNFREEZE" : "READER_FREEZE",
                    action + " " + reader.getCardNo() + "（" + reader.getRealName() + "），信用分 "
                            + reader.getCreditScore(), ip);
            DBUtil.commit();
        } catch (BizException e) {
            DBUtil.rollback();
            throw e;
        } catch (SQLException e) {
            DBUtil.rollback();
            throw new BizException("修改读者状态失败：" + e.getMessage(), e);
        } catch (RuntimeException e) {
            DBUtil.rollback();
            throw e;
        } finally {
            DBUtil.close();
        }
    }

    @Override
    public int adjustCredit(int readerId, int delta, String reason, Integer operatorId, String ip) {
        if (readerId <= 0) {
            throw new BizException("读者ID不合法");
        }
        if (delta == 0) {
            throw new BizException("调整分值不能为 0");
        }
        if (delta > 100 || delta < -100) {
            throw new BizException("单次调整幅度不能超过 100 分");
        }
        // credit_log.reason 是 VARCHAR(200)，超长会被 MySQL 拒绝，这里提前给友好提示
        String safeReason = isBlank(reason) ? "管理员手工调整" : reason.trim();
        if (safeReason.length() > MAX_REASON_LENGTH) {
            throw new BizException("调整原因不能超过 " + MAX_REASON_LENGTH + " 字，当前 " + safeReason.length() + " 字");
        }
        try {
            DBUtil.beginTransaction();
            Reader reader = readerDao.findById(readerId);
            if (reader == null) {
                throw new BizException("读者不存在或已被删除");
            }
            int before = reader.getCreditScore();
            int after = before + delta;
            if (after < MIN_SCORE) {
                after = MIN_SCORE;
            }
            if (after > MAX_SCORE) {
                after = MAX_SCORE;
            }
            if (after == before) {
                throw new BizException("信用分已是 " + before + " 分，本次调整后无变化（区间 0-100）");
            }
            readerDao.updateCreditScore(readerId, after);
            insertCreditLog(readerId, after - before, before, after, safeReason, operatorId);

            boolean autoFrozen = false;
            if (after < FREEZE_THRESHOLD && reader.getStatus() == 1) {
                readerDao.updateStatus(readerId, 0);
                autoFrozen = true;
            }
            writeLog(operatorId, "READER_CREDIT",
                    "调整读者 " + reader.getCardNo() + " 信用分 " + before + "→" + after
                            + "（" + (delta > 0 ? "+" : "") + delta + "，原因：" + safeReason + "）"
                            + (autoFrozen ? "，低于 " + FREEZE_THRESHOLD + " 分已自动冻结" : ""), ip);
            DBUtil.commit();
            return after;
        } catch (BizException e) {
            DBUtil.rollback();
            throw e;
        } catch (SQLException e) {
            DBUtil.rollback();
            throw new BizException("调整信用分失败：" + e.getMessage(), e);
        } catch (RuntimeException e) {
            DBUtil.rollback();
            throw e;
        } finally {
            DBUtil.close();
        }
    }

    @Override
    public void delete(int readerId, Integer operatorId, String ip) {
        if (readerId <= 0) {
            throw new BizException("读者ID不合法");
        }
        try {
            DBUtil.beginTransaction();
            Reader reader = readerDao.findById(readerId);
            if (reader == null) {
                throw new BizException("读者不存在或已被删除");
            }
            // 外键是 RESTRICT，提前判定能给出「具体有多少条」的提示，而不是直接抛数据库异常
            int borrowing = borrowDao.countBorrowing(readerId);
            if (borrowing > 0) {
                throw new BizException("该读者存在 " + borrowing + " 本在借图书，归还后才能删除");
            }
            int borrowHistory = borrowDao.count(Integer.valueOf(readerId), null, null);
            if (borrowHistory > 0) {
                throw new BizException("该读者有 " + borrowHistory + " 条历史借阅记录，无法删除（外键保护）");
            }
            int penaltyCount = penaltyDao.count(Integer.valueOf(readerId), null);
            if (penaltyCount > 0) {
                throw new BizException("该读者有 " + penaltyCount + " 条罚金记录，无法删除（外键保护）");
            }
            int reserveCount = reservationDao.count(Integer.valueOf(readerId), null);
            if (reserveCount > 0) {
                throw new BizException("该读者有 " + reserveCount + " 条预约记录，无法删除（外键保护）");
            }
            readerDao.delete(readerId);
            writeLog(operatorId, "READER_DELETE",
                    "删除读者 " + reader.getCardNo() + "（" + reader.getRealName() + "）", ip);
            DBUtil.commit();
        } catch (BizException e) {
            DBUtil.rollback();
            throw e;
        } catch (SQLException e) {
            DBUtil.rollback();
            throw new BizException("删除读者失败：" + e.getMessage(), e);
        } catch (RuntimeException e) {
            DBUtil.rollback();
            if (isConstraintViolation(e)) {
                throw new BizException("该读者存在关联业务数据（借阅/罚金/预约/信用流水），无法删除");
            }
            throw e;
        } finally {
            DBUtil.close();
        }
    }

    /**
     * 写一条信用分流水。
     *
     * @param readerId 读者ID
     * @param change   分值变化
     * @param before   变化前分值
     * @param after    变化后分值
     * @param reason   调整原因
     * @param operator 操作管理员ID
     */
    private void insertCreditLog(int readerId, int change, int before, int after,
                                 String reason, Integer operator) {
        CreditLog log = new CreditLog();
        log.setReaderId(readerId);
        log.setChangeScore(change);
        log.setBeforeScore(before);
        log.setAfterScore(after);
        log.setChangeType(CHANGE_TYPE_ADMIN);
        log.setReason(isBlank(reason) ? "管理员手工调整" : reason.trim());
        log.setOperatorId(operator);
        log.setCreateTime(new Timestamp(System.currentTimeMillis()));
        creditLogDao.insert(log);
    }

    /**
     * 写一条管理员操作日志，与业务动作同一事务，回滚时日志也不留。
     */
    private void writeLog(Integer operatorId, String opType, String opDesc, String ip) {
        OpLog log = new OpLog();
        log.setAdminId(operatorId);
        log.setOpType(opType);
        // op_log.op_desc 是 VARCHAR(500)，描述里拼了原因等可变内容，保险起见截断
        log.setOpDesc(truncate(opDesc, MAX_DESC_LENGTH));
        log.setIp(ip);
        log.setCreateTime(new Timestamp(System.currentTimeMillis()));
        opLogDao.insert(log);
    }

    /**
     * 判断异常链里是否有外键/唯一约束冲突，DAO 会把 SQLException 包一层再抛。
     *
     * @param error 待检查异常
     * @return 命中数据库约束冲突返回 true
     */
    private static boolean isConstraintViolation(Throwable error) {
        Throwable current = error;
        int depth = 0;
        while (current != null && depth < 10) {
            if (current instanceof java.sql.SQLIntegrityConstraintViolationException) {
                return true;
            }
            String message = current.getMessage();
            if (message != null && (message.contains("foreign key") || message.contains("Cannot delete")
                    || message.contains("constraint fails") || message.contains("1451"))) {
                return true;
            }
            current = current.getCause();
            depth++;
        }
        return false;
    }

    private static boolean isBlank(String text) {
        return text == null || text.trim().length() == 0;
    }

    /**
     * 按数据库列宽截断字符串。
     *
     * @param text 原文本，可为 null
     * @param max  最大长度
     * @return 截断后的文本，null 入参返回空串
     */
    private static String truncate(String text, int max) {
        if (text == null) {
            return "";
        }
        return text.length() <= max ? text : text.substring(0, max);
    }

    private static String trimToNull(String text) {
        if (text == null) {
            return null;
        }
        String trimmed = text.trim();
        return trimmed.length() == 0 ? null : trimmed;
    }
}
