package com.library.entity;

import java.sql.Timestamp;
import java.io.Serializable;

/**
 * 管理员操作日志实体，对应表 op_log
 */
public class OpLog implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 日志ID */
    private int logId;
    /** 管理员ID */
    private Integer adminId;
    /** 操作类型 */
    private String opType;
    /** 操作描述 */
    private String opDesc;
    /** 来源IP */
    private String ip;
    /** 操作时间 */
    private Timestamp createTime;
    /** 非表字段，联表查询回填：管理员姓名 */
    private String adminName;

    public OpLog() {
    }

    public int getLogId() {
        return logId;
    }

    public void setLogId(int logId) {
        this.logId = logId;
    }

    public Integer getAdminId() {
        return adminId;
    }

    public void setAdminId(Integer adminId) {
        this.adminId = adminId;
    }

    public String getOpType() {
        return opType;
    }

    public void setOpType(String opType) {
        this.opType = opType;
    }

    public String getOpDesc() {
        return opDesc;
    }

    public void setOpDesc(String opDesc) {
        this.opDesc = opDesc;
    }

    public String getIp() {
        return ip;
    }

    public void setIp(String ip) {
        this.ip = ip;
    }

    public Timestamp getCreateTime() {
        return createTime;
    }

    public void setCreateTime(Timestamp createTime) {
        this.createTime = createTime;
    }

    public String getAdminName() {
        return adminName;
    }

    public void setAdminName(String adminName) {
        this.adminName = adminName;
    }

    @Override
    public String toString() {
        return "OpLog{" +
                "logId=" + logId +
                ", " +
                "adminId=" + adminId +
                ", " +
                "opType=" + opType +
                ", " +
                "opDesc=" + opDesc +
                ", " +
                "ip=" + ip +
                ", " +
                "createTime=" + createTime +
                ", " +
                "adminName=" + adminName +
                '}';
    }
}
