package com.library.service;

import com.library.dao.ReservationDao;
import com.library.dao.impl.ReservationDaoImpl;
import com.library.entity.Reservation;
import com.library.util.DBUtil;

import java.sql.SQLException;
import java.sql.Timestamp;

/**
 * 预约队列管理（A08）的服务实现。
 *
 * <p>只补「管理端需要、读者端没有」的三个动作，其余（预约、取消、取书、过期扫描）
 * 一律复用借阅模块 {@link BorrowService} 的既有方法，避免两套规则打架：</p>
 * <ul>
 *   <li>通知到书：等待(0) → 到书保留(1)，写 notify_time 与 expire_time（保留 2 天）</li>
 *   <li>强制过期：把 expire_time 置为当前时间后交给 {@link BorrowService#scanExpiredHolds()}
 *       统一处理（扣信用分、队列重排、释放保留副本），保证数量守恒</li>
 *   <li>取消：调用 {@link BorrowService#cancelReservation(int, int)}，
 *       传入该预约自己的读者 ID，从而通过「只能取消自己的」校验并复用释放逻辑</li>
 * </ul>
 */
public class ReservationQueueService {

    /** 到书保留天数，与借阅模块 BorrowRules.HOLD_DAYS 一致 */
    private static final int HOLD_DAYS = 2;

    private final ReservationDao reservationDao = new ReservationDaoImpl();
    private final BorrowService borrowService = new BorrowService();

    /**
     * 把等待中的预约标记为「已到书」，并写入保留截止时间。
     *
     * @param reserveId 预约主键
     * @param operator  操作说明，写入 remark
     * @return 处理结果
     */
    public BizResult notifyReady(int reserveId, String operator) {
        Reservation res = reservationDao.findById(reserveId);
        if (res == null) {
            return BizResult.fail("RES_NOT_FOUND", "预约记录不存在");
        }
        if (res.getStatus() == 1) {
            return BizResult.fail("RES_ALREADY_NOTIFIED", "该预约已是「到书待取」状态");
        }
        if (res.getStatus() != 0) {
            return BizResult.fail("RES_INVALID", "只有排队中的预约才能标记到书");
        }
        Timestamp now = new Timestamp(System.currentTimeMillis());
        Timestamp expire = new Timestamp(now.getTime() + HOLD_DAYS * 24L * 60L * 60L * 1000L);
        try {
            DBUtil.beginTransaction();
            reservationDao.updateStatus(reserveId, 1, null);
            reservationDao.updateNotify(reserveId, now, expire);
            DBUtil.commit();
            return BizResult.ok("已通知读者取书，保留至 "
                    + expire.toString().substring(0, 16) + "（" + operator + "）");
        } catch (SQLException e) {
            DBUtil.rollback();
            return BizResult.fail("DB_ERROR", "标记到书失败：" + e.getMessage());
        } catch (RuntimeException e) {
            DBUtil.rollback();
            throw e;
        } finally {
            DBUtil.close();
        }
    }

    /**
     * 强制过期：先让保留时间到期，再交给统一扫描处理。
     *
     * @param reserveId 预约主键
     * @return 处理结果
     */
    public BizResult expireNow(int reserveId) {
        Reservation res = reservationDao.findById(reserveId);
        if (res == null) {
            return BizResult.fail("RES_NOT_FOUND", "预约记录不存在");
        }
        if (res.getStatus() != 0 && res.getStatus() != 1) {
            return BizResult.fail("RES_INVALID", "该预约已结束，无需置为过期");
        }
        Timestamp now = new Timestamp(System.currentTimeMillis());
        try {
            reservationDao.updateNotify(reserveId,
                    res.getNotifyTime() == null ? now : res.getNotifyTime(), now);
        } finally {
            DBUtil.close();
        }
        return borrowService.scanExpiredHolds();
    }

    /**
     * 管理端取消预约（复用读者端取消逻辑，跳过归属校验）。
     *
     * @param reserveId 预约主键
     * @return 处理结果
     */
    public BizResult cancelByAdmin(int reserveId) {
        Reservation res = reservationDao.findById(reserveId);
        if (res == null) {
            return BizResult.fail("RES_NOT_FOUND", "预约记录不存在");
        }
        return borrowService.cancelReservation(reserveId, res.getReaderId());
    }

    /**
     * 柜台兑现预约（读者到馆取书），走借阅模块的保留取书逻辑。
     *
     * @param reserveId 预约主键
     * @return 处理结果
     */
    public BizResult takeByAdmin(int reserveId) {
        Reservation res = reservationDao.findById(reserveId);
        if (res == null) {
            return BizResult.fail("RES_NOT_FOUND", "预约记录不存在");
        }
        if (res.getStatus() != 1) {
            return BizResult.fail("RES_NOT_READY", "该预约不在「到书待取」状态，无法办理取书");
        }
        return borrowService.borrowByReservation(res.getReaderId(), reserveId, "ADMIN");
    }
}