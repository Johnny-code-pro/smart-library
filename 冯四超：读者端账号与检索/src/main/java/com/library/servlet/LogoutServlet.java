package com.library.servlet;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import java.io.IOException;

/**
 * 读者退出登录（F02）。
 *
 * <p>销毁整个 Session 而不是只移除登录属性，保证退出后浏览器回退也不能再访问受保护页面。</p>
 *
 * <p>映射写在 web.xml，不使用 {@code @WebServlet} 注解（组内约定）。</p>
 */
public class LogoutServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    /** 退出后的落地页 */
    private static final String PAGE_LOGIN = "/login?logout=1";

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        HttpSession session = req.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        resp.sendRedirect(req.getContextPath() + PAGE_LOGIN);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        doGet(req, resp);
    }
}
