package com.library.entity;

import java.sql.Timestamp;
import java.io.Serializable;

/**
 * 读者实体，对应表 reader
 */
public class Reader implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 读者ID */
    private int readerId;
    /** 借书证号 */
    private String cardNo;
    /** 登录名 */
    private String username;
    /** 密码（MD5 32位） */
    private String password;
    /** 真实姓名 */
    private String realName;
    /** 所属学院，读者管理与检索用 */
    private String college;
    /** 性别：1-男 0-女 */
    private int gender;
    /** 手机号 */
    private String phone;
    /** 邮箱 */
    private String email;
    /** 头像路径：/static/img/avatar-*.png 或 /upload/avatar/日期/xxx.png，空串表示未设置 */
    private String avatar;
    /** 读者类型：1-学生 2-教师 3-校外 */
    private int readerType;
    /** 信用分 0-100 */
    private int creditScore;
    /** 可借册数上限 */
    private int maxBorrow;
    /** 状态：1-正常 0-冻结 */
    private int status;
    /** 注册时间 */
    private Timestamp registerTime;
    /** 更新时间 */
    private Timestamp updateTime;

    public Reader() {
    }

    public int getReaderId() {
        return readerId;
    }

    public void setReaderId(int readerId) {
        this.readerId = readerId;
    }

    public String getCardNo() {
        return cardNo;
    }

    public void setCardNo(String cardNo) {
        this.cardNo = cardNo;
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

    public String getCollege() {
        return college;
    }

    public void setCollege(String college) {
        this.college = college;
    }

    public int getGender() {
        return gender;
    }

    public void setGender(int gender) {
        this.gender = gender;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getAvatar() {
        return avatar;
    }

    public void setAvatar(String avatar) {
        this.avatar = avatar;
    }

    public int getReaderType() {
        return readerType;
    }

    public void setReaderType(int readerType) {
        this.readerType = readerType;
    }

    public int getCreditScore() {
        return creditScore;
    }

    public void setCreditScore(int creditScore) {
        this.creditScore = creditScore;
    }

    public int getMaxBorrow() {
        return maxBorrow;
    }

    public void setMaxBorrow(int maxBorrow) {
        this.maxBorrow = maxBorrow;
    }

    public int getStatus() {
        return status;
    }

    public void setStatus(int status) {
        this.status = status;
    }

    public Timestamp getRegisterTime() {
        return registerTime;
    }

    public void setRegisterTime(Timestamp registerTime) {
        this.registerTime = registerTime;
    }

    public Timestamp getUpdateTime() {
        return updateTime;
    }

    public void setUpdateTime(Timestamp updateTime) {
        this.updateTime = updateTime;
    }

    @Override
    public String toString() {
        return "Reader{" +
                "readerId=" + readerId +
                ", " +
                "cardNo=" + cardNo +
                ", " +
                "username=" + username +
                ", " +
                "password=" + password +
                ", " +
                "realName=" + realName +
                ", college=" + college +
                ", " +
                "gender=" + gender +
                ", " +
                "phone=" + phone +
                ", " +
                "email=" + email +
                ", " +
                "readerType=" + readerType +
                ", " +
                "creditScore=" + creditScore +
                ", " +
                "maxBorrow=" + maxBorrow +
                ", " +
                "status=" + status +
                ", " +
                "registerTime=" + registerTime +
                ", " +
                "updateTime=" + updateTime +
                '}';
    }
}
