package com.library.service;

import com.library.dao.BookDao;
import com.library.dao.impl.BookDaoImpl;
import com.library.entity.Book;
import com.library.util.BookPageBean;
import com.library.util.DBUtil;

import java.util.ArrayList;
import java.util.List;

/**
 * 图书检索与详情业务。
 *
 * <p>业务规则来源：任务书 B-D2-03 / B-D3-01 / B-D3-02</p>
 * <ul>
 *   <li>读者端永远只看上架图书（status = 1），下架书不出现在检索结果里。</li>
 *   <li>检索条件为 书名 / 作者 / 分类 任意组合，关键字模糊匹配。</li>
 *   <li>支持「仅看可借」筛选，即当前可借册数大于 0。</li>
 *   <li>分页每页 10 条，页码越界自动修正到最后一页。</li>
 * </ul>
 *
 * <p>关于「仅看可借」：公共底座的 {@code BookDao#findPage} 没有可借数量条件，
 * 因此本类在需要该筛选时先取回上架书全量再内存过滤。
 * 课设规模下图书总量为几十条，代价可以忽略；若数据量增长，
 * 应由 DAO 增加带 available_count 条件的查询方法，而不是把过滤留在内存里。</p>
 */
public class BookService {

    /** 读者端固定只查上架图书 */
    private static final Integer STATUS_ON_SHELF = Integer.valueOf(1);

    /** 「仅看可借」筛选时一次性扫描的最大条数，课设数据量远小于此值 */
    private static final int MAX_SCAN = 1000;

    private final BookDao bookDao = new BookDaoImpl();

    /**
     * 图书检索。
     *
     * @param keyword       关键字，匹配书名、作者或 ISBN，允许为空
     * @param category      分类名称，允许为空表示不限
     * @param onlyAvailable true 表示只要还有可借册数的图书
     * @param pageNo        页码，从 1 开始
     * @param pageSize      每页条数，小于 1 时按 10 处理
     * @return 当前页数据与分页信息
     */
    public BookPageBean search(String keyword, String category, boolean onlyAvailable,
                               int pageNo, int pageSize) {
        try {
            String kw = normalize(keyword);
            String cat = normalize(category);
            int size = pageSize < 1 ? BookPageBean.DEFAULT_PAGE_SIZE : pageSize;

            if (!onlyAvailable) {
                int total = bookDao.count(kw, cat, STATUS_ON_SHELF);
                int safePage = normalizePage(total, pageNo, size);
                List<Book> list = bookDao.findPage(kw, cat, STATUS_ON_SHELF, safePage, size);
                return new BookPageBean(list, safePage, size, total);
            }

            // 仅看可借：先取全量，再按可借册数过滤，最后切片
            List<Book> all = bookDao.findPage(kw, cat, STATUS_ON_SHELF, 1, MAX_SCAN);
            List<Book> filtered = new ArrayList<Book>();
            for (int i = 0; i < all.size(); i++) {
                Book book = all.get(i);
                if (book.getAvailableCount() > 0) {
                    filtered.add(book);
                }
            }
            int total = filtered.size();
            int safePage = normalizePage(total, pageNo, size);
            int from = (safePage - 1) * size;
            int to = from + size;
            if (to > total) {
                to = total;
            }
            List<Book> pageList = new ArrayList<Book>(filtered.subList(from, to));
            return new BookPageBean(pageList, safePage, size, total);
        } finally {
            DBUtil.close();
        }
    }

    /**
     * 查询图书详情，只返回上架图书。
     *
     * @param bookId 图书主键
     * @return 图书对象；bookId 非法、书不存在或已下架时返回 null
     */
    public Book getDetail(int bookId) {
        try {
            if (bookId <= 0) {
                return null;
            }
            Book book = bookDao.findById(bookId);
            if (book == null || book.getStatus() != 1) {
                return null;
            }
            return book;
        } finally {
            DBUtil.close();
        }
    }

    /**
     * 查询全部分类名称，供检索页下拉框使用。
     *
     * @return 分类名称列表，按名称升序，永不为 null
     */
    public List<String> listCategories() {
        try {
            List<String> categories = bookDao.findAllCategories();
            return categories == null ? new ArrayList<String>() : categories;
        } finally {
            DBUtil.close();
        }
    }

    /**
     * 把请求页码修正到 [1, totalPages] 区间内。
     *
     * @param total    记录总数
     * @param pageNo   请求页码
     * @param pageSize 每页条数
     * @return 合法页码
     */
    private int normalizePage(int total, int pageNo, int pageSize) {
        int pages = total <= 0 ? 1 : (total + pageSize - 1) / pageSize;
        if (pageNo < 1) {
            return 1;
        }
        return pageNo > pages ? pages : pageNo;
    }

    /** 去空格并把 null 变成空串，让 DAO 的条件拼装可以统一按「非空」判断。 */
    private String normalize(String text) {
        if (text == null) {
            return "";
        }
        return text.trim();
    }
}
