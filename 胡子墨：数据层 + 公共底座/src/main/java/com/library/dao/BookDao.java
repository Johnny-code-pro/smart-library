package com.library.dao;

import com.library.entity.Book;

import java.util.List;

/**
 * 图书数据访问接口，对应表 book。
 * 分页统一约定：pageNo 从 1 开始，pageSize 为每页条数。
 */
public interface BookDao {

    /** 按主键查询图书，查不到返回 null。 */
    Book findById(int bookId);

    /** 按 ISBN 查询图书，查不到返回 null。 */
    Book findByIsbn(String isbn);

    /**
     * 分页检索图书（仅未删除，deleted = 0）。
     *
     * @param keyword      关键字，匹配 title、author 或 isbn，可为 null
     * @param categoryName 分类过滤，可为 null 表示不限
     * @param status       状态过滤，可为 null 表示不限（读者端固定传 1）
     * @param pageNo       页码，从 1 开始
     * @param pageSize     每页条数
     */
    List<Book> findPage(String keyword, String categoryName, Integer status, int pageNo, int pageSize);

    /** 统计图书总数，条件与 findPage 保持一致（仅未删除）。 */
    int count(String keyword, String categoryName, Integer status);

    /** 分页检索已删除图书（回收站，deleted = 1），条件与 findDeletedCount 一致。 */
    List<Book> findDeletedPage(String keyword, String categoryName, Integer status, int pageNo, int pageSize);

    /** 统计已删除图书总数（回收站），条件与 findDeletedPage 一致。 */
    int findDeletedCount(String keyword, String categoryName, Integer status);

    /** 查询全部分类名称（去重、按名称升序），供检索下拉框使用。 */
    List<String> findAllCategories();

    /** 查询可借册数大于 0 的上架图书，按入库时间倒序，limit 为返回条数上限。 */
    List<Book> findAvailable(String keyword, int limit);

    /**
     * 按关键词检索未删除的上架图书（含已借出），返回 total_count 与 available_count。
     * 用于 AI 助手回答「某书有几本」「馆藏多少」这类问题。
     *
     * @param keyword 关键词，匹配 title、author、isbn
     * @param limit   返回条数上限
     * @return 图书列表，未命中返回空列表
     */
    List<Book> findByKeyword(String keyword, int limit);

    /** 新增图书，成功返回影响行数，并把自增主键回填到 book.bookId。 */
    int insert(Book book);

    /** 按主键全字段更新（available_count 除外，库存变动走 updateAvailableCount）。 */
    int update(Book book);

    /**
     * 增减可借册数，delta 为正是还书增加、为负是借出减少。
     * 实现内需带 where 条件防止扣成负数，返回 0 表示库存不足或图书不存在。
     */
    int updateAvailableCount(int bookId, int delta);

    /** 更新上架状态：1-上架 0-下架。 */
    int updateStatus(int bookId, int status);

    /** 软删除图书：置 deleted = 1，记录仍在库中，可恢复。 */
    int delete(int bookId);

    /** 撤销删除（恢复）：置 deleted = 0。 */
    int restore(int bookId);
}
