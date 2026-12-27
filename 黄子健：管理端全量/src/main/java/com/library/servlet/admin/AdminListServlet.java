package com.library.servlet.admin;

import com.library.entity.Admin;
import com.library.service.AdminManageService;
import com.library.service.impl.AdminManageServiceImpl;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * 管理员账号列表（模块 D）：GET /admin/admin/list
 *
 * <p>仅超级管理员可访问（role = 0），普通管理员访问转发到 403 页。
 * 支持关键字、角色、状态筛选与分页。</p>
 */
public class AdminListServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    /** 默认每页条数 */
    private static final int PAGE_SIZE = 10;

    private final AdminManageService adminManageService = new AdminManageServiceImpl();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.setCharacterEncoding("UTF-8");

        if (!AdminSupport.isSuperAdmin(request)) {
            AdminSupport.deny(request, response);
            return;
        }

        String keyword = request.getParameter("keyword");
        Integer role = parseInteger(request.getParameter("role"));
        Integer status = parseInteger(request.getParameter("status"));
        int pageNo = parseInt(request.getParameter("page"), 1);

        int total = adminManageService.count(keyword, role, status);
        int totalPages = total == 0 ? 1 : (total + PAGE_SIZE - 1) / PAGE_SIZE;
        // 页码双向兜底，避免手工改 URL 出现负数页码
        if (pageNo < 1) {
            pageNo = 1;
        }
        if (pageNo > totalPages) {
            pageNo = totalPages;
        }

        Admin current = AdminSupport.currentAdmin(request);
        List<Admin> admins = adminManageService.findPage(keyword, role, status, pageNo, PAGE_SIZE);
        List<AdminRow> rows = new ArrayList<AdminRow>();
        for (int i = 0; i < admins.size(); i++) {
            rows.add(new AdminRow(admins.get(i)));
        }

        request.setAttribute("adminRows", rows);
        request.setAttribute("keyword", keyword == null ? "" : keyword.trim());
        request.setAttribute("role", role == null ? "" : String.valueOf(role));
        request.setAttribute("status", status == null ? "" : String.valueOf(status));
        request.setAttribute("pageNo", Integer.valueOf(pageNo));
        request.setAttribute("totalPages", Integer.valueOf(totalPages));
        request.setAttribute("total", Integer.valueOf(total));
        request.setAttribute("currentAdminId", current == null ? Integer.valueOf(-1)
                : Integer.valueOf(current.getAdminId()));

        request.getRequestDispatcher("/WEB-INF/views/admin/adminList.jsp").forward(request, response);
    }

    private static Integer parseInteger(String text) {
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
