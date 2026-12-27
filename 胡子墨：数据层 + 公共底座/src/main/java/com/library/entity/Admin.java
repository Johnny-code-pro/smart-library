package com.library.entity;

import java.sql.Timestamp;
import java.io.Serializable;

/**
 * 管理员实体，对应表 admin
 */
public class Admin implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 管理员ID */
    private int adminId;
    /** 登录名 */
    private String username;
    /** 密码（MD5 32位） */
    private String password;
    /** 真实姓名 */
    private String realName;
    /** 联系电话 */
    private String phone;
    /** 角色：0-超级管理员 1-普通管理员 */
    private int role;
    /** 状态：1-启用 0-禁用 */
    private int status;
    /** 创建时间 */
    private Timestamp createTime;
    /** 最后登录时间 */
    private Timestamp lastLoginTime;

    public Admin() {
    }

    public int getAdminId() {
        return adminId;
    }

    public void setAdminId(int adminId) {
        this.adminId = adminId;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public String getRealName() {
        return realName;
    }

    public void setRealName(String realName) {
        this.realName = realName;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public int getRole() {
        return role;
    }

    public void setRole(int role) {
        this.role = role;
    }

    public int getStatus() {
        return status;
    }

    public void setStatus(int status) {
        this.status = status;
    }

    public Timestamp getCreateTime() {
        return createTime;
    }

    public void setCreateTime(Timestamp createTime) {
        this.createTime = createTime;
    }

    public Timestamp getLastLoginTime() {
        return lastLoginTime;
    }

    public void setLastLoginTime(Timestamp lastLoginTime) {
        this.lastLoginTime = lastLoginTime;
    }

    @Override
    public String toString() {
        return "Admin{" +
                "adminId=" + adminId +
                ", " +
                "username=" + username +
                ", " +
                "password=" + password +
                ", " +
                "realName=" + realName +
                ", " +
                "phone=" + phone +
                ", " +
                "role=" + role +
                ", " +
                "status=" + status +
                ", " +
                "createTime=" + createTime +
                ", " +
                "lastLoginTime=" + lastLoginTime +
                '}';
    }
}
