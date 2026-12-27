package com.library.service;

import com.library.entity.Admin;

import java.util.List;

/**
 * 管理端管理员账号管理业务接口（模块 D）。
 *
 * <p>本模块的 Servlet 只在超级管理员（role = 0）登录时才允许调用，
 * 权限判断在 Servlet 层做，Service 层额外做「不能停用自己 / 不能没有超管」等业务护栏。</p>
 */
public interface AdminManageService {

    /**
     * 分页查询管理员。
     *
     * @param keyword  关键字，匹配账号 / 姓名 / 电话，可为空
     * @param role     角色，0 超管 / 1 普通；null 表示不限
     * @param status   状态，1 启用 / 0 停用；null 表示不限
     * @param pageNo   页码，从 1 开始
     * @param pageSize 每页条数，非法值自动兜底
     * @return 管理员列表，无数据返回空集合
     */
    List<Admin> findPage(String keyword, Integer role, Integer status, int pageNo, int pageSize);

    /**
     * 统计符合条件的管理员总数。
     *
     * @param keyword 关键字，可为空
     * @param role    角色，null 表示不限
     * @param status  状态，null 表示不限
     * @return 总条数
     */
    int count(String keyword, Integer role, Integer status);

    /**
     * 按主键取管理员。
     *
     * @param adminId 管理员ID
     * @return 管理员对象，不存在返回 null
     */
    Admin getById(int adminId);

    /**
     * 新增管理员。密码在此处做 MD5（32 位小写），与 SQL 的 MD5() 结果一致。
     *
     * @param admin         待新增管理员（无需带密码）
     * @param plainPassword 明文密码，至少 6 位
     * @param operatorId    操作管理员ID
     * @param ip            操作IP
     * @return 新增管理员的ID
     * @throws com.library.exception.BizException 账号重复、字段非法或密码过短
     */
    int create(Admin admin, String plainPassword, Integer operatorId, String ip);

    /**
     * 修改管理员资料（姓名、电话、角色），不涉及密码。
     *
     * @param admin      待修改管理员，必须带 adminId
     * @param operatorId 操作管理员ID
     * @param ip         操作IP
     * @throws com.library.exception.BizException 管理员不存在、账号重复或试图降低自己的权限
     */
    void updateProfile(Admin admin, Integer operatorId, String ip);

    /**
     * 启用/停用管理员。不允许停用自己，也不允许把最后一个启用的超管停掉。
     *
     * @param adminId    目标管理员ID
     * @param status     目标状态，1 启用 / 0 停用
     * @param operatorId 操作管理员ID
     * @param ip         操作IP
     * @throws com.library.exception.BizException 管理员不存在、停用自己或停用最后一个超管
     */
    void changeStatus(int adminId, int status, Integer operatorId, String ip);

    /**
     * 重置密码（管理员手工指定新密码，写入前做 MD5）。
     *
     * @param adminId       目标管理员ID
     * @param plainPassword 新明文密码，至少 6 位
     * @param operatorId    操作管理员ID
     * @param ip            操作IP
     * @throws com.library.exception.BizException 管理员不存在或密码过短
     */
    void resetPassword(int adminId, String plainPassword, Integer operatorId, String ip);

    /**
     * 删除管理员。不允许删除自己，也不允许删掉最后一个超管。
     *
     * @param adminId    目标管理员ID
     * @param operatorId 操作管理员ID
     * @param ip         操作IP
     * @throws com.library.exception.BizException 管理员不存在、删除自己或删除最后一个超管
     */
    void delete(int adminId, Integer operatorId, String ip);
}
