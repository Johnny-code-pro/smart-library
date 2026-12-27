package com.library.servlet.admin;

import com.library.entity.Admin;
import com.library.exception.BizException;
import com.library.service.AdminManageService;
import com.library.service.impl.AdminManageServiceImpl;
import com.library.util.AuthUtil;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;

/**
 * 管理员账号的写操作（模块 D）：新增/修改、启用停用、重置密码、删除。
 *
 * <p>URL 约定（全部 POST，仅超管可用）：</p>
 * <ul>
 *   <li>/admin/admin/save?adminId=（带 id 为修改，不带为新增）</li>
 *   <li>/admin/admin/status?adminId=x&amp;status=0|1</li>
 *   <li>/admin/admin/resetpwd?adminId=x&amp;newPassword=xxx</li>
 *   <li>/admin/admin/delete?adminId=x</li>
 * </ul>
 */
public class AdminActionServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    private final AdminManageService adminManageService = new AdminManageServiceImpl();

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.setCharacterEncoding("UTF-8");

        // 团队约定：管理员账号类操作统一用 AuthUtil 做超管校验，不通过直接 403 并 return
        if (!AuthUtil.requireSuperAdmin(request, response, AuthUtil.currentAdmin(request))) {
            return;
        }

        String uri = request.getRequestURI();
        Integer operatorId = AdminSupport.currentAdminId(request);
        String ip = AdminSupport.clientIp(request);

        try {
            if (uri != null && uri.endsWith("/status")) {
                handleStatus(request, response, operatorId, ip);
                return;
            }
            if (uri != null && uri.endsWith("/resetpwd")) {
                handleResetPassword(request, response, operatorId, ip);
                return;
            }
            if (uri != null && uri.endsWith("/delete")) {
                handleDelete(request, response, operatorId, ip);
                return;
            }
            handleSave(request, response, operatorId, ip);
        } catch (BizException e) {
            response.sendRedirect(AdminSupport.redirect(request, "/admin/admin/list", e.getMessage(), true));
        }
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        response.sendRedirect(request.getContextPath() + "/admin/admin/list");
    }

    /**
     * 新增或修改管理员资料。
     */
    private void handleSave(HttpServletRequest request, HttpServletResponse response,
                            Integer operatorId, String ip) throws IOException {
        Admin admin = new Admin();
        admin.setAdminId(parseInt(request.getParameter("adminId"), 0));
        admin.setUsername(request.getParameter("username"));
        admin.setRealName(request.getParameter("realName"));
        admin.setPhone(request.getParameter("phone"));
        admin.setRole(parseInt(request.getParameter("role"), 1));
        admin.setStatus(1);

        if (admin.getAdminId() > 0) {
            adminManageService.updateProfile(admin, operatorId, ip);
            response.sendRedirect(AdminSupport.redirect(request, "/admin/admin/list",
                    "已更新管理员 " + admin.getUsername() + " 的资料", false));
        } else {
            String password = request.getParameter("password");
            adminManageService.create(admin, password, operatorId, ip);
            response.sendRedirect(AdminSupport.redirect(request, "/admin/admin/list",
                    "已新增管理员 " + admin.getUsername()
                            + "（初始密码已按 MD5 入库）", false));
        }
    }

    /**
     * 启用 / 停用账号。
     */
    private void handleStatus(HttpServletRequest request, HttpServletResponse response,
                              Integer operatorId, String ip) throws IOException {
        int adminId = parseInt(request.getParameter("adminId"), 0);
        int status = parseInt(request.getParameter("status"), 1);
        adminManageService.changeStatus(adminId, status, operatorId, ip);
        response.sendRedirect(AdminSupport.redirect(request, "/admin/admin/list",
                status == 1 ? "账号已启用" : "账号已停用", false));
    }

    /**
     * 重置密码。
     */
    private void handleResetPassword(HttpServletRequest request, HttpServletResponse response,
                                     Integer operatorId, String ip) throws IOException {
        int adminId = parseInt(request.getParameter("adminId"), 0);
        String newPassword = request.getParameter("newPassword");
        adminManageService.resetPassword(adminId, newPassword, operatorId, ip);
        response.sendRedirect(AdminSupport.redirect(request, "/admin/admin/list",
                "密码已重置，请通知本人使用新密码登录", false));
    }

    /**
     * 删除账号。
     */
    private void handleDelete(HttpServletRequest request, HttpServletResponse response,
                              Integer operatorId, String ip) throws IOException {
        int adminId = parseInt(request.getParameter("adminId"), 0);
        adminManageService.delete(adminId, operatorId, ip);
        response.sendRedirect(AdminSupport.redirect(request, "/admin/admin/list", "账号已删除", false));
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
