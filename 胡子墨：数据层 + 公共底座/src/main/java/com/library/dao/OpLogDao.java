package com.library.dao;

import com.library.entity.OpLog;

import java.sql.Timestamp;
import java.util.List;

/**
 * 管理员操作日志数据访问接口，对应表 op_log。
 * 日志只增不删业务数据，只允许按时间清理历史。
 */
public interface OpLogDao {

    /** 按主键查询日志，查不到返回 null。 */
    OpLog findById(int logId);

    /**
     * 分页查询操作日志（含管理员姓名回填）。
     *
     * @param adminId 管理员过滤，可为 null 表示不限
     * @param opType  操作类型精确匹配，可为 null 表示不限
     * @param pageNo  页码，从 1 开始
     * @param pageSize 每页条数
     */
    List<OpLog> findPage(Integer adminId, String opType, int pageNo, int pageSize);

    /** 统计日志总数，条件与 findPage 保持一致。 */
    int count(Integer adminId, String opType);

    /** 新增日志，成功返回影响行数，并把自增主键回填到 opLog.logId。 */
    int insert(OpLog opLog);

    /** 清理指定时间之前的日志，返回删除行数。 */
    int deleteBefore(Timestamp time);
}
