package com.library.web;

import com.library.dao.AdminDao;
import com.library.dao.impl.AdminDaoImpl;
import com.library.entity.Admin;
import com.library.util.DBUtil;
import com.library.util.MD5Util;
import com.library.util.SessionKeys;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import java.io.IOException;
import java.sql.Timestamp;

/**
 * 管理员登录 Servlet（A01）。
 *
 * <p>GET 转发到登录页，POST 校验账号密码后写入 Session 并跳转后台首页。
 * 路径 /admin-login 刻意放在 /admin/* 之外，否则会被 AdminAuthFilter 先拦下形成死循环。</p>
 */
public class AdminLoginServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    /** 登录页视图 */
    private static final String VIEW_LOGIN = "/adminLogin.jsp";

    /** 登录成功后的落地页 */
    private static final String PAGE_ADMIN_HOME = "/admin/book/list";

    private final AdminDao adminDao = new AdminDaoImpl();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        HttpSession session = request.getSession(false);
        if (session != null && session.getAttribute(SessionKeys.LOGIN_ADMIN) != null) {
            response.sendRedirect(request.getContextPath() + PAGE_ADMIN_HOME);
            return;
        }
        request.getRequestDispatcher(VIEW_LOGIN).forward(request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        String username = request.getParameter("username");
        String password = request.getParameter("password");

        if (username == null || username.trim().length() == 0) {
            forwardError(request, response, "请输入管理员账号", username);
            return;
        }
        if (password == null || password.length() == 0) {
            forwardError(request, response, "请输入密码", username);
            return;
        }

        Admin admin;
        try {
            admin = adminDao.findByUsername(username.trim());
        } catch (RuntimeException e) {
            forwardError(request, response, "数据库连接失败，请检查 db.properties 配置", username);
            return;
        } finally {
            // 登录查询用完即还，避免连接滞留在本线程
            DBUtil.close();
        }

        if (admin == null || !MD5Util.matches(password, admin.getPassword())) {
            forwardError(request, response, "账号或密码错误", username);
            return;
        }
        if (admin.getStatus() != 1) {
            forwardError(request, response, "该管理员账号已被禁用", username);
            return;
        }

        HttpSession session = request.getSession(true);
        session.setAttribute(SessionKeys.LOGIN_ADMIN, admin);

        try {
            adminDao.updateLastLoginTime(admin.getAdminId(), new Timestamp(System.currentTimeMillis()));
        } catch (RuntimeException ignore) {
            // 登录时间写入失败不影响登录本身
        } finally {
            DBUtil.close();
        }

        response.sendRedirect(request.getContextPath() + PAGE_ADMIN_HOME);
    }

    /**
     * 回填错误提示并转发回登录页。
     *
     * @param request  请求
     * @param response 响应
     * @param message  错误提示
     * @param username 回填的账号
     * @throws ServletException 转发失败
     * @throws IOException      转发失败
     */
    private void forwardError(HttpServletRequest request, HttpServletResponse response,
                              String message, String username) throws ServletException, IOException {
        request.setAttribute(SessionKeys.ERROR_MESSAGE, message);
        request.setAttribute("username", username);
        request.getRequestDispatcher(VIEW_LOGIN).forward(request, response);
    }
}
