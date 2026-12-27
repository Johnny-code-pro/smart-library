package com.library.servlet;

import com.library.entity.Book;
import com.library.service.BookService;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;

/**
 * 图书详情（F04）。
 *
 * <p>GET /book/detail?id=图书主键，展示封面、藏量、可借、在借数量。
 * 参数非法或图书不存在、已下架时返回 404，由 web.xml 的 error-page 转到友好页，
 * 不会把 Tomcat 的异常堆栈甩给用户。</p>
 *
 * <p>映射写在 web.xml，不使用 {@code @WebServlet} 注解（组内约定）。</p>
 */
public class BookDetailServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    /** 详情页视图 */
    private static final String VIEW_DETAIL = "/reader/detail.jsp";

    private final BookService bookService = new BookService();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        int bookId = parseInt(req.getParameter("id"), 0);
        Book book = bookService.getDetail(bookId);
        if (book == null) {
            resp.sendError(HttpServletResponse.SC_NOT_FOUND, "图书不存在或已下架");
            return;
        }
        req.setAttribute("book", book);
        req.getRequestDispatcher(VIEW_DETAIL).forward(req, resp);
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
