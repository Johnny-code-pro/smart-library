package com.library.servlet.admin;

import com.library.service.BookManageService;
import com.library.service.impl.BookManageServiceImpl;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;

/**
 * 图书列表（模块 D）：GET /admin/book/list
 *
 * <p>支持关键字、分类、上架状态筛选与分页，结果转发到 admin/bookList.jsp。</p>
 */
public class BookListServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    /** 默认每页条数 */
    private static final int PAGE_SIZE = 10;

    private final BookManageService bookManageService = new BookManageServiceImpl();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.setCharacterEncoding("UTF-8");

        String keyword = request.getParameter("keyword");
        String category = request.getParameter("category");
        Integer status = parseStatus(request.getParameter("status"));
        int pageNo = parseInt(request.getParameter("page"), 1);
        // view=deleted 时展示回收站（已软删除图书），否则展示正常图书列表
        boolean deletedView = "deleted".equals(request.getParameter("view"));

        int total = deletedView
                ? bookManageService.countDeleted(keyword, category, status)
                : bookManageService.count(keyword, category, status);
        int totalPages = total == 0 ? 1 : (total + PAGE_SIZE - 1) / PAGE_SIZE;
        // 页码双向兜底，避免手工改 URL 出现负数页码
        if (pageNo < 1) {
            pageNo = 1;
        }
        if (pageNo > totalPages) {
            pageNo = totalPages;
        }

        request.setAttribute("bookList", deletedView
                ? bookManageService.findDeletedPage(keyword, category, status, pageNo, PAGE_SIZE)
                : bookManageService.findPage(keyword, category, status, pageNo, PAGE_SIZE));
        request.setAttribute("deletedView", Boolean.valueOf(deletedView));
        request.setAttribute("categories", bookManageService.categories());
        request.setAttribute("keyword", keyword == null ? "" : keyword.trim());
        request.setAttribute("category", category == null ? "" : category);
        request.setAttribute("status", status == null ? "" : String.valueOf(status));
        request.setAttribute("pageNo", Integer.valueOf(pageNo));
        request.setAttribute("totalPages", Integer.valueOf(totalPages));
        request.setAttribute("total", Integer.valueOf(total));
        request.setAttribute("pageSize", Integer.valueOf(PAGE_SIZE));

        request.getRequestDispatcher("/WEB-INF/views/admin/bookList.jsp").forward(request, response);
    }

    private static Integer parseStatus(String text) {
        if (text == null || text.trim().length() == 0) {
            return null;
        }
        try {
            return Integer.valueOf(text.trim());
        } catch (NumberFormatException e) {
            return null;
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