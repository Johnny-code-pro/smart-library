package com.library.dao;

import com.library.entity.CreditLog;

import java.util.List;

/**
 * 信用分流水数据访问接口，对应表 credit_log。
 * 流水只增不改不删，因此不提供 update / delete。
 */
public interface CreditLogDao {

    /** 按主键查询流水，查不到返回 null。 */
    CreditLog findById(int logId);

    /** 分页查询某读者的信用分流水，按发生时间倒序。 */
    List<CreditLog> findByReaderId(int readerId, int pageNo, int pageSize);

    /** 统计某读者的流水条数。 */
    int countByReaderId(int readerId);

    /**
     * 后台分页查询流水。
     *
     * @param readerId   读者过滤，可为 null 表示不限
     * @param changeType 变动类型过滤，可为 null 表示不限
     * @param pageNo     页码，从 1 开始
     * @param pageSize   每页条数
     */
    List<CreditLog> findPage(Integer readerId, Integer changeType, int pageNo, int pageSize);

    /** 统计流水总数，条件与 findPage 保持一致。 */
    int count(Integer readerId, Integer changeType);

    /** 新增流水，成功返回影响行数，并把自增主键回填到 creditLog.logId。 */
    int insert(CreditLog creditLog);
}
