package com.library.dao.impl;

import com.library.dao.BookDao;
import com.library.entity.Book;
import com.library.util.DBUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

/**
 * BookDao 的 JDBC 实现。全部 PreparedStatement 参数化，禁止拼接。
 * 库存扣减采用条件更新，杜绝并发超借（DB-06）。
 */
public class BookDaoImpl implements BookDao {

    private static final String COLUMNS = "book_id, isbn, title, author, publisher, publish_date, category_name, price, "
            + "location, total_count, available_count, cover_path, summary, status, deleted, create_time, update_time";

    @Override
    public Book findById(int bookId) {
        List<Object> params = new ArrayList<Object>();
        params.add(bookId);
        return queryOne("SELECT " + COLUMNS + " FROM book WHERE book_id = ?", params);
    }

    @Override
    public Book findByIsbn(String isbn) {
        List<Object> params = new ArrayList<Object>();
        params.add(isbn);
        return queryOne("SELECT " + COLUMNS + " FROM book WHERE isbn = ?", params);
    }

    @Override
    public List<Book> findPage(String keyword, String categoryName, Integer status, int pageNo, int pageSize) {
        return findPageByDeleted(keyword, categoryName, status, 0, pageNo, pageSize);
    }

    @Override
    public int count(String keyword, String categoryName, Integer status) {
        return countByDeleted(keyword, categoryName, status, 0);
    }

    @Override
    public List<Book> findDeletedPage(String keyword, String categoryName, Integer status, int pageNo, int pageSize) {
        return findPageByDeleted(keyword, categoryName, status, 1, pageNo, pageSize);
    }

    @Override
    public int findDeletedCount(String keyword, String categoryName, Integer status) {
        return countByDeleted(keyword, categoryName, status, 1);
    }

    /** 按 deleted 标记分页检索，deleted=0 正常列表、=1 回收站。 */
    private List<Book> findPageByDeleted(String keyword, String categoryName, Integer status,
                                         int deleted, int pageNo, int pageSize) {
        StringBuilder sql = new StringBuilder("SELECT " + COLUMNS + " FROM book WHERE deleted = ?");
        List<Object> params = new ArrayList<Object>();
        params.add(Integer.valueOf(deleted));
        appendConditions(sql, params, keyword, categoryName, status);
        sql.append(" ORDER BY book_id ASC LIMIT ?, ?");
        params.add(SqlHelper.offset(pageNo, pageSize));
        params.add(pageSize < 1 ? 10 : pageSize);
        return queryList(sql.toString(), params);
    }

    /** 按 deleted 标记统计总数，条件与 findPageByDeleted 一致。 */
    private int countByDeleted(String keyword, String categoryName, Integer status, int deleted) {
        StringBuilder sql = new StringBuilder("SELECT COUNT(*) FROM book WHERE deleted = ?");
        List<Object> params = new ArrayList<Object>();
        params.add(Integer.valueOf(deleted));
        appendConditions(sql, params, keyword, categoryName, status);
        return SqlHelper.queryInt(sql.toString(), params);
    }

    @Override
    public List<String> findAllCategories() {
        String sql = "SELECT DISTINCT category_name FROM book WHERE category_name <> '' ORDER BY category_name ASC";
        Connection conn = null;
        PreparedStatement ps = null;
        ResultSet rs = null;
        List<String> list = new ArrayList<String>();
        try {
            conn = DBUtil.getConnection();
            ps = conn.prepareStatement(sql);
            rs = ps.executeQuery();
            while (rs.next()) {
                list.add(rs.getString(1));
            }
            return list;
        } catch (SQLException e) {
            throw new RuntimeException("查询图书分类失败", e);
        } finally {
            DBUtil.closeQuietly(rs, ps);
        }
    }

    @Override
    public List<Book> findAvailable(String keyword, int limit) {
        StringBuilder sql = new StringBuilder("SELECT " + COLUMNS
                + " FROM book WHERE deleted = 0 AND status = 1 AND available_count > 0");
        List<Object> params = new ArrayList<Object>();
        if (keyword != null && keyword.trim().length() > 0) {
            sql.append(" AND (title LIKE ? OR author LIKE ? OR isbn LIKE ?)");
            String like = "%" + keyword.trim() + "%";
            params.add(like);
            params.add(like);
            params.add(like);
        }
        sql.append(" ORDER BY create_time DESC LIMIT ?");
        params.add(limit < 1 ? 10 : limit);
        return queryList(sql.toString(), params);
    }

    @Override
    public List<Book> findByKeyword(String keyword, int limit) {
        StringBuilder sql = new StringBuilder("SELECT " + COLUMNS
                + " FROM book WHERE deleted = 0 AND status = 1");
        List<Object> params = new ArrayList<Object>();
        if (keyword != null && keyword.trim().length() > 0) {
            sql.append(" AND (title LIKE ? OR author LIKE ? OR isbn LIKE ?)");
            String like = "%" + keyword.trim() + "%";
            params.add(like);
            params.add(like);
            params.add(like);
        }
        sql.append(" ORDER BY create_time DESC LIMIT ?");
        params.add(limit < 1 ? 10 : limit);
        return queryList(sql.toString(), params);
    }

    @Override
    public int insert(Book book) {
        String sql = "INSERT INTO book (isbn, title, author, publisher, publish_date, category_name, price, location, "
                + "total_count, available_count, cover_path, summary, status, create_time) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, NOW())";
        Connection conn = null;
        PreparedStatement ps = null;
        ResultSet rs = null;
        try {
            conn = DBUtil.getConnection();
            ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, book.getIsbn());
            ps.setString(2, book.getTitle());
            ps.setString(3, book.getAuthor() == null ? "" : book.getAuthor());
            ps.setString(4, book.getPublisher() == null ? "" : book.getPublisher());
            if (book.getPublishDate() == null) {
                ps.setNull(5, Types.DATE);
            } else {
                ps.setDate(5, book.getPublishDate());
            }
            ps.setString(6, book.getCategoryName() == null ? "" : book.getCategoryName());
            ps.setBigDecimal(7, book.getPrice());
            ps.setString(8, book.getLocation() == null ? "" : book.getLocation());
            ps.setInt(9, book.getTotalCount());
            ps.setInt(10, book.getAvailableCount());
            ps.setString(11, book.getCoverPath() == null ? "/upload/cover/default.jpg" : book.getCoverPath());
            ps.setString(12, book.getSummary() == null ? "" : book.getSummary());
            ps.setInt(13, book.getStatus());
            int rows = ps.executeUpdate();
            if (rows > 0) {
                rs = ps.getGeneratedKeys();
                if (rs.next()) {
                    book.setBookId(rs.getInt(1));
                }
            }
            return rows;
        } catch (SQLException e) {
            throw new RuntimeException("新增图书失败, isbn=" + book.getIsbn(), e);
        } finally {
            DBUtil.closeQuietly(rs, ps);
        }
    }

    /**
     * 按主键更新图书基础信息。
     *
     * <p>库存联动：total_count 变化时同步调整 available_count，保证
     * {@code 0 <= available_count <= total_count} 恒成立。</p>
     * <ul>
     *   <li>总量增加 N 册：可借也增加 N（新增的册子都是可借的）。</li>
     *   <li>总量减少 N 册：可借减去 N，但不低于 0（已借出的册子不能被抹掉）。</li>
     * </ul>
     * <p>SQL 中 available_count 的赋值写在 total_count 之前，因此表达式里的
     * total_count 取的是修改前的旧值，这是 MySQL 按从左到右顺序求值的结果。</p>
     */
    @Override
    public int update(Book book) {
        String sql = "UPDATE book SET "
                + "available_count = GREATEST(0, LEAST(available_count + (? - total_count), ?)), "
                + "total_count = ?, isbn = ?, title = ?, author = ?, publisher = ?, publish_date = ?, "
                + "category_name = ?, price = ?, location = ?, cover_path = ?, summary = ?, status = ? "
                + "WHERE book_id = ?";
        List<Object> params = new ArrayList<Object>();
        params.add(book.getTotalCount());
        params.add(book.getTotalCount());
        params.add(book.getTotalCount());
        params.add(book.getIsbn());
        params.add(book.getTitle());
        params.add(book.getAuthor() == null ? "" : book.getAuthor());
        params.add(book.getPublisher() == null ? "" : book.getPublisher());
        params.add(book.getPublishDate());
        params.add(book.getCategoryName() == null ? "" : book.getCategoryName());
        params.add(book.getPrice());
        params.add(book.getLocation() == null ? "" : book.getLocation());
        params.add(book.getCoverPath() == null ? "/upload/cover/default.jpg" : book.getCoverPath());
        params.add(book.getSummary() == null ? "" : book.getSummary());
        params.add(book.getStatus());
        params.add(book.getBookId());
        return SqlHelper.update(sql, params);
    }

    /**
     * 增减可借册数。delta 为负（借出）时附加 available_count + delta >= 0 条件，
     * 由数据库行锁保证并发下不会扣成负数，返回 0 即库存不足。
     */
    @Override
    public int updateAvailableCount(int bookId, int delta) {
        String sql;
        List<Object> params = new ArrayList<Object>();
        if (delta < 0) {
            sql = "UPDATE book SET available_count = available_count + ? "
                    + "WHERE book_id = ? AND available_count + ? >= 0";
            params.add(delta);
            params.add(bookId);
            params.add(delta);
        } else {
            sql = "UPDATE book SET available_count = available_count + ? "
                    + "WHERE book_id = ? AND available_count + ? <= total_count";
            params.add(delta);
            params.add(bookId);
            params.add(delta);
        }
        return SqlHelper.update(sql, params);
    }

    @Override
    public int updateStatus(int bookId, int status) {
        List<Object> params = new ArrayList<Object>();
        params.add(status);
        params.add(bookId);
        return SqlHelper.update("UPDATE book SET status = ? WHERE book_id = ?", params);
    }

    @Override
    public int delete(int bookId) {
        List<Object> params = new ArrayList<Object>();
        params.add(bookId);
        // 软删除：置 deleted=1，记录保留在库中，可通过 restore 撤销删除
        return SqlHelper.update("UPDATE book SET deleted = 1 WHERE book_id = ? AND deleted = 0", params);
    }

    @Override
    public int restore(int bookId) {
        List<Object> params = new ArrayList<Object>();
        params.add(bookId);
        return SqlHelper.update("UPDATE book SET deleted = 0 WHERE book_id = ? AND deleted = 1", params);
    }

    private void appendConditions(StringBuilder sql, List<Object> params,
                                  String keyword, String categoryName, Integer status) {
        if (keyword != null && keyword.trim().length() > 0) {
            sql.append(" AND (title LIKE ? OR author LIKE ? OR isbn LIKE ?)");
            String like = "%" + keyword.trim() + "%";
            params.add(like);
            params.add(like);
            params.add(like);
        }
        if (categoryName != null && categoryName.trim().length() > 0) {
            sql.append(" AND category_name = ?");
            params.add(categoryName.trim());
        }
        if (status != null) {
            sql.append(" AND status = ?");
            params.add(status);
        }
    }

    private Book queryOne(String sql, List<Object> params) {
        List<Book> list = queryList(sql, params);
        return list.isEmpty() ? null : list.get(0);
    }

    private List<Book> queryList(String sql, List<Object> params) {
        Connection conn = null;
        PreparedStatement ps = null;
        ResultSet rs = null;
        List<Book> list = new ArrayList<Book>();
        try {
            conn = DBUtil.getConnection();
            ps = conn.prepareStatement(sql);
            SqlHelper.bind(ps, params);
            rs = ps.executeQuery();
            while (rs.next()) {
                list.add(mapRow(rs));
            }
            return list;
        } catch (SQLException e) {
            throw new RuntimeException("查询图书失败: " + sql, e);
        } finally {
            DBUtil.closeQuietly(rs, ps);
        }
    }

    private Book mapRow(ResultSet rs) throws SQLException {
        Book book = new Book();
        book.setBookId(rs.getInt("book_id"));
        book.setIsbn(rs.getString("isbn"));
        book.setTitle(rs.getString("title"));
        book.setAuthor(rs.getString("author"));
        book.setPublisher(rs.getString("publisher"));
        book.setPublishDate(rs.getDate("publish_date"));
        book.setCategoryName(rs.getString("category_name"));
        book.setPrice(rs.getBigDecimal("price"));
        book.setLocation(rs.getString("location"));
        book.setTotalCount(rs.getInt("total_count"));
        book.setAvailableCount(rs.getInt("available_count"));
        book.setCoverPath(rs.getString("cover_path"));
        book.setSummary(rs.getString("summary"));
        book.setStatus(rs.getInt("status"));
        book.setDeleted(rs.getInt("deleted"));
        book.setCreateTime(rs.getTimestamp("create_time"));
        book.setUpdateTime(rs.getTimestamp("update_time"));
        return book;
    }
}
