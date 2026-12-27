package com.library.entity;

import java.sql.Date;
import java.sql.Timestamp;
import java.math.BigDecimal;
import java.io.Serializable;

/**
 * 图书实体，对应表 book
 */
public class Book implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 图书ID */
    private int bookId;
    /** ISBN */
    private String isbn;
    /** 书名 */
    private String title;
    /** 作者 */
    private String author;
    /** 出版社 */
    private String publisher;
    /** 出版日期 */
    private Date publishDate;
    /** 分类名称 */
    private String categoryName;
    /** 定价（元） */
    private BigDecimal price;
    /** 馆藏位置 */
    private String location;
    /** 馆藏总册数 */
    private int totalCount;
    /** 当前可借册数 */
    private int availableCount;
    /** 封面相对路径 */
    private String coverPath;
    /** 内容简介 */
    private String summary;
    /** 状态：1-上架 0-下架 */
    private int status;
    /** 软删除标记：0-正常 1-已删除（可通过撤销删除恢复） */
    private int deleted;
    /** 入库时间 */
    private Timestamp createTime;
    /** 更新时间 */
    private Timestamp updateTime;

    public Book() {
    }

    public int getBookId() {
        return bookId;
    }

    public void setBookId(int bookId) {
        this.bookId = bookId;
    }

    public String getIsbn() {
        return isbn;
    }

    public void setIsbn(String isbn) {
        this.isbn = isbn;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getAuthor() {
        return author;
    }

    public void setAuthor(String author) {
        this.author = author;
    }

    public String getPublisher() {
        return publisher;
    }

    public void setPublisher(String publisher) {
        this.publisher = publisher;
    }

    public Date getPublishDate() {
        return publishDate;
    }

    public void setPublishDate(Date publishDate) {
        this.publishDate = publishDate;
    }

    public String getCategoryName() {
        return categoryName;
    }

    public void setCategoryName(String categoryName) {
        this.categoryName = categoryName;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public void setPrice(BigDecimal price) {
        this.price = price;
    }

    public String getLocation() {
        return location;
    }

    public void setLocation(String location) {
        this.location = location;
    }

    public int getTotalCount() {
        return totalCount;
    }

    public void setTotalCount(int totalCount) {
        this.totalCount = totalCount;
    }

    public int getAvailableCount() {
        return availableCount;
    }

    public void setAvailableCount(int availableCount) {
        this.availableCount = availableCount;
    }

    public String getCoverPath() {
        return coverPath;
    }

    public void setCoverPath(String coverPath) {
        this.coverPath = coverPath;
    }

    public String getSummary() {
        return summary;
    }

    public void setSummary(String summary) {
        this.summary = summary;
    }

    public int getStatus() {
        return status;
    }

    public void setStatus(int status) {
        this.status = status;
    }

    public int getDeleted() {
        return deleted;
    }

    public void setDeleted(int deleted) {
        this.deleted = deleted;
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

    @Override
    public String toString() {
        return "Book{" +
                "bookId=" + bookId +
                ", " +
                "isbn=" + isbn +
                ", " +
                "title=" + title +
                ", " +
                "author=" + author +
                ", " +
                "publisher=" + publisher +
                ", " +
                "publishDate=" + publishDate +
                ", " +
                "categoryName=" + categoryName +
                ", " +
                "price=" + price +
                ", " +
                "location=" + location +
                ", " +
                "totalCount=" + totalCount +
                ", " +
                "availableCount=" + availableCount +
                ", " +
                "coverPath=" + coverPath +
                ", " +
                "summary=" + summary +
                ", " +
                "status=" + status +
                ", " +
                "deleted=" + deleted +
                ", " +
                "createTime=" + createTime +
                ", " +
                "updateTime=" + updateTime +
                '}';
    }
}
