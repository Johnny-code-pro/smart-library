package com.library.servlet.borrow;

import com.library.entity.Reader;
import com.library.service.BizResult;
import com.library.service.BorrowService;
import com.library.util.SessionKeys;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import java.io.IOException;

/**
 * 借阅模块 Servlet 公共基类：登录态解析、参数解析、结果页转发。
 *
 * <p><b>登录态已对齐组长规范</b>：统一读 {@link SessionKeys#LOGIN_READER}，
 * 其中存放 {@link Reader} 对象（由 B 的登录页 / 本地自测页写入）。
 * 同时兼容早期直接放 {@code readerId} / {@code cardNo} 的写法，保证 B 未完成也能联调。</p>
 *
 * <p>组长的 {@code LoginFilter} 已随 web.xml 恢复，未登录访问 {@code /reader/*} 会跳
 * {@code /login.jsp}。因此本地自测请先访问白名单路径
 * {@code /static/dev-login.jsp} 建立登录态，再进入借还页面；
 * {@code ?debugReaderId=1} 仅作为 Filter 未启用时的兜底。</p>
 *
 * <p>基类不含任何 SQL，也不持有 Connection。</p>
 */
public abstract class BaseReaderServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    protected static final String VIEW_RESULT = "/WEB-INF/views/borrow/result.jsp";
    protected static final String VIEW_MY = "/WEB-INF/views/borrow/myBorrow.jsp";
    protected static final String VIEW_ENTRY = "/WEB-INF/views/borrow/borrowEntry.jsp";

    /** 解析当前登录读者主键，未登录返回 0。 */
    protected int currentReaderId(HttpServletRequest req) {
        HttpSession session = req.getSession(false);
        if (session != null) {
            // 1) 组长规范：loginReader -> com.library.entity.Reader
            Object login = session.getAttribute(SessionKeys.LOGIN_READER);
            if (login instanceof Reader) {
                int id = ((Reader) login).getReaderId();
                if (id > 0) {
                    return id;
                }
            } else if (login instanceof Number) {
                return ((Number) login).intValue();
            } else if (login != null) {
                try {
                    return Integer.parseInt(login.toString().trim());
                } catch (NumberFormatException ignore) {
                    // 继续尝试兼容键
                }
            }

            // 2) 兼容 B 早期直接放 readerId 的写法
            Object v = session.getAttribute("readerId");
            if (v instanceof Number) {
                return ((Number) v).intValue();
            }
            if (v != null) {
                try {
                    return Integer.parseInt(v.toString().trim());
                } catch (NumberFormatException ignore) {
                    // 继续尝试 cardNo
                }
            }

            // 3) 兼容只放借书证号的写法，反查 reader_id
            Object card = session.getAttribute("cardNo");
            if (card != null && card.toString().trim().length() > 0) {
                int id = new BorrowService().resolveReaderId(card.toString().trim());
                if (id > 0) {
                    return id;
                }
            }
        }

        // 4) 开发期兜底：仅在 LoginFilter 未部署时有效
        String debug = req.getParameter("debugReaderId");
        if (debug != null && debug.matches("\\d+")) {
            return Integer.parseInt(debug);
        }
        return 0;
    }

    protected BizResult notLoggedIn() {
        return BizResult.fail("NOT_LOGIN",
                "请先登录。本地自测可先访问 /static/dev-login.jsp 建立登录态；"
                        + "若 LoginFilter 未部署，也可在 URL 追加 ?debugReaderId=1 模拟 R20250001");
    }

    /** 统一把 BizResult 转发到结果页，失败也显示中文提示而不是 Tomcat 500。 */
    protected void render(HttpServletRequest req, HttpServletResponse resp, BizResult result)
            throws ServletException, IOException {
        req.setAttribute("result", result);
        req.getRequestDispatcher(VIEW_RESULT).forward(req, resp);
    }

    /** 安全解析正整数参数，非法返回 0。 */
    protected int intParam(HttpServletRequest req, String name) {
        String v = req.getParameter(name);
        if (v == null || !v.matches("\\d+")) {
            return 0;
        }
        try {
            return Integer.parseInt(v);
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
