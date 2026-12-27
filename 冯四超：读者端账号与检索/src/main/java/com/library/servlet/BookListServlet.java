package com.library.servlet;

import com.library.service.BookService;
import com.library.util.BookPageBean;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;

/**
 * 图书检索（F03）。
 *
 * <p>GET /books 接收 keyword、category、onlyAvailable、pageNo 四个参数，
 * 任意组合查询上架图书，每页 10 条。</p>
 *
 * <p>页码越界（小于 1、超过总页数、传了非数字）由 BookService 自动修正到合法页，
 * 页面不会因此报错。</p>
 *
 * <p>映射写在 web.xml，不使用 {@code @WebServlet} 注解（组内约定）。</p>
 */
public class BookListServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    /** 检索页视图 */
    private static final String VIEW_LIST = "/reader/list.jsp";
    /** 检索结果片段，供前端局部刷新时单独渲染 */
    private static final String VIEW_LIST_FRAGMENT = "/reader/_bookList.jsp";

    private final BookService bookService = new BookService();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        String keyword = req.getParameter("keyword");
        String category = req.getParameter("category");
        boolean onlyAvailable = "1".equals(req.getParameter("onlyAvailable"));
        int pageNo = parseInt(req.getParameter("pageNo"), 1);

        BookPageBean page = bookService.search(keyword, category, onlyAvailable,
                pageNo, BookPageBean.DEFAULT_PAGE_SIZE);
        List<String> categories = bookService.listCategories();

        // 查询条件原样回填到表单，翻页与再次提交时不会丢条件
        req.setAttribute("pageInfo", page);
        req.setAttribute("keyword", keyword == null ? "" : keyword.trim());
        req.setAttribute("category", category == null ? "" : category.trim());
        req.setAttribute("onlyAvailable", onlyAvailable ? "1" : "0");
        req.setAttribute("categories", categories);

        // ajax=1：只渲染「统计行 + 列表 + 分页」片段，交给页面局部替换；
        // 否则输出整页，保证刷新、收藏、无 JS 环境都还能用
        boolean ajax = "1".equals(req.getParameter("ajax"));
        req.getRequestDispatcher(ajax ? VIEW_LIST_FRAGMENT : VIEW_LIST).forward(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        doGet(req, resp);
    }

    /**
     * 解析整数参数，非法或缺失时返回默认值。
     *
     * @param text         原始文本
     * @param defaultValue 默认值
     * @return 解析结果
     */
    private int parseInt(String text, int defaultValue) {
        if (text == null || text.trim().length() == 0) {
            return defaultValue;
        }
        try {
            return Integer.parseInt(text.trim());
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }
}
