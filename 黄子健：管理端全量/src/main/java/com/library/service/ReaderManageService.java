package com.library.service;

import com.library.entity.Reader;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * 管理端读者管理业务接口（模块 D）。
 *
 * <p>负责读者列表检索、冻结/解冻、信用分手工调整与删除。
 * 所有写方法都要传操作人ID与IP，用于写 op_log 审计。</p>
 */
public interface ReaderManageService {

    /**
     * 分页查询读者。
     *
     * @param keyword  关键字，匹配证号 / 姓名 / 用户名 / 电话，可为空
     * @param status   状态，1 正常 / 0 冻结；null 表示不限
     * @param pageNo   页码，从 1 开始
     * @param pageSize 每页条数，非法值自动兜底
     * @return 读者列表，无数据返回空集合
     */
    List<Reader> findPage(String keyword, Integer status, int pageNo, int pageSize);

    /**
     * 统计符合条件的读者总数。
     *
     * @param keyword 关键字，可为空
     * @param status  状态，null 表示不限
     * @return 总条数
     */
    int count(String keyword, Integer status);

    /**
     * 按主键取读者。
     *
     * @param readerId 读者ID
     * @return 读者对象，不存在返回 null
     */
    Reader getById(int readerId);

    /**
     * 批量统计一组读者当前在借册数，供列表页展示（避免 JSP 里查库）。
     *
     * @param readers 读者列表
     * @return key = readerId，value = 在借册数
     */
    Map<Integer, Integer> borrowingCounts(List<Reader> readers);

    /**
     * 批量统计一组读者的未缴罚金合计。
     *
     * @param readers 读者列表
     * @return key = readerId，value = 未缴金额（无罚金为 0.00）
     */
    Map<Integer, BigDecimal> unpaidTotals(List<Reader> readers);

    /**
     * 冻结读者（status 置 0），冻结后不能借书与预约。
     *
     * @param readerId   读者ID
     * @param operatorId 操作管理员ID，可为 null
     * @param ip         操作IP
     * @throws com.library.exception.BizException 读者不存在或已是冻结状态
     */
    void freeze(int readerId, Integer operatorId, String ip);

    /**
     * 解冻读者（status 置 1）。信用分低于 60 时允许解冻但会提示，借书环节仍会被拦。
     *
     * @param readerId   读者ID
     * @param operatorId 操作管理员ID，可为 null
     * @param ip         操作IP
     * @throws com.library.exception.BizException 读者不存在或已是正常状态
     */
    void unfreeze(int readerId, Integer operatorId, String ip);

    /**
     * 手工调整信用分：区间夹到 0-100，写 credit_log（change_type = 5 管理员调整）；
     * 调整后低于 60 分自动冻结该读者。
     *
     * @param readerId   读者ID
     * @param delta      调整分值，正加负减，不能为 0
     * @param reason     调整原因，为空时记为「管理员手工调整」
     * @param operatorId 操作管理员ID，可为 null
     * @param ip         操作IP
     * @return 调整后的信用分
     * @throws com.library.exception.BizException 读者不存在、分值为 0 或调整后无变化
     */
    int adjustCredit(int readerId, int delta, String reason, Integer operatorId, String ip);

    /**
     * 删除读者。有在借、有罚金记录、有预约记录时拒绝删除并说明原因。
     *
     * @param readerId   读者ID
     * @param operatorId 操作管理员ID，可为 null
     * @param ip         操作IP
     * @throws com.library.exception.BizException 读者不存在或存在关联业务数据
     */
    void delete(int readerId, Integer operatorId, String ip);
}
