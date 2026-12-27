package com.library.dao;

import com.library.entity.Borrow;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.util.List;

/**
 * 借阅记录数据访问接口，对应表 borrow。
 * 分页统一约定：pageNo 从 1 开始，pageSize 为每页条数。
 */
public interface BorrowDao {

    /** 按主键查询借阅记录（含读者姓名、书名回填），查不到返回 null。 */
    Borrow findById(int borrowId);

    /**
     * 后台分页查询借阅记录。
     *
     * @param readerId 读者过滤，可为 null 表示不限
     * @param status   状态过滤：0-借出 1-已还 2-逾期，可为 null 表示不限
     * @param keyword  关键字，匹配书名、借书证号或读者姓名，可为 null
     * @param pageNo   页码，从 1 开始
     * @param pageSize 每页条数
     */
    List<Borrow> findPage(Integer readerId, Integer status, String keyword, int pageNo, int pageSize);

    /** 统计借阅记录总数，条件与 findPage 保持一致。 */
    int count(Integer readerId, Integer status, String keyword);

    /** 读者端分页查询自己的借阅记录。 */
    List<Borrow> findByReaderId(int readerId, Integer status, int pageNo, int pageSize);

    /** 统计某读者的借阅记录总数，status 可为 null 表示不限。 */
    int countByReaderId(int readerId, Integer status);

    /** 查询某读者对某本书当前未归还的记录（status in 0,2），用于防重复借书，无则返回 null。 */
    Borrow findUnreturned(int readerId, int bookId);

    /** 统计某读者当前在借册数（status in 0,2）。 */
    int countBorrowing(int readerId);

    /** 查询全部已过应还时间但未归还的记录，供逾期扫描与罚金结算使用。 */
    List<Borrow> findOverdue(Timestamp now);

    /** 新增借阅记录，成功返回影响行数，并把自增主键回填到 borrow.borrowId。 */
    int insert(Borrow borrow);

    /** 归还：写入归还时间、状态、罚金金额。 */
    int updateReturn(int borrowId, Timestamp returnTime, int status, BigDecimal penaltyAmount);

    /** 续借：更新应还时间与已续借次数。 */
    int updateRenew(int borrowId, Timestamp dueTime, int renewCount);

    /** 仅更新状态，用于逾期扫描把 0 改成 2。 */
    int updateStatus(int borrowId, int status);

    /** 更新罚金缴纳标记：0-未缴 1-已缴。 */
    int updatePenaltyPaid(int borrowId, int penaltyPaid);

    /**
     * 仅更新本条借阅的罚金金额，不动归还时间与状态。
     * 逾期扫描生成罚金时使用，避免把「未归还」的记录写上归还时间。
     *
     * @param borrowId      借阅记录主键
     * @param penaltyAmount 罚金金额
     * @return 影响行数；默认实现返回 0，保证已有实现类不因此编译失败
     */
    default int updatePenaltyAmount(int borrowId, java.math.BigDecimal penaltyAmount) {
        return 0;
    }

    /** 按主键物理删除借阅记录。 */
    int delete(int borrowId);
}
