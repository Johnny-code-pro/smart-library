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

/**
 * 馆藏维护（A04）：增加藏量、遗失登记、损坏报损。
 *
 * <ul>
 *   <li>GET  /admin/book/stock?bookId=x —— 展示该书库存明细与三个操作入口</li>
 *   <li>POST /admin/book/stock/add     —— 增加藏量</li>
 *   <li>POST /admin/book/stock/lost    —— 遗失登记</li>
 *   <li>POST /admin/book/stock/damage  —— 损坏报损</li>
 * </ul>
 *
 * <p>三种操作都只改「总册数」，可借册数由 BookDaoImpl.update 按差额联动，
 * 因此 Servlet 不参与库存计算；"可借数量不得为负"的约束在 Service 层校验，
 * SQL 层再用 GREATEST(0, ...) 兜底。</p>
 */
public class BookStockServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    private final BookManageService bookManageService = new BookManageServiceImpl();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.setCharacterEncoding("UTF-8");

        int bookId = parseInt(request.getParameter("bookId"));
        if (bookId <= 0) {
            response.sendRedirect(AdminSupport.redirect(request, "/admin/book/list", "图书ID不合法", true));
            return;
        }

        Book book = bookManageService.getById(bookId);
        if (book == null) {
            response.sendRedirect(AdminSupport.redirect(request, "/admin/book/list",
                    "图书不存在或已被删除，ID=" + bookId, true));
            return;
        }

        request.setAttribute("book", book);
        // 在借册数 = 总册数 - 可借册数，页面用它提示"最多能报损几册"
        request.setAttribute("borrowedCount",
                Integer.valueOf(book.getTotalCount() - book.getAvailableCount()));
        request.getRequestDispatcher("/WEB-INF/views/admin/bookStock.jsp").forward(request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.setCharacterEncoding("UTF-8");

        int bookId = parseInt(request.getParameter("bookId"));
        if (bookId <= 0) {
            response.sendRedirect(AdminSupport.redirect(request, "/admin/book/list", "图书ID不合法", true));
            return;
        }

        String target = "/admin/book/stock?bookId=" + bookId;
        int amount = parseInt(request.getParameter("amount"));
        String reason = request.getParameter("reason");
        String path = request.getServletPath();

        String action;
        try {
            if (path != null && path.endsWith("/add")) {
                action = "增加藏量";
                bookManageService.increaseStock(bookId, amount, reason,
                        AdminSupport.currentAdminId(request), AdminSupport.clientIp(request));
            } else if (path != null && path.endsWith("/lost")) {
                action = "遗失登记";
                bookManageService.registerLost(bookId, amount, reason,
                        AdminSupport.currentAdminId(request), AdminSupport.clientIp(request));
            } else if (path != null && path.endsWith("/damage")) {
                action = "损坏报损";
                bookManageService.reportDamage(bookId, amount, reason,
                        AdminSupport.currentAdminId(request), AdminSupport.clientIp(request));
            } else {
                response.sendRedirect(AdminSupport.redirect(request, target, "未知的库存操作", true));
                return;
            }
        } catch (BizException e) {
            response.sendRedirect(AdminSupport.redirect(request, target, e.getMessage(), true));
            return;
        }

        // 重新读一次，让提示里的数字是落库后的真实值，而不是前端传参推算的
        Book after = bookManageService.getById(bookId);
        String msg = after == null
                ? action + "成功"
                : action + "成功：总册 " + after.getTotalCount() + " 册，可借 " + after.getAvailableCount() + " 册";
        response.sendRedirect(AdminSupport.redirect(request, target, msg, false));
    }

    private static int parseInt(String value) {
        if (value == null || value.trim().length() == 0) {
            return 0;
        }
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
