package com.library.util;

import com.library.entity.Admin;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;

/**
 * 权限细分工具。
 *
 * <p>{@code AdminAuthFilter} 只判断「是不是管理员」，不区分超管与普通管理员。
 * 涉及到【管理员账号管理】这类只有超级管理员能做的操作，请在每个 Servlet 的
 * 业务处理之前调用本类的方法做二次校验。</p>
 *
 * <p>也可在 JSP 里用表达式语言控制菜单显示：</p>
 * <pre>
 * &lt;c:if test="\${sessionScope.loginAdmin.role == 0}"&gt; 管理员管理菜单 &lt;/c:if&gt;
 * </pre>
 */
public final class AuthUtil {

    /** 超级管理员角色值 */
    public static final int ROLE_SUPER_ADMIN = 0;

    /** 普通管理员角色值 */
    public static final int ROLE_ADMIN = 1;

    private AuthUtil() {
    }

    /**
     * 判断是否为超级管理员。
     *
     * @param admin 当前登录管理员，可为 null
     * @return true 表示超级管理员
     */
    public static boolean isSuperAdmin(Admin admin) {
        return admin != null && admin.getRole() == ROLE_SUPER_ADMIN;
    }

    /**
     * 从 Session 中取当前管理员。
     *
     * @param request 请求
     * @return 管理员对象，未登录返回 null
     */
    public static Admin currentAdmin(HttpServletRequest request) {
        if (request == null || request.getSession(false) == null) {
            return null;
        }
        return (Admin) request.getSession(false).getAttribute(SessionKeys.LOGIN_ADMIN);
    }

    /**
     * 要求当前操作者是超级管理员，不满足时直接输出错误并返回 false。
     * 调用方拿到 false 后应立即 return，不要再往下执行业务。
     *
     * @param request  请求
     * @param response 响应
     * @param admin    当前管理员，可传 {@link #currentAdmin(HttpServletRequest)} 的结果
     * @return true 表示校验通过
     * @throws IOException 输出失败
     */
    public static boolean requireSuperAdmin(HttpServletRequest request,
                                            HttpServletResponse response,
                                            Admin admin) throws IOException {
        if (isSuperAdmin(admin)) {
            return true;
        }
        response.setStatus(HttpServletResponse.SC_FORBIDDEN);
        response.setContentType("text/plain;charset=UTF-8");
        response.getWriter().write("该操作仅超级管理员可执行");
        return false;
    }

    /**
     * 要求当前读者只能操作自己的数据，防止改 URL 里的 id 越权读取他人借阅/罚金。
     *
     * @param sessionReaderId Session 中的读者ID
     * @param targetReaderId  请求参数里的读者ID
     * @return true 表示是本人
     */
    public static boolean isSelf(int sessionReaderId, int targetReaderId) {
        return sessionReaderId == targetReaderId;
    }
}
