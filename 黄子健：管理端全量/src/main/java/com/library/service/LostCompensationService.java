package com.library.service;

import com.library.dao.BookDao;
import com.library.dao.BorrowDao;
import com.library.dao.CreditLogDao;
import com.library.dao.OpLogDao;
import com.library.dao.PenaltyDao;
import com.library.dao.ReaderDao;
import com.library.dao.impl.BookDaoImpl;
import com.library.dao.impl.BorrowDaoImpl;
import com.library.dao.impl.CreditLogDaoImpl;
import com.library.dao.impl.OpLogDaoImpl;
import com.library.dao.impl.PenaltyDaoImpl;
import com.library.dao.impl.ReaderDaoImpl;
import com.library.entity.Book;
import com.library.entity.Borrow;
import com.library.entity.CreditLog;
import com.library.entity.OpLog;
import com.library.entity.Penalty;
import com.library.entity.Reader;
import com.library.util.DBUtil;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.SQLException;
import java.sql.Timestamp;

/**
 * 图书遗失赔偿（A07）：读者把在借图书弄丢了，柜台登记后一次性完成四件事。
 *
 * <ol>
 *   <li>生成罚金：{@code penalty} 写一条 {@code penalty_type = 3}（丢失）的未缴记录，
 *       金额 = 图书定价 × 赔偿倍数（默认 1 倍，即按原价赔）；</li>
 *   <li>关闭借阅：{@code borrow} 写归还时间、置 1-已还、回填罚金金额，读者额度随之释放；</li>
 *   <li>扣减库存：该书总册数与可借册数各减 1（丢失的这册不可能再回到架上）；</li>
 *   <li>扣信用分：写 {@code credit_log}（类型 5-管理员调整）-5 分，并落 {@code op_log} 审计。</li>
 * </ol>
 *
 * <p>四个动作必须是原子的：任何一步失败整笔回滚，避免出现「书没了、罚款没记」
 * 或「罚款记了、借阅记录还挂着」的脏数据。因此本类全程只用一个
 * {@link DBUtil} 事务，异常时 rollback 并把中文原因包成 {@link BizResult} 返回，
 * 不抛异常（与 {@link BorrowService} 的口径一致）。</p>
 *
 * <p>幂等：同一个借阅记录只能登记一次遗失，(borrow_id, penalty_type) 上有唯一索引，
 * 重复提交会被这里的前置校验和数据库唯一键双重挡住。</p>
 */
public class LostCompensationService {

    /** 罚金类型：3-丢失 */
    public static final int PENALTY_TYPE_LOST = 3;

    /** 信用变动类型：5-管理员调整 */
    public static final int CHANGE_ADMIN = 5;

    /** 遗失扣分，与逾期同为 -5，具体数值集中在这里便于调整 */
    public static final int CREDIT_CHANGE_LOST = -5;

    /** 赔偿倍数上限，防止手滑输入 100 倍把读者罚穿 */
    private static final BigDecimal MAX_MULTIPLIER = new BigDecimal("10");

    /** 单笔赔偿金额上限（元），与罚金表 DECIMAL(10,2) 及业务常识相符 */
    private static final BigDecimal MAX_AMOUNT = new BigDecimal("99999.99");

    /** 图书定价缺失时的兜底赔偿金额（元） */
    private static final BigDecimal DEFAULT_PRICE = new BigDecimal("30.00");

    /** 备注列宽 penalty.remark / credit_log.reason 均为 200 */
    private static final int MAX_REMARK_LENGTH = 200;

    /** op_log.op_desc 列宽 */
    private static final int MAX_DESC_LENGTH = 500;

    private final BorrowDao borrowDao = new BorrowDaoImpl();
    private final BookDao bookDao = new BookDaoImpl();
    private final ReaderDao readerDao = new ReaderDaoImpl();
    private final PenaltyDao penaltyDao = new PenaltyDaoImpl();
    private final CreditLogDao creditLogDao = new CreditLogDaoImpl();
    private final OpLogDao opLogDao = new OpLogDaoImpl();

    /**
     * 按图书定价推算建议赔偿金额，供柜台页面回填输入框。
     *
     * @param book 图书，可为 null
     * @return 定价（保留两位小数），定价缺失或非法时返回 {@link #DEFAULT_PRICE}
     */
    public BigDecimal suggestAmount(Book book) {
        if (book == null || book.getPrice() == null || book.getPrice().compareTo(BigDecimal.ZERO) <= 0) {
            return DEFAULT_PRICE;
        }
        return book.getPrice().setScale(2, RoundingMode.HALF_UP);
    }

    /**
     * 登记图书遗失并生成赔偿罚金。
     *
     * @param borrowId    借阅记录主键，必须存在且未归还
     * @param amount      赔偿金额（元）；为空或非正数时按图书定价自动计算
     * @param remark      备注（如「书页撕毁」「无法找回」），可为空
     * @param operatorId  操作管理员ID，可为 null
     * @param ip          操作来源IP
     * @return 成功时 data 为生成的 {@link Penalty}，失败时 message 给出中文原因
     */
    public BizResult registerLost(int borrowId, BigDecimal amount, String remark,
                                  Integer operatorId, String ip) {
        if (borrowId <= 0) {
            return BizResult.fail("BAD_BORROW", "请选择要登记遗失的借阅记录");
        }
        if (amount != null && amount.compareTo(BigDecimal.ZERO) < 0) {
            return BizResult.fail("BAD_AMOUNT", "赔偿金额不能为负数");
        }
        if (amount != null && amount.compareTo(MAX_AMOUNT) > 0) {
            return BizResult.fail("BAD_AMOUNT", "赔偿金额不能超过 " + MAX_AMOUNT + " 元");
        }

        try {
            DBUtil.beginTransaction();

            Borrow borrow = borrowDao.findById(borrowId);
            if (borrow == null) {
                throw new IllegalStateException("借阅记录不存在，ID=" + borrowId);
            }
            if (borrow.getStatus() == 1) {
                throw new IllegalStateException("该借阅已归还，不能登记遗失");
            }
            if (!penaltyDao.findByBorrowId(borrowId).isEmpty()) {
                // 逾期罚金允许存在，但丢失罚金只能一条，否则重复点击会重复罚款
                for (Penalty old : penaltyDao.findByBorrowId(borrowId)) {
                    if (old.getPenaltyType() == PENALTY_TYPE_LOST) {
                        throw new IllegalStateException("该借阅已登记过遗失赔偿，请勿重复操作");
                    }
                }
            }

            Book book = bookDao.findById(borrow.getBookId());
            if (book == null) {
                throw new IllegalStateException("借阅对应的图书已被删除，无法登记遗失");
            }
            String bookTitle = book.getTitle();

            BigDecimal finalAmount = resolveAmount(amount, book);
            Timestamp now = new Timestamp(System.currentTimeMillis());

            Penalty penalty = new Penalty();
            penalty.setReaderId(borrow.getReaderId());
            penalty.setBorrowId(Integer.valueOf(borrowId));
            penalty.setPenaltyType(PENALTY_TYPE_LOST);
            penalty.setOverdueDays(0);
            // 丢失赔偿不按天计费，daily_rate 留 0，金额全部落在 amount
            penalty.setDailyRate(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
            penalty.setAmount(finalAmount);
            penalty.setPaidStatus(0);
            penalty.setRemark(truncate(buildRemark(bookTitle, borrowId, remark), MAX_REMARK_LENGTH));
            penalty.setCreateTime(now);
            penaltyDao.insert(penalty);
            if (penalty.getPenaltyId() <= 0) {
                throw new IllegalStateException("赔偿罚金写入失败");
            }

            // 关闭借阅：把逾期罚金与本笔丢失赔偿合并成该记录的应付总额，保持 borrow 表汇总口径一致
            BigDecimal total = finalAmount;
            for (Penalty old : penaltyDao.findByBorrowId(borrowId)) {
                if (old.getPenaltyType() != PENALTY_TYPE_LOST && old.getAmount() != null) {
                    total = total.add(old.getAmount());
                }
            }
            borrowDao.updateReturn(borrowId, now, 1, total.setScale(2, RoundingMode.HALF_UP));

            // 扣库存：这本书少了一册，且是读者手上那册（本就不在可借数里），
            // 所以只要把总册数减 1，BookDao.update 会按差额联动重算可借数，不会出现负数
            Book update = copyOf(book);
            update.setTotalCount(Math.max(0, book.getTotalCount() - 1));
            update.setUpdateTime(now);
            bookDao.update(update);

            applyCreditChange(borrow.getReaderId(), borrowId,
                    "遗失《" + bookTitle + "》未归还，信用分 " + CREDIT_CHANGE_LOST, operatorId, now);

            writeLog(operatorId, "BOOK_LOST_COMPENSATE",
                    "遗失赔偿登记：《" + bookTitle + "》借阅记录 ID=" + borrowId
                            + "，读者 ID=" + borrow.getReaderId()
                            + "，赔偿 " + finalAmount.setScale(2, RoundingMode.HALF_UP) + " 元（未缴）"
                            + "；总册数 " + book.getTotalCount() + " → " + update.getTotalCount()
                            + "，信用分 " + CREDIT_CHANGE_LOST
                            + (isBlank(remark) ? "" : "；原因：" + remark.trim()),
                    ip, now);

            DBUtil.commit();
            return BizResult.ok("已登记遗失：《" + bookTitle + "》，生成赔偿罚金 "
                    + finalAmount.setScale(2, RoundingMode.HALF_UP) + " 元（待缴纳）", penalty);
        } catch (SQLException e) {
            DBUtil.rollback();
            return BizResult.fail("DB_ERROR", "遗失赔偿登记失败：" + e.getMessage());
        } catch (IllegalStateException e) {
            DBUtil.rollback();
            return BizResult.fail("LOST_REJECTED", e.getMessage());
        } finally {
            DBUtil.close();
        }
    }

    /**
     * 计算最终赔偿金额：显式填写优先，否则按定价，最后夹到上限。
     *
     * @param amount 柜台填写的金额，可为 null 或 0
     * @param book   图书
     * @return 两位小数的赔偿金额
     */
    private BigDecimal resolveAmount(BigDecimal amount, Book book) {
        BigDecimal value = amount;
        if (value == null || value.compareTo(BigDecimal.ZERO) == 0) {
            value = suggestAmount(book);
        }
        value = value.setScale(2, RoundingMode.HALF_UP);
        BigDecimal ceiling = suggestAmount(book).multiply(MAX_MULTIPLIER);
        if (value.compareTo(ceiling) > 0) {
            value = ceiling.setScale(2, RoundingMode.HALF_UP);
        }
        return value.min(MAX_AMOUNT);
    }

    /**
     * 写信用分流水：读当前分 → 夹到 0~100 → 更新 reader → 记 credit_log。
     *
     * @param readerId   读者ID
     * @param borrowId   借阅记录ID，作为 credit_log.ref_id
     * @param reason     变动原因
     * @param operatorId 操作管理员ID
     * @param now        发生时间
     */
    private void applyCreditChange(int readerId, int borrowId, String reason,
                                   Integer operatorId, Timestamp now) {
        Reader reader = readerDao.findById(readerId);
        if (reader == null) {
            throw new IllegalStateException("读者不存在，readerId=" + readerId);
        }
        int before = reader.getCreditScore();
        int after = Math.max(0, Math.min(100, before + CREDIT_CHANGE_LOST));
        int delta = after - before;
        if (delta != 0) {
            readerDao.updateCreditScore(readerId, after);
        }

        CreditLog log = new CreditLog();
        log.setReaderId(readerId);
        log.setChangeScore(delta);
        log.setBeforeScore(before);
        log.setAfterScore(after);
        log.setChangeType(CHANGE_ADMIN);
        log.setReason(truncate(reason, MAX_REMARK_LENGTH));
        log.setRefId(Integer.valueOf(borrowId));
        log.setOperatorId(operatorId);
        log.setCreateTime(now);
        creditLogDao.insert(log);
    }

    /**
     * 复制一份可整行更新的图书对象，避免改动原实体影响后续日志里的「变更前」数据。
     *
     * @param book 原图书记录
     * @return 新对象
     */
    private Book copyOf(Book book) {
        Book b = new Book();
        b.setBookId(book.getBookId());
        b.setIsbn(book.getIsbn());
        b.setTitle(book.getTitle());
        b.setAuthor(book.getAuthor());
        b.setPublisher(book.getPublisher());
        b.setPublishDate(book.getPublishDate());
        b.setCategoryName(book.getCategoryName());
        b.setPrice(book.getPrice());
        b.setLocation(book.getLocation());
        b.setTotalCount(book.getTotalCount());
        b.setAvailableCount(book.getAvailableCount());
        b.setCoverPath(book.getCoverPath());
        b.setSummary(book.getSummary());
        b.setStatus(book.getStatus());
        b.setCreateTime(book.getCreateTime());
        return b;
    }

    /**
     * 拼罚金备注：书名 + 借阅ID + 柜台填写的原因。
     *
     * @param title    书名
     * @param borrowId 借阅记录ID
     * @param remark   柜台备注，可为空
     * @return 备注文本
     */
    private String buildRemark(String title, int borrowId, String remark) {
        StringBuilder sb = new StringBuilder();
        sb.append("遗失《").append(title).append("》，借阅ID=").append(borrowId);
        if (!isBlank(remark)) {
            sb.append("；").append(remark.trim());
        }
        return sb.toString();
    }

    /**
     * 写管理员操作日志。
     *
     * @param operatorId 管理员ID，可为 null
     * @param opType     操作类型
     * @param opDesc     操作描述，按列宽截断
     * @param ip         来源IP
     * @param now        发生时间
     */
    private void writeLog(Integer operatorId, String opType, String opDesc, String ip, Timestamp now) {
        OpLog log = new OpLog();
        log.setAdminId(operatorId);
        log.setOpType(opType);
        log.setOpDesc(truncate(opDesc, MAX_DESC_LENGTH));
        log.setIp(ip == null ? "" : ip);
        log.setCreateTime(now);
        opLogDao.insert(log);
    }

    private static boolean isBlank(String text) {
        return text == null || text.trim().length() == 0;
    }

    private static String truncate(String text, int max) {
        if (text == null) {
            return "";
        }
        return text.length() <= max ? text : text.substring(0, max);
    }
}
