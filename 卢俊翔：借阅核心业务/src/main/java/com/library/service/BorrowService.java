package com.library.service;

import com.library.dao.BookDao;
import com.library.dao.BorrowDao;
import com.library.dao.PenaltyDao;
import com.library.dao.ReaderDao;
import com.library.dao.ReservationDao;
import com.library.entity.Book;
import com.library.entity.Borrow;
import com.library.entity.Reader;
import com.library.entity.Reservation;
import com.library.util.DBUtil;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.Collections;
import java.util.List;

/**
 * 借阅核心业务（成员 C · 卢俊翔）。
 *
 * <p>对应任务书 F04 借书提交 / F05 还书 / F06 续借 / F07 预约与取消，
 * 并负责「到书保留」「预约队列」「过期扫描」「逾期扫描」。</p>
 *
 * <p><b>严格遵循组长《成员上手手册》四条铁律：</b></p>
 * <ol>
 *   <li>实体只用 {@code com.library.entity} 现成的 8 个，本模块不新建 DTO / VO；</li>
 *   <li>数据库只通过 {@code com.library.dao} 的 8 个接口访问，本类不写一行 SQL；</li>
 *   <li>所有写操作套 {@link DBUtil} 事务模板：beginTransaction → DAO → commit/rollback
 *       → finally close()；本类<b>不 import java.sql.Connection</b>；</li>
 *   <li>只改自己目录下的文件，不碰别人的目录、不碰 web.xml。</li>
 * </ol>
 *
 * <p>写操作统一返回 {@link BizResult}，失败给中文提示而不抛异常，避免 Tomcat 500。
 * 方法不依赖 HttpSession，成员 E 的柜台借还可直接复用。</p>
 */
public class BorrowService {

    // =====================================================================
    // 事务模板（组长 README 第 8 节）
    // =====================================================================

    private interface TxWork {
        BizResult run();
    }

    private BizResult inTransaction(TxWork work) {
        try {
            DBUtil.beginTransaction();
            BizResult result = work.run();
            if (result != null && result.isSuccess()) {
                DBUtil.commit();
            } else {
                DBUtil.rollback();
            }
            return result;
        } catch (SQLException e) {
            // DBUtil.beginTransaction / commit 声明了受检异常（README 第 8 节模板未覆盖）
            DBUtil.rollback();
            return BizResult.fail("DB_ERROR", "数据库事务失败：" + e.getMessage());
        } catch (RuntimeException e) {
            DBUtil.rollback();
            throw e;
        } finally {
            DBUtil.close();
        }
    }

    // =====================================================================
    // F04 借书提交
    // =====================================================================

    /**
     * 普通借书，按任务书顺序执行 5 项校验：
     * 1 可用额度 → 2 信用档位 → 3 停借状态 → 4 可借数量（含到书保留） → 5 同 ISBN 未还。
     *
     * @param readerId 读者主键
     * @param bookId   图书主键
     * @param operator 操作来源标记，读者自助传 "READER"，E 的柜台传 "ADMIN"
     */
    public BizResult borrow(final int readerId, final int bookId, final String operator) {
        return inTransaction(new TxWork() {
            @Override
            public BizResult run() {
                Reader reader = DaoProvider.readerDao().findById(readerId);
                if (reader == null) {
                    return BizResult.fail("READER_NOT_FOUND", "读者不存在，无法借书");
                }

                // 校验 1：可用额度（在借册数 < max_borrow）
                BizResult r = checkQuota(reader);
                if (r != null) {
                    return r;
                }
                // 校验 2：信用档位（信用分及格 + 无未缴罚金）
                r = checkCredit(reader);
                if (r != null) {
                    return r;
                }
                // 校验 3：停借状态（reader.status = 1）
                r = checkReaderStatus(reader);
                if (r != null) {
                    return r;
                }

                // 校验 4：可借数量（图书存在、上架、available_count > 0，且未被他人预约保留）
                Book book = DaoProvider.bookDao().findById(bookId);
                r = checkBookBorrowable(book, readerId);
                if (r != null) {
                    return r;
                }

                // 校验 5：同一本书未还不可重复借
                r = checkNotAlreadyBorrowed(readerId, bookId);
                if (r != null) {
                    return r;
                }

                // 全部通过 → 同一事务内：扣可借数 + 写借阅记录
                Timestamp now = BorrowRules.now();
                int affected = DaoProvider.bookDao().updateAvailableCount(bookId, -1);
                if (affected <= 0) {
                    return BizResult.fail("NO_STOCK", "可借册数不足，借书失败");
                }
                Borrow borrow = newBorrow(readerId, bookId, now, operator);
                DaoProvider.borrowDao().insert(borrow);

                return BizResult.ok("借书成功！应还日期 "
                        + borrow.getDueTime().toString().substring(0, 10), borrow);
            }
        });
    }

    /**
     * 预约读者取书（到书保留兑现）。
     * 跳过「校验 4 的保留冲突」，但仍执行 1/2/3/5 与库存扣减，保证数量守恒。
     */
    public BizResult borrowByReservation(final int readerId, final int reserveId,
                                         final String operator) {
        return inTransaction(new TxWork() {
            @Override
            public BizResult run() {
                Reservation res = DaoProvider.reservationDao().findById(reserveId);
                if (res == null) {
                    return BizResult.fail("RES_NOT_FOUND", "预约记录不存在");
                }
                if (res.getReaderId() != readerId) {
                    return BizResult.fail("NOT_OWNER", "该预约不属于当前读者");
                }
                if (res.getStatus() != BorrowRules.RES_NOTIFIED) {
                    return BizResult.fail("RES_NOT_READY", "该预约尚未到书通知，暂不能取书");
                }
                Timestamp now = BorrowRules.now();
                if (res.getExpireTime() != null && now.after(res.getExpireTime())) {
                    return BizResult.fail("RES_EXPIRED", "保留期已过，请先执行过期扫描");
                }

                Reader reader = DaoProvider.readerDao().findById(readerId);
                if (reader == null) {
                    return BizResult.fail("READER_NOT_FOUND", "读者不存在");
                }
                BizResult r = checkQuota(reader);
                if (r != null) {
                    return r;
                }
                r = checkCredit(reader);
                if (r != null) {
                    return r;
                }
                r = checkReaderStatus(reader);
                if (r != null) {
                    return r;
                }
                r = checkNotAlreadyBorrowed(readerId, res.getBookId());
                if (r != null) {
                    return r;
                }

                Book book = DaoProvider.bookDao().findById(res.getBookId());
                if (book == null || book.getStatus() != BorrowRules.STATUS_NORMAL) {
                    return BizResult.fail("NO_STOCK", "保留图书当前不可借，请联系管理员");
                }

                // 取书消耗的是「为本人保留」的那一册：还书时未回补可借数，故此处不扣减；
                // 若该书仍有可借册（多册场景或历史数据），优先从可借册里扣。
                if (book.getAvailableCount() > 0) {
                    int affected = DaoProvider.bookDao().updateAvailableCount(res.getBookId(), -1);
                    if (affected <= 0) {
                        return BizResult.fail("NO_STOCK", "可借册数不足，取书失败");
                    }
                }
                Borrow borrow = newBorrow(readerId, res.getBookId(), now,
                        operator + "/RES#" + reserveId);
                DaoProvider.borrowDao().insert(borrow);
                DaoProvider.reservationDao().updateStatus(reserveId,
                        BorrowRules.RES_TAKEN, null);
                reorderQueue(res.getBookId(), res.getQueueNo(), now);

                return BizResult.ok("预约取书成功！应还日期 "
                        + borrow.getDueTime().toString().substring(0, 10), borrow);
            }
        });
    }

    // =====================================================================
    // F05 还书（含逾期结算与到书回补）
    // =====================================================================

    /**
     * 还书：结算逾期罚金 → 回补可借册数 → 通知预约队首（到书保留）。
     *
     * @param borrowId 借阅记录主键
     * @param readerId 读者主键；传 0 表示管理员柜台办理，跳过「只能还自己的书」校验
     */
    public BizResult returnBook(final int borrowId, final int readerId,
                                final String operator) {
        return inTransaction(new TxWork() {
            @Override
            public BizResult run() {
                Borrow borrow = DaoProvider.borrowDao().findById(borrowId);
                if (borrow == null) {
                    return BizResult.fail("BORROW_NOT_FOUND", "借阅记录不存在");
                }
                if (readerId > 0 && borrow.getReaderId() != readerId) {
                    return BizResult.fail("NOT_OWNER", "不能归还他人的借阅记录");
                }
                if (borrow.getStatus() == BorrowRules.BORROW_RETURNED) {
                    return BizResult.fail("ALREADY_RETURNED", "该记录已归还，请勿重复操作");
                }

                Timestamp now = BorrowRules.now();
                int overdueDays = BorrowRules.overdueDays(borrow.getDueTime(), now);
                BigDecimal fine = AppContext.penaltyGateway()
                        .settleOverdue(borrowId, borrow.getReaderId(), overdueDays);
                if (fine == null) {
                    fine = BigDecimal.ZERO;
                }

                // 还书后统一置 1-已还；逾期信息由 penalty_amount 与 penalty 表承载
                DaoProvider.borrowDao().updateReturn(borrowId, now,
                        BorrowRules.BORROW_RETURNED, fine);

                if (overdueDays == 0) {
                    AppContext.penaltyGateway().onReturnOnTime(borrow.getReaderId(), borrowId);
                }

                // 到书保留：有排队者则把这一册留给队首（不增加可借数），并通知队首保留 HOLD_DAYS 天；
                // 无人排队才真正回补可借数。这样「可借数」始终等于「可以立刻借走的册数」。
                boolean notified = notifyNextInQueue(borrow.getBookId(), now);
                if (!notified) {
                    DaoProvider.bookDao().updateAvailableCount(borrow.getBookId(), +1);
                }

                String msg = "还书成功";
                if (overdueDays > 0) {
                    msg += "，逾期 " + overdueDays + " 天，罚金 " + fine + " 元（待缴纳）";
                }
                if (notified) {
                    msg += "；该书已为预约队首保留 " + BorrowRules.HOLD_DAYS + " 天，暂不计入可借";
                }
                return BizResult.ok(msg);
            }
        });
    }

    // =====================================================================
    // F06 续借
    // =====================================================================

    /** 续借一次 +15 天：未还、未逾期、未超过次数、读者未冻结。 */
    public BizResult renew(final int borrowId, final int readerId, final String operator) {
        return inTransaction(new TxWork() {
            @Override
            public BizResult run() {
                Borrow borrow = DaoProvider.borrowDao().findById(borrowId);
                if (borrow == null) {
                    return BizResult.fail("BORROW_NOT_FOUND", "借阅记录不存在");
                }
                if (readerId > 0 && borrow.getReaderId() != readerId) {
                    return BizResult.fail("NOT_OWNER", "不能续借他人的借阅记录");
                }
                if (borrow.getStatus() == BorrowRules.BORROW_RETURNED) {
                    return BizResult.fail("ALREADY_RETURNED", "已归还的图书不能续借");
                }
                if (borrow.getRenewCount() >= BorrowRules.MAX_RENEW_COUNT) {
                    return BizResult.fail("RENEW_LIMIT", "每本图书最多续借 1 次");
                }
                Timestamp now = BorrowRules.now();
                if (borrow.getDueTime() != null && !borrow.getDueTime().after(now)) {
                    return BizResult.fail("OVERDUE", "图书已逾期，请先归还并缴纳罚金");
                }
                Reader reader = DaoProvider.readerDao().findById(borrow.getReaderId());
                if (reader == null || reader.getStatus() != BorrowRules.STATUS_NORMAL) {
                    return BizResult.fail("READER_FROZEN", "账户被冻结，不能续借");
                }

                Timestamp newDue = BorrowRules.plusDays(borrow.getDueTime(),
                        BorrowRules.RENEW_DAYS);
                DaoProvider.borrowDao().updateRenew(borrowId, newDue,
                        borrow.getRenewCount() + 1);
                return BizResult.ok("续借成功，新应还日期 " + newDue.toString().substring(0, 10));
            }
        });
    }

    // =====================================================================
    // F07 预约与取消
    // =====================================================================

    /** 预约：图书无可借册数时才允许排队；冻结账户、重复预约均拦截。 */
    public BizResult reserve(final int readerId, final int bookId) {
        return inTransaction(new TxWork() {
            @Override
            public BizResult run() {
                Reader reader = DaoProvider.readerDao().findById(readerId);
                if (reader == null) {
                    return BizResult.fail("READER_NOT_FOUND", "读者不存在");
                }
                if (reader.getStatus() != BorrowRules.STATUS_NORMAL
                        || reader.getCreditScore() < BorrowRules.CREDIT_PASS_LINE) {
                    return BizResult.fail("READER_FROZEN", "账户被冻结或信用分不足，禁止预约");
                }
                Book book = DaoProvider.bookDao().findById(bookId);
                if (book == null) {
                    return BizResult.fail("BOOK_NOT_FOUND", "图书不存在");
                }
                if (book.getStatus() != BorrowRules.STATUS_NORMAL) {
                    return BizResult.fail("BOOK_OFF_SHELF", "图书已下架，不能预约");
                }
                if (DaoProvider.reservationDao().findActive(readerId, bookId) != null) {
                    return BizResult.fail("RES_DUPLICATE", "你已有该书的有效预约，请勿重复预约");
                }

                List<Reservation> holds = DaoProvider.reservationDao()
                        .findByBookId(bookId, BorrowRules.RES_NOTIFIED);
                if (book.getAvailableCount() > 0 && (holds == null || holds.isEmpty())) {
                    return BizResult.fail("BOOK_AVAILABLE", "当前还有可借册数，请直接借阅");
                }

                int queueNo = DaoProvider.reservationDao().maxQueueNo(bookId) + 1;
                Reservation res = new Reservation();
                res.setReaderId(readerId);
                res.setBookId(bookId);
                res.setReserveTime(BorrowRules.now());
                res.setQueueNo(queueNo);
                res.setStatus(BorrowRules.RES_WAITING);
                res.setRemark("读者自助预约");
                DaoProvider.reservationDao().insert(res);

                return BizResult.ok("预约成功，当前排队序号 " + queueNo, res);
            }
        });
    }

    /** 取消预约：置 3-已取消、重排队列；若取消的是队首则通知下一位。 */
    public BizResult cancelReservation(final int reserveId, final int readerId) {
        return inTransaction(new TxWork() {
            @Override
            public BizResult run() {
                Reservation res = DaoProvider.reservationDao().findById(reserveId);
                if (res == null) {
                    return BizResult.fail("RES_NOT_FOUND", "预约记录不存在");
                }
                if (res.getReaderId() != readerId) {
                    return BizResult.fail("NOT_OWNER", "不能取消他人的预约");
                }
                if (res.getStatus() != BorrowRules.RES_WAITING
                        && res.getStatus() != BorrowRules.RES_NOTIFIED) {
                    return BizResult.fail("RES_INVALID", "该预约已失效，无需取消");
                }
                boolean wasNotified = res.getStatus() == BorrowRules.RES_NOTIFIED;
                Timestamp now = BorrowRules.now();
                DaoProvider.reservationDao().updateStatus(reserveId,
                        BorrowRules.RES_CANCELLED, now);
                reorderQueue(res.getBookId(), res.getQueueNo(), now);
                if (wasNotified) {
                    // 释放为本人保留的那一册：有人排队就转给下一位，没人排队才回补可借数
                    releaseHeldCopy(res.getBookId(), now);
                }
                return BizResult.ok("预约已取消");
            }
        });
    }

    // =====================================================================
    // 定时扫描（可由管理员按钮触发，组长 README 第 9 节说明当前无调度器）
    // =====================================================================

    /** 到书保留过期扫描：置 4-已过期、通知 D 扣信用分、重排队列并通知新队首。 */
    public BizResult scanExpiredHolds() {
        return inTransaction(new TxWork() {
            @Override
            public BizResult run() {
                Timestamp now = BorrowRules.now();
                List<Reservation> list = DaoProvider.reservationDao().findExpired(now);
                if (list == null || list.isEmpty()) {
                    return BizResult.ok("没有过期的到书保留记录", 0);
                }
                int count = 0;
                for (Reservation res : list) {
                    DaoProvider.reservationDao().updateStatus(res.getReserveId(),
                            BorrowRules.RES_EXPIRED, now);
                    AppContext.penaltyGateway()
                            .onReservationExpired(res.getReaderId(), res.getReserveId());
                    reorderQueue(res.getBookId(), res.getQueueNo(), now);
                    releaseHeldCopy(res.getBookId(), now);
                    count++;
                }
                return BizResult.ok("已处理 " + count + " 条过期保留记录", count);
            }
        });
    }

    /** 逾期扫描：把已过应还时间且未归还的借阅记录由 0 置为 2-逾期。 */
    public BizResult scanOverdue() {
        return inTransaction(new TxWork() {
            @Override
            public BizResult run() {
                Timestamp now = BorrowRules.now();
                List<Borrow> list = DaoProvider.borrowDao().findOverdue(now);
                if (list == null || list.isEmpty()) {
                    return BizResult.ok("没有新产生的逾期记录", 0);
                }
                int count = 0;
                for (Borrow b : list) {
                    DaoProvider.borrowDao().updateStatus(b.getBorrowId(),
                            BorrowRules.BORROW_OVERDUE);
                    // 逾期即按阶梯生成罚金并扣信用分（网关内部幂等，重复扫描不会重复扣）
                    int days = BorrowRules.overdueDays(b.getDueTime(), now);
                    if (days > 0) {
                        BigDecimal fine = AppContext.penaltyGateway()
                                .settleOverdue(b.getBorrowId(), b.getReaderId(), days);
                        if (fine != null) {
                            // 只写罚金金额，绝不改动归还时间——逾期记录仍然是「未归还」
                            DaoProvider.borrowDao().updatePenaltyAmount(b.getBorrowId(), fine);
                        }
                    }
                    count++;
                }
                return BizResult.ok("已标记 " + count + " 条逾期记录，并生成对应罚金", count);
            }
        });
    }

    // =====================================================================
    // 查询（只读，仍按组长规矩在 finally 中 close）
    // =====================================================================

    public List<Borrow> myLoans(int readerId, Integer status, int pageNo, int pageSize) {
        try {
            List<Borrow> list = DaoProvider.borrowDao()
                    .findByReaderId(readerId, status, pageNo, pageSize);
            return list == null ? Collections.<Borrow>emptyList() : list;
        } finally {
            DBUtil.close();
        }
    }

    public List<Reservation> myReservations(int readerId, Integer status) {
        try {
            List<Reservation> list = DaoProvider.reservationDao()
                    .findByReaderId(readerId, status);
            return list == null ? Collections.<Reservation>emptyList() : list;
        } finally {
            DBUtil.close();
        }
    }

    public Book bookById(int bookId) {
        try {
            return DaoProvider.bookDao().findById(bookId);
        } finally {
            DBUtil.close();
        }
    }

    public Reader readerById(int readerId) {
        try {
            return DaoProvider.readerDao().findById(readerId);
        } finally {
            DBUtil.close();
        }
    }

    /**
     * 按借书证号反查 reader_id，兼容 B 的登录态（Session 里只放 cardNo 的情况）。
     * 查不到返回 0，由 Servlet 判定为未登录。
     */
    public int resolveReaderId(String cardNo) {
        try {
            Reader r = DaoProvider.readerDao().findByCardNo(cardNo);
            return r == null ? 0 : r.getReaderId();
        } finally {
            DBUtil.close();
        }
    }

    public int countMyLoans(int readerId, Integer status) {
        try {
            return DaoProvider.borrowDao().countByReaderId(readerId, status);
        } finally {
            DBUtil.close();
        }
    }

    // =====================================================================
    // 私有：5 项校验拆分，保证调用顺序与任务书一致
    // =====================================================================

    /** 校验 1：可用额度 */
    private BizResult checkQuota(Reader reader) {
        int borrowing = DaoProvider.borrowDao().countBorrowing(reader.getReaderId());
        if (borrowing >= reader.getMaxBorrow()) {
            return BizResult.fail("INSUFFICIENT_QUOTA",
                    "可借额度已用完（在借 " + borrowing + " / 上限 "
                            + reader.getMaxBorrow() + " 册）");
        }
        return null;
    }

    /** 校验 2：信用档位（信用分 + 未缴罚金） */
    private BizResult checkCredit(Reader reader) {
        if (reader.getCreditScore() < BorrowRules.CREDIT_PASS_LINE) {
            return BizResult.fail("LOW_CREDIT",
                    "信用分低于 " + BorrowRules.CREDIT_PASS_LINE + "，暂停借阅权限");
        }
        BigDecimal unpaid = DaoProvider.penaltyDao().sumUnpaid(reader.getReaderId());
        if (unpaid != null && unpaid.compareTo(BigDecimal.ZERO) > 0) {
            return BizResult.fail("UNPAID_FINE",
                    "尚有未缴罚金 " + unpaid + " 元，请先缴清再借书");
        }
        return null;
    }

    /** 校验 3：停借状态 */
    private BizResult checkReaderStatus(Reader reader) {
        if (reader.getStatus() != BorrowRules.STATUS_NORMAL) {
            return BizResult.fail("READER_FROZEN", "账户已被冻结，暂停借阅");
        }
        return null;
    }

    /** 校验 4：可借数量 + 到书保留冲突 */
    private BizResult checkBookBorrowable(Book book, int readerId) {
        if (book == null) {
            return BizResult.fail("BOOK_NOT_FOUND", "图书不存在");
        }
        if (book.getStatus() != BorrowRules.STATUS_NORMAL) {
            return BizResult.fail("BOOK_OFF_SHELF", "图书已下架，不能借阅");
        }
        if (book.getAvailableCount() <= 0) {
            return BizResult.fail("NO_STOCK", "该书当前无可借册数，可先预约排队");
        }
        // 到书保留：若已有「已通知可取」的预约且不是本人，普通借书一律拦截
        List<Reservation> holds = DaoProvider.reservationDao()
                .findByBookId(book.getBookId(), BorrowRules.RES_NOTIFIED);
        if (holds != null && !holds.isEmpty()) {
            Reservation first = holds.get(0);
            if (first.getReaderId() != readerId) {
                return BizResult.fail("BOOK_RESERVED",
                        "该书正为预约读者保留（队列 " + first.getQueueNo()
                                + " 号），暂不可借，请先预约排队");
            }
        }
        return null;
    }

    /** 校验 5：同一本书未还不可重复借 */
    private BizResult checkNotAlreadyBorrowed(int readerId, int bookId) {
        Borrow unreturned = DaoProvider.borrowDao().findUnreturned(readerId, bookId);
        if (unreturned != null) {
            return BizResult.fail("DUPLICATE_BORROW", "你已借过该书且尚未归还，不能重复借阅");
        }
        return null;
    }

    // =====================================================================
    // 私有：队列与落库辅助
    // =====================================================================

    private Borrow newBorrow(int readerId, int bookId, Timestamp now, String operator) {
        Borrow b = new Borrow();
        b.setReaderId(readerId);
        b.setBookId(bookId);
        b.setBorrowTime(now);
        b.setDueTime(BorrowRules.plusDays(now, BorrowRules.LOAN_DAYS));
        b.setRenewCount(0);
        b.setStatus(BorrowRules.BORROW_OUT);
        b.setPenaltyAmount(BigDecimal.ZERO);
        b.setPenaltyPaid(BorrowRules.PENALTY_UNPAID);
        b.setRemark(operator == null ? "READER" : operator);
        return b;
    }

    /** 通知队列队首：置 1-已通知可取，并写入保留截止时间。 */
    /**
     * 释放一册「到书保留」：优先转给队列下一位，没有排队者才回补可借数。
     *
     * <p>与 {@code returnBook} 的保留逻辑配套：还书时若有排队者不回补可借数，
     * 因此取消预约或保留过期时必须在这里释放，避免册数永久少一册。</p>
     *
     * @param bookId 图书主键
     * @param now    当前时间
     * @return true 表示已转给下一位排队者，false 表示已回补可借数
     */
    private boolean releaseHeldCopy(int bookId, Timestamp now) {
        boolean notified = notifyNextInQueue(bookId, now);
        if (!notified) {
            DaoProvider.bookDao().updateAvailableCount(bookId, +1);
        }
        return notified;
    }

    private boolean notifyNextInQueue(int bookId, Timestamp now) {
        List<Reservation> waiting = DaoProvider.reservationDao()
                .findByBookId(bookId, BorrowRules.RES_WAITING);
        if (waiting == null || waiting.isEmpty()) {
            return false;
        }
        Reservation first = waiting.get(0);
        DaoProvider.reservationDao().updateStatus(first.getReserveId(),
                BorrowRules.RES_NOTIFIED, null);
        DaoProvider.reservationDao().updateNotify(first.getReserveId(), now,
                BorrowRules.plusDays(now, BorrowRules.HOLD_DAYS));
        return true;
    }

    /** 队列重排：移除 queueNo 后，后续排队者序号依次 -1。 */
    private void reorderQueue(int bookId, int removedQueueNo, Timestamp now) {
        List<Reservation> all = DaoProvider.reservationDao().findByBookId(bookId, null);
        if (all == null || all.isEmpty()) {
            return;
        }
        for (Reservation r : all) {
            if (r.getQueueNo() > removedQueueNo
                    && (r.getStatus() == BorrowRules.RES_WAITING
                        || r.getStatus() == BorrowRules.RES_NOTIFIED)) {
                DaoProvider.reservationDao()
                        .updateQueueNo(r.getReserveId(), r.getQueueNo() - 1);
            }
        }
    }
}
