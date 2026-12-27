package com.library.service.impl;

import com.library.dao.AdminDao;
import com.library.dao.OpLogDao;
import com.library.dao.impl.AdminDaoImpl;
import com.library.dao.impl.OpLogDaoImpl;
import com.library.entity.Admin;
import com.library.entity.OpLog;
import com.library.exception.BizException;
import com.library.service.AdminManageService;
import com.library.util.DBUtil;

import java.security.MessageDigest;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.List;

/**
 * 管理端管理员账号管理业务实现（模块 D）。
 *
 * <p>密码统一以 MD5(明文) 的 32 位小写十六进制入库，与建库脚本里的 MD5() 一致；
 * 所有写操作都在事务内完成并记 op_log。</p>
 */
public class AdminManageServiceImpl implements AdminManageService {

    /** 超管角色值 */
    private static final int ROLE_SUPER = 0;

    /** 普通管理员角色值 */
    private static final int ROLE_NORMAL = 1;

    /** 密码最短长度 */
    private static final int MIN_PASSWORD_LENGTH = 6;

    /** 单页默认条数上限 */
    private static final int MAX_PAGE_SIZE = 100;

    /** op_log.op_desc 列宽 */
    private static final int MAX_DESC_LENGTH = 500;

    private final AdminDao adminDao = new AdminDaoImpl();
    private final OpLogDao opLogDao = new OpLogDaoImpl();

    @Override
    public List<Admin> findPage(String keyword, Integer role, Integer status, int pageNo, int pageSize) {
        int safePageNo = pageNo < 1 ? 1 : pageNo;
        int safePageSize = pageSize < 1 ? 10 : (pageSize > MAX_PAGE_SIZE ? MAX_PAGE_SIZE : pageSize);
        return adminDao.findPage(trimToNull(keyword), role, status, safePageNo, safePageSize);
    }

    @Override
    public int count(String keyword, Integer role, Integer status) {
        return adminDao.count(trimToNull(keyword), role, status);
    }

    @Override
    public Admin getById(int adminId) {
        if (adminId <= 0) {
            return null;
        }
        return adminDao.findById(adminId);
    }

    @Override
    public int create(Admin admin, String plainPassword, Integer operatorId, String ip) {
        if (admin == null) {
            throw new BizException("管理员信息为空，无法保存");
        }
        validateProfile(admin);
        checkPassword(plainPassword);
        try {
            DBUtil.beginTransaction();
            if (adminDao.findByUsername(admin.getUsername()) != null) {
                throw new BizException("账号已存在，请换一个：" + admin.getUsername());
            }
            admin.setPassword(md5(plainPassword));
            admin.setCreateTime(new Timestamp(System.currentTimeMillis()));
            adminDao.insert(admin);
            writeLog(operatorId, "ADMIN_ADD",
                    "新增管理员 " + admin.getUsername()
                            + "（" + roleName(admin.getRole()) + "），ID=" + admin.getAdminId(), ip);
            DBUtil.commit();
            return admin.getAdminId();
        } catch (BizException e) {
            DBUtil.rollback();
            throw e;
        } catch (SQLException e) {
            DBUtil.rollback();
            throw new BizException("新增管理员失败：" + e.getMessage(), e);
        } catch (RuntimeException e) {
            DBUtil.rollback();
            throw e;
        } finally {
            DBUtil.close();
        }
    }

    @Override
    public void updateProfile(Admin admin, Integer operatorId, String ip) {
        if (admin == null || admin.getAdminId() <= 0) {
            throw new BizException("管理员ID不合法");
        }
        validateProfile(admin);
        try {
            DBUtil.beginTransaction();
            Admin old = adminDao.findById(admin.getAdminId());
            if (old == null) {
                throw new BizException("管理员不存在或已被删除");
            }
            Admin sameName = adminDao.findByUsername(admin.getUsername());
            if (sameName != null && sameName.getAdminId() != admin.getAdminId()) {
                throw new BizException("账号已存在，请换一个：" + admin.getUsername());
            }
            if (isSelf(admin.getAdminId(), operatorId) && old.getRole() == ROLE_SUPER
                    && admin.getRole() != ROLE_SUPER) {
                throw new BizException("不能降低自己的超级管理员权限");
            }
            if (old.getRole() == ROLE_SUPER && admin.getRole() != ROLE_SUPER
                    && countEnabledSuperAdmins() <= 1) {
                throw new BizException("系统至少要保留一个启用的超级管理员");
            }
            // 保留原状态与时间，避免资料编辑顺带改动启用状态
            admin.setStatus(old.getStatus());
            admin.setPassword(old.getPassword());
            admin.setCreateTime(old.getCreateTime());
            admin.setLastLoginTime(old.getLastLoginTime());
            adminDao.update(admin);
            writeLog(operatorId, "ADMIN_UPDATE",
                    "修改管理员 " + admin.getUsername() + " 资料，ID=" + admin.getAdminId(), ip);
            DBUtil.commit();
        } catch (BizException e) {
            DBUtil.rollback();
            throw e;
        } catch (SQLException e) {
            DBUtil.rollback();
            throw new BizException("修改管理员失败：" + e.getMessage(), e);
        } catch (RuntimeException e) {
            DBUtil.rollback();
            throw e;
        } finally {
            DBUtil.close();
        }
    }

    @Override
    public void changeStatus(int adminId, int status, Integer operatorId, String ip) {
        if (adminId <= 0) {
            throw new BizException("管理员ID不合法");
        }
        if (status != 0 && status != 1) {
            throw new BizException("状态只能是 0（停用）或 1（启用）");
        }
        try {
            DBUtil.beginTransaction();
            Admin target = adminDao.findById(adminId);
            if (target == null) {
                throw new BizException("管理员不存在或已被删除");
            }
            if (target.getStatus() == status) {
                throw new BizException(status == 1 ? "该账号已是启用状态" : "该账号已是停用状态");
            }
            if (isSelf(adminId, operatorId)) {
                throw new BizException("不能停用自己的账号");
            }
            if (status == 0 && target.getRole() == ROLE_SUPER && countEnabledSuperAdmins() <= 1) {
                throw new BizException("系统至少要保留一个启用的超级管理员，无法停用");
            }
            target.setStatus(status);
            adminDao.update(target);
            writeLog(operatorId, status == 1 ? "ADMIN_ENABLE" : "ADMIN_DISABLE",
                    (status == 1 ? "启用管理员 " : "停用管理员 ") + target.getUsername()
                            + "，ID=" + adminId, ip);
            DBUtil.commit();
        } catch (BizException e) {
            DBUtil.rollback();
            throw e;
        } catch (SQLException e) {
            DBUtil.rollback();
            throw new BizException("修改管理员状态失败：" + e.getMessage(), e);
        } catch (RuntimeException e) {
            DBUtil.rollback();
            throw e;
        } finally {
            DBUtil.close();
        }
    }

    @Override
    public void resetPassword(int adminId, String plainPassword, Integer operatorId, String ip) {
        if (adminId <= 0) {
            throw new BizException("管理员ID不合法");
        }
        checkPassword(plainPassword);
        try {
            DBUtil.beginTransaction();
            Admin target = adminDao.findById(adminId);
            if (target == null) {
                throw new BizException("管理员不存在或已被删除");
            }
            adminDao.updatePassword(adminId, md5(plainPassword));
            writeLog(operatorId, "ADMIN_RESET_PWD",
                    "重置管理员 " + target.getUsername() + " 的密码，ID=" + adminId, ip);
            DBUtil.commit();
        } catch (BizException e) {
            DBUtil.rollback();
            throw e;
        } catch (SQLException e) {
            DBUtil.rollback();
            throw new BizException("重置密码失败：" + e.getMessage(), e);
        } catch (RuntimeException e) {
            DBUtil.rollback();
            throw e;
        } finally {
            DBUtil.close();
        }
    }

    @Override
    public void delete(int adminId, Integer operatorId, String ip) {
        if (adminId <= 0) {
            throw new BizException("管理员ID不合法");
        }
        try {
            DBUtil.beginTransaction();
            Admin target = adminDao.findById(adminId);
            if (target == null) {
                throw new BizException("管理员不存在或已被删除");
            }
            if (isSelf(adminId, operatorId)) {
                throw new BizException("不能删除自己的账号");
            }
            if (target.getRole() == ROLE_SUPER && countEnabledSuperAdmins() <= 1) {
                throw new BizException("系统至少要保留一个超级管理员，无法删除");
            }
            // borrow.operator_id / op_log.admin_id 都是 ON DELETE SET NULL，历史数据不会丢
            adminDao.delete(adminId);
            writeLog(operatorId, "ADMIN_DELETE",
                    "删除管理员 " + target.getUsername() + "，ID=" + adminId, ip);
            DBUtil.commit();
        } catch (BizException e) {
            DBUtil.rollback();
            throw e;
        } catch (SQLException e) {
            DBUtil.rollback();
            throw new BizException("删除管理员失败：" + e.getMessage(), e);
        } catch (RuntimeException e) {
            DBUtil.rollback();
            throw e;
        } finally {
            DBUtil.close();
        }
    }

    /**
     * 统计当前启用的超管数量（含调用者自己），用于「至少留一个超管」的护栏判断。
     *
     * @return 启用状态的 super admin 数量
     */
    private int countEnabledSuperAdmins() {
        return adminDao.count(null, Integer.valueOf(ROLE_SUPER), Integer.valueOf(1));
    }

    /**
     * 判断目标管理员是否就是当前操作人。
     */
    private static boolean isSelf(int adminId, Integer operatorId) {
        return operatorId != null && operatorId.intValue() == adminId;
    }

    /**
     * 管理员资料校验：账号格式、姓名、角色取值。
     *
     * @param admin 待校验管理员
     */
    private void validateProfile(Admin admin) {
        if (isBlank(admin.getUsername())) {
            throw new BizException("账号不能为空");
        }
        admin.setUsername(admin.getUsername().trim());
        if (admin.getUsername().length() < 3 || admin.getUsername().length() > 20) {
            throw new BizException("账号长度需在 3-20 个字符之间");
        }
        if (!admin.getUsername().matches("[A-Za-z0-9_]+")) {
            throw new BizException("账号只能由字母、数字、下划线组成");
        }
        if (isBlank(admin.getRealName())) {
            throw new BizException("姓名不能为空");
        }
        admin.setRealName(admin.getRealName().trim());
        if (admin.getRealName().length() > 30) {
            throw new BizException("姓名不能超过 30 个字符");
        }
        if (admin.getPhone() != null) {
            admin.setPhone(admin.getPhone().trim());
            if (admin.getPhone().length() > 20) {
                throw new BizException("电话不能超过 20 个字符");
            }
        }
        if (admin.getRole() != ROLE_SUPER && admin.getRole() != ROLE_NORMAL) {
            throw new BizException("角色只能是 0（超级管理员）或 1（普通管理员）");
        }
        if (admin.getStatus() != 0 && admin.getStatus() != 1) {
            admin.setStatus(1);
        }
    }

    /**
     * 密码强度校验：非空且不少于 6 位。
     *
     * @param plainPassword 明文密码
     */
    private void checkPassword(String plainPassword) {
        if (isBlank(plainPassword)) {
            throw new BizException("密码不能为空");
        }
        if (plainPassword.length() < MIN_PASSWORD_LENGTH) {
            throw new BizException("密码至少 " + MIN_PASSWORD_LENGTH + " 位");
        }
        if (plainPassword.length() > 32) {
            throw new BizException("密码不能超过 32 位");
        }
    }

    /**
     * MD5 摘要，输出 32 位小写十六进制，与建库脚本里的 MD5('123456') 结果一致。
     *
     * <p>实现与《交接说明》8.1 节给出的写法一致；为避免与模块 A 后续新增的
     * {@code com.library.util.MD5Util} 产生同名类冲突，这里先内置为私有方法。</p>
     *
     * @param text 明文
     * @return 32 位小写十六进制摘要
     */
    private static String md5(String text) {
        try {
            MessageDigest md = MessageDigest.getInstance("MD5");
            byte[] digest = md.digest(text.getBytes("UTF-8"));
            StringBuilder sb = new StringBuilder(32);
            for (int i = 0; i < digest.length; i++) {
                String hex = Integer.toHexString(digest[i] & 0xFF);
                if (hex.length() == 1) {
                    sb.append('0');
                }
                sb.append(hex);
            }
            return sb.toString();
        } catch (Exception e) {
            throw new BizException("密码加密失败：" + e.getMessage(), e);
        }
    }

    private static String roleName(int role) {
        return role == ROLE_SUPER ? "超级管理员" : "普通管理员";
    }

    /**
     * 写一条管理员操作日志，与业务动作同一事务。
     */
    private void writeLog(Integer operatorId, String opType, String opDesc, String ip) {
        OpLog log = new OpLog();
        log.setAdminId(operatorId);
        log.setOpType(opType);
        // op_log.op_desc 是 VARCHAR(500)，超长会被 MySQL 拒绝
        log.setOpDesc(truncate(opDesc, MAX_DESC_LENGTH));
        log.setIp(ip);
        log.setCreateTime(new Timestamp(System.currentTimeMillis()));
        opLogDao.insert(log);
    }

    /**
     * 按数据库列宽截断字符串。
     *
     * @param text 原文本，可为 null
     * @param max  最大长度
     * @return 截断后的文本，null 入参返回空串
     */
    private static String truncate(String text, int max) {
        if (text == null) {
            return "";
        }
        return text.length() <= max ? text : text.substring(0, max);
    }

    private static boolean isBlank(String text) {
        return text == null || text.trim().length() == 0;
    }

    private static String trimToNull(String text) {
        if (text == null) {
            return null;
        }
        String trimmed = text.trim();
        return trimmed.length() == 0 ? null : trimmed;
    }
}
