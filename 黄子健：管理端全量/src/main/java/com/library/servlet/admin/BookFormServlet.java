package com.library.servlet.admin;

import com.library.entity.Book;
import com.library.service.BookManageService;
import com.library.service.impl.BookManageServiceImpl;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;

/**
 * 图书新增 / 编辑表单（模块 D）：GET /admin/book/form?bookId=xxx
 *
 * <p>bookId 为空或 0 表示新增，表单标题与提交地址随之切换。</p>
 */
public class BookFormServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    private final BookManageService bookManageService = new BookManageServiceImpl();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.setCharacterEncoding("UTF-8");

        int bookId = 0;
        String rawId = request.getParameter("bookId");
        if (rawId != null && rawId.trim().length() > 0) {
            try {
                bookId = Integer.parseInt(rawId.trim());
            } catch (NumberFormatException e) {
                bookId = 0;
            }
        }

        Book book;
        if (bookId > 0) {
            book = bookManageService.getById(bookId);
            if (book == null) {
                response.sendRedirect(AdminSupport.redirect(request, "/admin/book/list",
                        "图书不存在或已被删除，ID=" + bookId, true));
                return;
            }
        } else {
            book = new Book();
            book.setStatus(1);
            book.setTotalCount(0);
        }

        request.setAttribute("book", book);
        request.setAttribute("categories", bookManageService.categories());
        request.getRequestDispatcher("/WEB-INF/views/admin/bookForm.jsp").forward(request, response);
    }
}