package com.library.dao;

import com.library.entity.Penalty;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.util.List;

/**
 * 罚金数据访问接口，对应表 penalty。
 * 类型：1-逾期 2-污损 3-丢失；缴费状态：0-未缴 1-已缴。
 */
public interface PenaltyDao {

    /** 按主键查询罚金记录（含读者姓名回填），查不到返回 null。 */
    Penalty findById(int penaltyId);

    /** 查询某读者的罚金记录，paidStatus 可为 null 表示不限。 */
    List<Penalty> findByReaderId(int readerId, Integer paidStatus);

    /** 查询某条借阅记录产生的罚金。 */
    List<Penalty> findByBorrowId(int borrowId);

    /**
     * 分页查询罚金记录。
     *
     * @param readerId   读者过滤，可为 null 表示不限
     * @param paidStatus 缴费状态过滤，可为 null 表示不限
     * @param pageNo     页码，从 1 开始
     * @param pageSize   每页条数
     */
    List<Penalty> findPage(Integer readerId, Integer paidStatus, int pageNo, int pageSize);

    /** 统计罚金记录总数，条件与 findPage 保持一致。 */
    int count(Integer readerId, Integer paidStatus);

    /** 汇总某读者未缴罚金总额，无记录返回 0.00。 */
    BigDecimal sumUnpaid(int readerId);

    /** 汇总某读者已缴罚金总额，无记录返回 0.00。 */
    BigDecimal sumPaid(int readerId);

    /** 新增罚金记录，成功返回影响行数，并把自增主键回填到 penalty.penaltyId。 */
    int insert(Penalty penalty);

    /** 单笔缴费：置为已缴并写入缴费时间。 */
    int updatePaid(int penaltyId, Timestamp paidTime);

    /** 按借阅记录批量缴费：把该借阅名下所有未缴罚金置为已缴。 */
    int updatePaidByBorrowId(int borrowId, Timestamp paidTime);

    /** 按主键物理删除罚金记录。 */
    int delete(int penaltyId);
}
