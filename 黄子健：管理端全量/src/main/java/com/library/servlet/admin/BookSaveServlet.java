package com.library.servlet.admin;

import com.library.entity.Book;
import com.library.exception.BizException;
import com.library.service.BookManageService;
import com.library.service.impl.BookManageServiceImpl;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.math.BigDecimal;
import java.text.ParseException;
import java.text.SimpleDateFormat;

/**
 * 图书保存（模块 D）：POST /admin/book/save
 *
 * <p>普通表单提交（不含文件）。校验失败时带着已填内容回填到表单页，
 * 成功则重定向到列表并提示。</p>
 */
public class BookSaveServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    private final BookManageService bookManageService = new BookManageServiceImpl();

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.setCharacterEncoding("UTF-8");

        Book book = new Book();
        book.setBookId(parseInt(request.getParameter("bookId"), 0));
        book.setIsbn(request.getParameter("isbn"));
        book.setTitle(request.getParameter("title"));
        book.setAuthor(request.getParameter("author"));
        book.setPublisher(request.getParameter("publisher"));
        book.setPublishDate(parseDate(request.getParameter("publishDate")));
        book.setCategoryName(request.getParameter("categoryName"));
        book.setPrice(parseDecimal(request.getParameter("price")));
        book.setLocation(request.getParameter("location"));
        book.setTotalCount(parseInt(request.getParameter("totalCount"), 0));
        book.setSummary(request.getParameter("summary"));
        book.setStatus(parseInt(request.getParameter("status"), 1));

        try {
            // 必须在 save 之前判断：insert 会把自增主键回填到 book.bookId
            boolean isNew = book.getBookId() <= 0;
            int bookId = bookManageService.save(book, AdminSupport.currentAdminId(request),
                    AdminSupport.clientIp(request));
            response.sendRedirect(AdminSupport.redirect(request, "/admin/book/list",
                    (isNew ? "新增成功：" : "修改成功：") + book.getTitle()
                            + "（ID=" + bookId + "）", false));
        } catch (BizException e) {
            request.setAttribute("book", book);
            request.setAttribute("categories", bookManageService.categories());
            request.setAttribute("error", e.getMessage());
            request.getRequestDispatcher("/WEB-INF/views/admin/bookForm.jsp").forward(request, response);
        }
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        response.sendRedirect(AdminSupport.redirect(request, "/admin/book/list", null, false));
    }

    private static int parseInt(String text, int defaultValue) {
        if (text == null || text.trim().length() == 0) {
            return defaultValue;
        }
        try {
            return Integer.parseInt(text.trim());
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    private static BigDecimal parseDecimal(String text) {
        if (text == null || text.trim().length() == 0) {
            return BigDecimal.ZERO;
        }
        try {
            return new BigDecimal(text.trim());
        } catch (NumberFormatException e) {
            return BigDecimal.ZERO;
        }
    }

    private static java.sql.Date parseDate(String text) {
        if (text == null || text.trim().length() == 0) {
            return null;
        }
        SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd");
        format.setLenient(false);
        try {
            long millis = format.parse(text.trim()).getTime();
            return new java.sql.Date(millis);
        } catch (ParseException e) {
            return null;
        }
    }
}