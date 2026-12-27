package com.library.entity;

import java.sql.Timestamp;
import java.io.Serializable;

/**
 * 预约记录实体，对应表 reservation
 */
public class Reservation implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 预约ID */
    private int reserveId;
    /** 读者ID */
    private int readerId;
    /** 图书ID */
    private int bookId;
    /** 预约时间 */
    private Timestamp reserveTime;
    /** 预约失效时间 */
    private Timestamp expireTime;
    /** 排队序号，1为队首 */
    private int queueNo;
    /** 状态：0-排队中 1-已通知可取 2-已取书 3-已取消 4-已过期 */
    private int status;
    /** 通知时间 */
    private Timestamp notifyTime;
    /** 取消/失效时间 */
    private Timestamp cancelTime;
    /** 备注 */
    private String remark;
    /** 创建时间 */
    private Timestamp createTime;
    /** 更新时间 */
    private Timestamp updateTime;
    /** 非表字段，联表查询回填：读者姓名 */
    private String readerName;
    /** 非表字段，联表查询回填：书名 */
    private String bookTitle;

    public Reservation() {
    }

    public int getReserveId() {
        return reserveId;
    }

    public void setReserveId(int reserveId) {
        this.reserveId = reserveId;
    }

    public int getReaderId() {
        return readerId;
    }

    public void setReaderId(int readerId) {
        this.readerId = readerId;
    }

    public int getBookId() {
        return bookId;
    }

    public void setBookId(int bookId) {
        this.bookId = bookId;
    }

    public Timestamp getReserveTime() {
        return reserveTime;
    }

    public void setReserveTime(Timestamp reserveTime) {
        this.reserveTime = reserveTime;
    }

    public Timestamp getExpireTime() {
        return expireTime;
    }

    public void setExpireTime(Timestamp expireTime) {
        this.expireTime = expireTime;
    }

    public int getQueueNo() {
        return queueNo;
    }

    public void setQueueNo(int queueNo) {
        this.queueNo = queueNo;
    }

    public int getStatus() {
        return status;
    }

    public void setStatus(int status) {
        this.status = status;
    }

    public Timestamp getNotifyTime() {
        return notifyTime;
    }

    public void setNotifyTime(Timestamp notifyTime) {
        this.notifyTime = notifyTime;
    }

    public Timestamp getCancelTime() {
        return cancelTime;
    }

    public void setCancelTime(Timestamp cancelTime) {
        this.cancelTime = cancelTime;
    }

    public String getRemark() {
        return remark;
    }

    public void setRemark(String remark) {
        this.remark = remark;
    }

    public Timestamp getCreateTime() {
        return createTime;
    }

    public void setCreateTime(Timestamp createTime) {
        this.createTime = createTime;
    }

    public Timestamp getUpdateTime() {
        return updateTime;
    }

    public void setUpdateTime(Timestamp updateTime) {
        this.updateTime = updateTime;
    }

    public String getReaderName() {
        return readerName;
    }

    public void setReaderName(String readerName) {
        this.readerName = readerName;
    }

    public String getBookTitle() {
        return bookTitle;
    }

    public void setBookTitle(String bookTitle) {
        this.bookTitle = bookTitle;
    }

    @Override
    public String toString() {
        return "Reservation{" +
                "reserveId=" + reserveId +
                ", " +
                "readerId=" + readerId +
                ", " +
                "bookId=" + bookId +
                ", " +
                "reserveTime=" + reserveTime +
                ", " +
                "expireTime=" + expireTime +
                ", " +
                "queueNo=" + queueNo +
                ", " +
                "status=" + status +
                ", " +
                "notifyTime=" + notifyTime +
                ", " +
                "cancelTime=" + cancelTime +
                ", " +
                "remark=" + remark +
                ", " +
                "createTime=" + createTime +
                ", " +
                "updateTime=" + updateTime +
                ", " +
                "readerName=" + readerName +
                ", " +
                "bookTitle=" + bookTitle +
                '}';
    }
}
