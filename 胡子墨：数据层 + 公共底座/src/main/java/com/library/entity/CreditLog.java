package com.library.entity;

import java.sql.Timestamp;
import java.io.Serializable;

/**
 * 信用分流水实体，对应表 credit_log
 */
public class CreditLog implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 流水ID */
    private int logId;
    /** 读者ID */
    private int readerId;
    /** 变动分值，正加负扣 */
    private int changeScore;
    /** 变动前信用分 */
    private int beforeScore;
    /** 变动后信用分 */
    private int afterScore;
    /** 类型：1-逾期扣分 2-按时归还加分 3-缴清罚金恢复 4-预约违约扣分 5-管理员调整 */
    private int changeType;
    /** 变动原因 */
    private String reason;
    /** 关联业务主键 */
    private Integer refId;
    /** 操作管理员ID */
    private Integer operatorId;
    /** 发生时间 */
    private Timestamp createTime;
    /** 非表字段，联表查询回填：读者姓名 */
    private String readerName;

    public CreditLog() {
    }

    public int getLogId() {
        return logId;
    }

    public void setLogId(int logId) {
        this.logId = logId;
    }

    public int getReaderId() {
        return readerId;
    }

    public void setReaderId(int readerId) {
        this.readerId = readerId;
    }

    public int getChangeScore() {
        return changeScore;
    }

    public void setChangeScore(int changeScore) {
        this.changeScore = changeScore;
    }

    public int getBeforeScore() {
        return beforeScore;
    }

    public void setBeforeScore(int beforeScore) {
        this.beforeScore = beforeScore;
    }

    public int getAfterScore() {
        return afterScore;
    }

    public void setAfterScore(int afterScore) {
        this.afterScore = afterScore;
    }

    public int getChangeType() {
        return changeType;
    }

    public void setChangeType(int changeType) {
        this.changeType = changeType;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }

    public Integer getRefId() {
        return refId;
    }

    public void setRefId(Integer refId) {
        this.refId = refId;
    }

    public Integer getOperatorId() {
        return operatorId;
    }

    public void setOperatorId(Integer operatorId) {
        this.operatorId = operatorId;
    }

    public Timestamp getCreateTime() {
        return createTime;
    }

    public void setCreateTime(Timestamp createTime) {
        this.createTime = createTime;
    }

    public String getReaderName() {
        return readerName;
    }

    public void setReaderName(String readerName) {
        this.readerName = readerName;
    }

    @Override
    public String toString() {
        return "CreditLog{" +
                "logId=" + logId +
                ", " +
                "readerId=" + readerId +
                ", " +
                "changeScore=" + changeScore +
                ", " +
                "beforeScore=" + beforeScore +
                ", " +
                "afterScore=" + afterScore +
                ", " +
                "changeType=" + changeType +
                ", " +
                "reason=" + reason +
                ", " +
                "refId=" + refId +
                ", " +
                "operatorId=" + operatorId +
                ", " +
                "createTime=" + createTime +
                ", " +
                "readerName=" + readerName +
                '}';
    }
}
