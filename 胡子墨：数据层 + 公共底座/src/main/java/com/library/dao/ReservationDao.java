package com.library.dao;

import com.library.entity.Reservation;

import java.sql.Timestamp;
import java.util.List;

/**
 * 预约记录数据访问接口，对应表 reservation。
 * 状态：0-排队中 1-已通知可取 2-已取书 3-已取消 4-已过期。
 */
public interface ReservationDao {

    /** 按主键查询预约记录（含读者姓名、书名回填），查不到返回 null。 */
    Reservation findById(int reserveId);

    /**
     * 分页查询预约记录。
     *
     * @param readerId 读者过滤，可为 null 表示不限
     * @param status   状态过滤，可为 null 表示不限
     * @param pageNo   页码，从 1 开始
     * @param pageSize 每页条数
     */
    List<Reservation> findPage(Integer readerId, Integer status, int pageNo, int pageSize);

    /** 统计预约记录总数，条件与 findPage 保持一致。 */
    int count(Integer readerId, Integer status);

    /** 查询某读者的全部预约记录，status 可为 null 表示不限。 */
    List<Reservation> findByReaderId(int readerId, Integer status);

    /** 查询某本书的预约队列，按 queue_no 升序。 */
    List<Reservation> findByBookId(int bookId, Integer status);

    /** 查询某读者对某本书仍在有效期内的预约（status in 0,1），无则返回 null。 */
    Reservation findActive(int readerId, int bookId);

    /** 统计某本书当前排队人数（status = 0）。 */
    int countWaiting(int bookId);

    /** 取某本书当前最大排队序号，队列为空返回 0。 */
    int maxQueueNo(int bookId);

    /** 新增预约记录，成功返回影响行数，并把自增主键回填到 reservation.reserveId。 */
    int insert(Reservation reservation);

    /** 变更预约状态，cancelTime 仅在取消/过期时传值，可传 null。 */
    int updateStatus(int reserveId, int status, Timestamp cancelTime);

    /** 到书通知：写入通知时间与保留截止时间。 */
    int updateNotify(int reserveId, Timestamp notifyTime, Timestamp expireTime);

    /** 调整排队序号。 */
    int updateQueueNo(int reserveId, int queueNo);

    /** 查询已超过保留截止时间仍处于 1-已通知可取 的记录，供过期扫描使用。 */
    List<Reservation> findExpired(Timestamp now);

    /** 按主键物理删除预约记录。 */
    int delete(int reserveId);
}
