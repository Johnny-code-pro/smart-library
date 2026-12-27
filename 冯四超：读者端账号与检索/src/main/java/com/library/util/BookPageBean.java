package com.library.util;

import com.library.entity.Book;

import java.util.ArrayList;
import java.util.List;

/**
 * 图书检索结果分页封装。
 *
 * <p>把「当前页的记录」和「分页信息」放进同一个对象，Service 一次返回，
 * Servlet 一次放进 request，JSP 一次取值，避免三处各算一遍页码。</p>
 *
 * <p>页码约定与 {@code BookDao#findPage} 一致：pageNo 从 1 开始，pageSize 为每页条数。</p>
 */
public class BookPageBean {

    /** 每页条数，任务书规定检索页每页 10 条 */
    public static final int DEFAULT_PAGE_SIZE = 10;

    /** 当前页的图书列表，永不为 null */
    private final List<Book> books;
    /** 当前页码，最小为 1 */
    private final int pageNo;
    /** 每页条数 */
    private final int pageSize;
    /** 满足条件的记录总数 */
    private final int total;
    /** 总页数，无数据时为 1，保证页码显示不出现 0 */
    private final int totalPages;

    /**
     * 根据总数与页码计算分页信息，页码越界会被修正到合法区间。
     *
     * @param books    当前页数据，允许为 null（按空列表处理）
     * @param pageNo   请求的页码，小于 1 按 1 处理
     * @param pageSize 每页条数，小于 1 时按 10 处理
     * @param total    满足条件的记录总数，小于 0 按 0 处理
     */
    public BookPageBean(List<Book> books, int pageNo, int pageSize, int total) {
        int safeSize = pageSize < 1 ? DEFAULT_PAGE_SIZE : pageSize;
        int safeTotal = total < 0 ? 0 : total;
        int pages = safeTotal == 0 ? 1 : (safeTotal + safeSize - 1) / safeSize;

        int safePage = pageNo < 1 ? 1 : pageNo;
        if (safePage > pages) {
            safePage = pages;
        }

        this.books = books == null ? new ArrayList<Book>() : books;
        this.pageSize = safeSize;
        this.total = safeTotal;
        this.totalPages = pages;
        this.pageNo = safePage;
    }

    /** 当前页图书列表。 */
    public List<Book> getBooks() {
        return books;
    }

    /** 当前页码。 */
    public int getPageNo() {
        return pageNo;
    }

    /** 每页条数。 */
    public int getPageSize() {
        return pageSize;
    }

    /** 记录总数。 */
    public int getTotal() {
        return total;
    }

    /** 总页数。 */
    public int getTotalPages() {
        return totalPages;
    }

    /** 是否存在上一页，供页面控制「上一页」按钮。 */
    public boolean isHasPrev() {
        return pageNo > 1;
    }

    /** 是否存在下一页，供页面控制「下一页」按钮。 */
    public boolean isHasNext() {
        return pageNo < totalPages;
    }

    /** 当前结果集是否为空，页面据此显示「没有找到相关图书」。 */
    public boolean isEmpty() {
        return total == 0;
    }
}
