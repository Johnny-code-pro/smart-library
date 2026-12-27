package com.library.dao;

import com.library.entity.Admin;

import java.sql.Timestamp;
import java.util.List;

/**
 * 管理员数据访问接口，对应表 admin。
 * 分页统一约定：pageNo 从 1 开始，pageSize 为每页条数。
 * 实现类内部捕获 SQLException 并抛出 RuntimeException，接口不声明受检异常。
 */
public interface AdminDao {

    /** 按主键查询管理员，查不到返回 null。 */
    Admin findById(int adminId);

    /** 按登录名查询管理员，用于登录校验，查不到返回 null。 */
    Admin findByUsername(String username);

    /**
     * 分页查询管理员列表。
     *
     * @param keyword  关键字，匹配 username 或 real_name，可为 null
     * @param role     角色过滤，可为 null 表示不限
     * @param status   状态过滤，可为 null 表示不限
     * @param pageNo   页码，从 1 开始
     * @param pageSize 每页条数
     */
    List<Admin> findPage(String keyword, Integer role, Integer status, int pageNo, int pageSize);

    /** 统计管理员总数，条件与 findPage 保持一致。 */
    int count(String keyword, Integer role, Integer status);

    /** 新增管理员，成功返回影响行数，并把自增主键回填到 admin.adminId。 */
    int insert(Admin admin);

    /** 按主键全字段更新（password 不参与更新，改密走 updatePassword）。 */
    int update(Admin admin);

    /** 修改密码，password 传入的应是已加密的 32 位 MD5。 */
    int updatePassword(int adminId, String password);

    /** 更新最后登录时间。 */
    int updateLastLoginTime(int adminId, Timestamp lastLoginTime);

    /** 按主键物理删除管理员。 */
    int delete(int adminId);
}
