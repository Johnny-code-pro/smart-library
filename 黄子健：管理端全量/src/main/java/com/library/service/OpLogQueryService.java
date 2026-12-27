package com.library.service;

import com.library.entity.OpLog;

import java.util.List;

/**
 * 管理端操作日志查询业务接口（模块 D）。
 *
 * <p>只读查询，不加事务；DAO 的 findPage 会联表回填 adminName，
 * 页面可直接写 ${log.adminName}。</p>
 */
public interface OpLogQueryService {

    /**
     * 分页查询操作日志。
     *
     * @param adminId  按操作管理员过滤，null 表示不限
     * @param opType   按操作类型过滤，null 或空表示不限
     * @param pageNo   页码，从 1 开始
     * @param pageSize 每页条数，非法值自动兜底
     * @return 日志列表，无数据返回空集合
     */
    List<OpLog> findPage(Integer adminId, String opType, int pageNo, int pageSize);

    /**
     * 统计符合条件的日志条数。
     *
     * @param adminId 按操作管理员过滤，null 表示不限
     * @param opType  按操作类型过滤，null 表示不限
     * @return 总条数
     */
    int count(Integer adminId, String opType);

    /**
     * 操作类型下拉框数据，与各模块写日志时用的 op_type 保持一致。
     *
     * @return 操作类型编码列表（按业务分组顺序）
     */
    List<String> opTypeOptions();
}
