package com.library.credit.bean;

import java.time.LocalDateTime;

public class CreditLogEntry {
    private int logId;
    private int changeScore;
    private int beforeScore;
    private int afterScore;
    private int changeType;
    private String changeTypeLabel;
    private String reason;
    private Integer refId;
    private LocalDateTime createTime;

    public int getLogId() {
        return logId;
    }

    public void setLogId(int logId) {
        this.logId = logId;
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

    public String getChangeTypeLabel() {
        return changeTypeLabel;
    }

    public void setChangeTypeLabel(String changeTypeLabel) {
        this.changeTypeLabel = changeTypeLabel;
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

    public LocalDateTime getCreateTime() {
        return createTime;
    }

    /**
     * 创建时间的展示文本（yyyy-MM-dd HH:mm:ss，空值显示 --）。
     *
     * @return 页面直接输出的字符串
     */
    public String getCreateTimeText() {
        return com.library.credit.util.DateUtil.formatDateTime(createTime);
    }

    public void setCreateTime(LocalDateTime createTime) {
        this.createTime = createTime;
    }
}