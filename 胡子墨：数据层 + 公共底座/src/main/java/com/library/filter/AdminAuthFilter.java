package com.library.filter;

import com.library.entity.Admin;
import com.library.util.SessionKeys;

import javax.servlet.Filter;
import javax.servlet.FilterChain;
import javax.servlet.FilterConfig;
import javax.servlet.ServletException;
import javax.servlet.ServletRequest;
import javax.servlet.ServletResponse;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import java.io.IOException;

/**
 * 管理员权限过滤器，只挂在 /admin/* 上。
 *
 * <p>规则：</p>
 * <ol>
 *   <li>Session 无 loginAdmin：读者越权访问后台，403 跳越权页。</li>
 *   <li>admin.status != 1（账号被禁用）：清空登录态并拒绝。</li>
 *   <li>通过后把管理员对象放入 request 属性 currentAdmin，供 JSP 显示。</li>
 * </ol>
 */
public class AdminAuthFilter implements Filter {

    /** 无权访问提示页 */
    private String denyPage = "/403.jsp";

    @Override
    public void init(FilterConfig filterConfig) throws ServletException {
        String value = filterConfig.getInitParameter("denyPage");
        if (value != null && value.trim().length() > 0) {
            this.denyPage = value.trim();
        }
    }

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest req = (HttpServletRequest) request;
        HttpServletResponse resp = (HttpServletResponse) response;

        HttpSession session = req.getSession(false);
        Admin admin = null;
        if (session != null) {
            admin = (Admin) session.getAttribute(SessionKeys.LOGIN_ADMIN);
        }

        if (admin == null) {
            deny(req, resp, "该页面仅管理员可访问");
            return;
        }

        if (admin.getStatus() != 1) {
            session.removeAttribute(SessionKeys.LOGIN_ADMIN);
            deny(req, resp, "管理员账号已被禁用");
            return;
        }

        req.setAttribute(SessionKeys.CURRENT_ADMIN, admin);
        chain.doFilter(request, response);
    }

    @Override
    public void destroy() {
        // 无资源需要释放
    }

    private void deny(HttpServletRequest req, HttpServletResponse resp, String message)
            throws IOException {
        resp.setStatus(HttpServletResponse.SC_FORBIDDEN);
        if ("XMLHttpRequest".equalsIgnoreCase(req.getHeader("X-Requested-With"))) {
            resp.setContentType("text/plain;charset=UTF-8");
            resp.getWriter().write(message);
            return;
        }
        req.getSession(true).setAttribute(SessionKeys.ERROR_MESSAGE, message);
        resp.sendRedirect(req.getContextPath() + denyPage);
    }
}
