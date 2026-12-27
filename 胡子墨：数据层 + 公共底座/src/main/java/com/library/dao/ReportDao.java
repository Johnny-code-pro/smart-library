package com.library.dao;

import java.util.List;
import java.util.Map;

/**
 * 报表数据访问接口（A09）。返回结构为「列标签 -> 值」的有序 Map，
 * 供 JSP 用 JSTL 直接遍历渲染，不额外定义 DTO。
 *
 * <p>四张报表：借阅 TOP10、逾期未还清单、按日借还量、藏量 vs 在借量。</p>
 */
public interface ReportDao {

    /**
     * 报表一：借阅排行 TOP10。
     * 返回列：bookId、title、author、categoryName、borrowCount
     *
     * @param topN 取前 N 条，传小于 1 的值时默认 10
     * @return 按借阅次数降序的图书列表
     */
    List<Map<String, Object>> findTopBorrowedBooks(int topN);

    /**
     * 报表二：逾期未还清单。
     * 返回列：borrowId、cardNo、readerName、phone、title、borrowTime、dueTime、overdueDays
     *
     * @return 按逾期天数降序的记录
     */
    List<Map<String, Object>> findOverdueList();

    /**
     * 报表三：按日借还量统计。
     * 返回列：statDate、borrowCount、returnCount
     *
     * @param days 统计最近多少天，传小于 1 的值时默认 30，最大支持 60
     * @return 按日期升序，无记录的日期也返回 0
     */
    List<Map<String, Object>> findDailyBorrowStats(int days);

    /**
     * 首页/登录页概览统计：图书种数、馆藏册数、可借册数、读者数、
     * 累计借阅、今日借出、今日归还、分类数。全部为聚合值，不含个人信息，
     * 可供未登录页面展示。
     *
     * @return 列标签 -> 数值的有序 Map
     */
    Map<String, Object> findOverview();

    /**
     * 报表四：藏量 vs 在借量。
     * 返回列：bookId、title、categoryName、totalCount、borrowedCount、availableCount、borrowRate
     *
     * @return 按在借数量降序的全部图书
     */
    List<Map<String, Object>> findStockVsBorrowed();
}
