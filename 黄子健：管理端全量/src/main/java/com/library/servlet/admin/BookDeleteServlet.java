package com.library.servlet.admin;

import com.library.exception.BizException;
import com.library.service.BookManageService;
import com.library.service.impl.BookManageServiceImpl;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;

/**
 * 图书删除 / 上下架 / 撤销删除（模块 D）。
 *
 * <p>URL 约定：/admin/book/delete?bookId=x 软删除（移入回收站）；
 * /admin/book/status?bookId=x&amp;status=0|1 上下架；
 * /admin/book/restore?bookId=x 撤销删除（从回收站恢复）。
 * 删除为软删除，记录保留在库中，可在回收站通过 restore 恢复。</p>
 */
public class BookDeleteServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    private final BookManageService bookManageService = new BookManageServiceImpl();

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        handle(request, response);
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        handle(request, response);
    }

    private void handle(HttpServletRequest request, HttpServletResponse response) throws IOException {
        request.setCharacterEncoding("UTF-8");

        String uri = request.getRequestURI();
        boolean isStatusChange = uri != null && uri.endsWith("/status");
        boolean isRestore = uri != null && uri.endsWith("/restore");
        int bookId = parseInt(request.getParameter("bookId"), 0);

        if (bookId <= 0) {
            response.sendRedirect(AdminSupport.redirect(request, "/admin/book/list", "图书ID不合法", true));
            return;
        }

        try {
            if (isStatusChange) {
                int status = parseInt(request.getParameter("status"), 1);
                bookManageService.changeStatus(bookId, status, AdminSupport.currentAdminId(request),
                        AdminSupport.clientIp(request));
                response.sendRedirect(AdminSupport.redirect(request, "/admin/book/list",
                        status == 1 ? "已上架" : "已下架", false));
            } else if (isRestore) {
                String title = request.getParameter("title");
                bookManageService.restore(bookId, AdminSupport.currentAdminId(request),
                        AdminSupport.clientIp(request));
                response.sendRedirect(AdminSupport.redirect(request, "/admin/book/list?view=deleted",
                        "已恢复图书" + (title == null || title.trim().length() == 0 ? "" : "《" + title + "》"), false));
            } else {
                String title = request.getParameter("title");
                bookManageService.delete(bookId, AdminSupport.currentAdminId(request),
                        AdminSupport.clientIp(request));
                response.sendRedirect(AdminSupport.redirect(request, "/admin/book/list",
                        "已删除图书《" + (title == null || title.trim().length() == 0 ? String.valueOf(bookId) : title)
                                + "》，可在回收站撤销删除", false));
            }
        } catch (BizException e) {
            response.sendRedirect(AdminSupport.redirect(request, "/admin/book/list", e.getMessage(), true));
        }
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
}