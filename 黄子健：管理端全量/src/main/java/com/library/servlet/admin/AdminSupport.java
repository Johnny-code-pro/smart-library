package com.library.servlet.admin;

import com.library.entity.Admin;
import com.library.util.AuthUtil;
import com.library.util.SessionKeys;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;

/**
 * 管理端 Servlet 公用小工具：取当前管理员、取客户端IP、拼装带参数的重定向地址。
 *
 * <p>当前管理员由 AdminAuthFilter 写入 request 属性，此处只做空值保护，
 * 不在 Servlet 里重复鉴权；仅「仅超管可见」的模块（管理员管理）额外做超管判定，
 * 判定逻辑统一复用数据层提供的 {@link com.library.util.AuthUtil}。</p>
 */
public final class AdminSupport {

    private AdminSupport() {
    }

    /**
     * 取当前登录管理员。
     *
     * @param request 当前请求
     * @return 管理员对象，未登录或过滤器未写入时返回 null
     */
    public static Admin currentAdmin(HttpServletRequest request) {
        Object value = request.getAttribute(SessionKeys.CURRENT_ADMIN);
        return value instanceof Admin ? (Admin) value : null;
    }

    /**
     * 判断当前登录管理员是否为超级管理员（复用 AuthUtil 的口径，避免两处判断不一致）。
     *
     * @param request 当前请求
     * @return 超管返回 true，未登录或普通管理员返回 false
     */
    public static boolean isSuperAdmin(HttpServletRequest request) {
        return AuthUtil.isSuperAdmin(currentAdmin(request));
    }

    /**
     * 无权访问：转发到 403 页（账号管理模块只有超管能进）。
     *
     * @param request  当前请求
     * @param response 当前响应
     * @throws ServletException 转发失败
     * @throws IOException      IO 异常
     */
    public static void deny(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.getRequestDispatcher("/403.jsp").forward(request, response);
    }

    /**
     * 取当前管理员ID，用于写操作日志。
     *
     * @param request 当前请求
     * @return 管理员ID，取不到返回 null
     */
    public static Integer currentAdminId(HttpServletRequest request) {
        Admin admin = currentAdmin(request);
        return admin == null ? null : Integer.valueOf(admin.getAdminId());
    }

    /**
     * 取客户端IP，兼容反向代理场景。
     *
     * @param request 当前请求
     * @return IP 字符串，最长 50 字符
     */
    public static String clientIp(HttpServletRequest request) {
        String ip = request.getHeader("X-Forwarded-For");
        if (ip != null && ip.trim().length() > 0) {
            int comma = ip.indexOf(',');
            ip = comma > 0 ? ip.substring(0, comma) : ip;
        } else {
            ip = request.getRemoteAddr();
        }
        if (ip == null) {
            return null;
        }
        ip = ip.trim();
        return ip.length() > 50 ? ip.substring(0, 50) : ip;
    }

    /**
     * 拼装重定向地址，自动 URL 编码 msg。
     *
     * @param request 当前请求，用于取 contextPath
     * @param path    应用内路径，以 / 开头
     * @param msg     提示信息，可为 null
     * @param isError true 时以 err 参数传递，页面按红色样式展示
     * @return 可直接 sendRedirect 的地址
     */
    public static String redirect(HttpServletRequest request, String path, String msg, boolean isError) {
        StringBuilder sb = new StringBuilder(request.getContextPath()).append(path);
        if (msg != null && msg.length() > 0) {
            sb.append(path.indexOf('?') >= 0 ? '&' : '?');
            sb.append(isError ? "err=" : "msg=").append(encode(msg));
        }
        return sb.toString();
    }

    private static String encode(String text) {
        try {
            return URLEncoder.encode(text, "UTF-8");
        } catch (UnsupportedEncodingException e) {
            return "";
        }
    }
}