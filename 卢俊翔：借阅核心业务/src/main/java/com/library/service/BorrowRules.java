package com.library.service;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.util.Calendar;
import java.util.Date;

/**
 * 借阅业务规则常量与纯计算工具。
 *
 * <p>口径来源：组长《胡子墨：数据层 + 公共底座/db/ER.md》第 5 节、
 * 《成员上手手册》与课程设计任务书。组内确认后只需改本类，业务代码不动。</p>
 *
 * <p>本类不含任何数据库访问，Service 与 Servlet 均可直接调用。</p>
 */
public final class BorrowRules {

    private BorrowRules() {
    }

    // ---------------- 借期 / 续借 / 保留期 ----------------

    /** 借期 30 天 */
    public static final int LOAN_DAYS = 30;
    /** 续借一次可延长 15 天 */
    public static final int RENEW_DAYS = 15;
    /** 最多续借次数 */
    public static final int MAX_RENEW_COUNT = 1;
    /** 预约到书后为队首保留的天数 */
    public static final int HOLD_DAYS = 2;

    // ---------------- 信用 / 罚金 ----------------

    /** 信用分及格线：低于 60 由管理员冻结（reader.status = 0） */
    public static final int CREDIT_PASS_LINE = 60;
    /** 单笔罚金上限 50.00 元 */
    public static final BigDecimal FINE_CAP = new BigDecimal("50.00");

    // ---------------- 状态码（与 ER.md 状态机一致） ----------------

    /** borrow.status：0 借出 */
    public static final int BORROW_OUT = 0;
    /** borrow.status：1 已还 */
    public static final int BORROW_RETURNED = 1;
    /** borrow.status：2 逾期（未归还且已过应还时间，由逾期扫描置位） */
    public static final int BORROW_OVERDUE = 2;

    /** reservation.status：0 排队中 */
    public static final int RES_WAITING = 0;
    /** reservation.status：1 已通知可取 */
    public static final int RES_NOTIFIED = 1;
    /** reservation.status：2 已取书 */
    public static final int RES_TAKEN = 2;
    /** reservation.status：3 已取消 */
    public static final int RES_CANCELLED = 3;
    /** reservation.status：4 已过期（到书未取） */
    public static final int RES_EXPIRED = 4;

    /** reader.status / book.status：1 正常、启用、上架 */
    public static final int STATUS_NORMAL = 1;
    /** reader.status：0 冻结 */
    public static final int STATUS_FROZEN = 0;

    /** borrow.penalty_paid：0 未缴 */
    public static final int PENALTY_UNPAID = 0;
    /** borrow.penalty_paid：1 已缴 */
    public static final int PENALTY_PAID = 1;

    // ---------------- 计算工具 ----------------

    /**
     * 逾期阶梯单价（ER.md 第 5 节，按结清时总逾期天数一次性套档）：
     * 1-7 天 0.10，8-30 天 0.20，31 天以上 0.50。
     */
    public static BigDecimal dailyRate(int overdueDays) {
        if (overdueDays <= 7) {
            return new BigDecimal("0.10");
        }
        if (overdueDays <= 30) {
            return new BigDecimal("0.20");
        }
        return new BigDecimal("0.50");
    }

    /** 计算罚金金额，含单笔 50 元上限；未逾期返回 0。 */
    public static BigDecimal calcFine(int overdueDays) {
        if (overdueDays <= 0) {
            return BigDecimal.ZERO;
        }
        BigDecimal amount = dailyRate(overdueDays).multiply(new BigDecimal(overdueDays));
        return amount.min(FINE_CAP).setScale(2, BigDecimal.ROUND_HALF_UP);
    }

    /** 在给定时间上加天数，返回 Timestamp（用于 due_time / expire_time）。 */
    public static Timestamp plusDays(Date base, int days) {
        Calendar c = Calendar.getInstance();
        c.setTime(base);
        c.add(Calendar.DAY_OF_MONTH, days);
        return new Timestamp(c.getTimeInMillis());
    }

    /** 当前时间 Timestamp。 */
    public static Timestamp now() {
        return new Timestamp(System.currentTimeMillis());
    }

    /**
     * 逾期天数：不足 1 天按 1 天计；未到期返回 0。
     */
    public static int overdueDays(Timestamp dueTime, Timestamp now) {
        if (dueTime == null || now == null || !now.after(dueTime)) {
            return 0;
        }
        long diff = now.getTime() - dueTime.getTime();
        long fullDays = diff / 86400000L;
        return (int) (diff % 86400000L == 0 ? fullDays : fullDays + 1);
    }
}
