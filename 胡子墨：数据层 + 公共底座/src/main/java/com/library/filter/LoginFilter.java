package com.library.filter;

import com.library.entity.Admin;
import com.library.entity.Reader;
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
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/**
 * 登录鉴权过滤器。
 *
 * <p>规则：</p>
 * <ol>
 *   <li>白名单路径（首页、登录页、登录提交、注册、静态资源、403、自检页）直接放行。</li>
 *   <li>Session 中存在 loginReader 或 loginAdmin 任一身份即视为已登录。</li>
 *   <li>未登录访问受保护路径：普通请求 302 跳登录页；AJAX 请求返回 401 与提示文本。</li>
 *   <li>已登录但只有管理员身份时，访问读者专属页前缀（readerOnlyPrefixes）返回 403。</li>
 * </ol>
 *
 * <p>Session 超时由 web.xml 的 session-config 统一控制（30 分钟），本类不重复设置。</p>
 */
public class LoginFilter implements Filter {

    /** 白名单：不需要登录即可访问的完整路径（相对 contextPath） */
    private static final Set<String> WHITE_LIST = new HashSet<String>(Arrays.asList(
            "/",
            "/index.jsp",
            "/login.jsp",
            "/register.jsp",
            "/login",
            "/register",
            "/register/send-code",
            "/logout",
            "/env-check",
            "/403.jsp",
            "/404.jsp",
            "/500.jsp",
            "/error.jsp",
            "/adminLogin.jsp",
            "/admin-login",
            "/todo.jsp"
    ));

    /** 白名单前缀：静态资源与上传封面 */
    private static final String[] WHITE_PREFIX = {
            "/static/", "/upload/", "/css/", "/js/", "/images/", "/favicon.ico", "/public/"
    };

    /** 读者专属页默认前缀，可在 web.xml 用 init-param readerOnlyPrefixes 覆盖（逗号分隔） */
    private static final String[] DEFAULT_READER_ONLY = {
            "/reader/", "/my/", "/borrow/my", "/reserve/my", "/module-d/"
    };

    /** 登录页，未登录时的跳转目标 */
    private String loginPage = "/login.jsp";

    /** 越权提示页 */
    private String denyPage = "/403.jsp";

    /** 读者专属页前缀 */
    private String[] readerOnlyPrefixes = DEFAULT_READER_ONLY;

    @Override
    public void init(FilterConfig filterConfig) throws ServletException {
        String login = filterConfig.getInitParameter("loginPage");
        if (login != null && login.trim().length() > 0) {
            this.loginPage = login.trim();
        }
        String deny = filterConfig.getInitParameter("denyPage");
        if (deny != null && deny.trim().length() > 0) {
            this.denyPage = deny.trim();
        }
        String prefixes = filterConfig.getInitParameter("readerOnlyPrefixes");
        if (prefixes != null && prefixes.trim().length() > 0) {
            String[] parts = prefixes.split(",");
            java.util.List<String> list = new java.util.ArrayList<String>();
            for (int i = 0; i < parts.length; i++) {
                String item = parts[i].trim();
                if (item.length() > 0) {
                    list.add(item);
                }
            }
            if (!list.isEmpty()) {
                this.readerOnlyPrefixes = list.toArray(new String[list.size()]);
            }
        }
    }

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest req = (HttpServletRequest) request;
        HttpServletResponse resp = (HttpServletResponse) response;

        String path = req.getRequestURI().substring(req.getContextPath().length());
        if (isWhiteListed(path)) {
            chain.doFilter(request, response);
            return;
        }

        HttpSession session = req.getSession(false);
        boolean hasReader = false;
        boolean hasAdmin = false;
        if (session != null) {
            Reader reader = (Reader) session.getAttribute(SessionKeys.LOGIN_READER);
            Admin admin = (Admin) session.getAttribute(SessionKeys.LOGIN_ADMIN);
            hasReader = (reader != null);
            hasAdmin = (admin != null);
        }

        if (hasReader || hasAdmin) {
            if (!hasReader && isReaderOnly(path)) {
                reject(req, resp, "该页面仅读者可访问");
                return;
            }
            chain.doFilter(request, response);
            return;
        }

        if (isAjax(req)) {
            resp.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            resp.setContentType("text/plain;charset=UTF-8");
            resp.getWriter().write("未登录或登录已超时，请重新登录");
            return;
        }

        resp.sendRedirect(req.getContextPath() + loginPage);
    }

    @Override
    public void destroy() {
        // 无资源需要释放
    }

    /**
     * 拦截请求：AJAX 返回 403 文本，普通请求 302 跳越权页。
     *
     * @param req     请求
     * @param resp    响应
     * @param message 提示文本
     * @throws IOException 输出失败
     */
    private void reject(HttpServletRequest req, HttpServletResponse resp, String message)
            throws IOException {
        resp.setStatus(HttpServletResponse.SC_FORBIDDEN);
        if (isAjax(req)) {
            resp.setContentType("text/plain;charset=UTF-8");
            resp.getWriter().write(message);
            return;
        }
        resp.sendRedirect(req.getContextPath() + denyPage);
    }

    private boolean isWhiteListed(String path) {
        if (path == null || path.length() == 0) {
            return true;
        }
        if (WHITE_LIST.contains(path)) {
            return true;
        }
        for (int i = 0; i < WHITE_PREFIX.length; i++) {
            if (path.startsWith(WHITE_PREFIX[i])) {
                return true;
            }
        }
        return false;
    }

    private boolean isReaderOnly(String path) {
        if (path == null) {
            return false;
        }
        for (int i = 0; i < readerOnlyPrefixes.length; i++) {
            if (path.startsWith(readerOnlyPrefixes[i])) {
                return true;
            }
        }
        return false;
    }

    private boolean isAjax(HttpServletRequest req) {
        String requestedWith = req.getHeader("X-Requested-With");
        if ("XMLHttpRequest".equalsIgnoreCase(requestedWith)) {
            return true;
        }
        String accept = req.getHeader("Accept");
        return accept != null && accept.indexOf("application/json") >= 0;
    }
}
