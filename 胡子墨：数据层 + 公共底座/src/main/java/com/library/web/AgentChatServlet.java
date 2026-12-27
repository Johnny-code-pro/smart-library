package com.library.web;

import com.library.entity.Reader;
import com.library.service.agent.AgentGuard;
import com.library.service.agent.LibraryAgentService;
import com.library.util.JsonUtil;
import com.library.util.SessionKeys;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import java.io.IOException;
import java.io.PrintWriter;

/**
 * 图书馆助手对话接口：POST /agent/chat。
 *
 * <p>请求参数：message（必填）。身份从 Session 推断：
 * 有 loginReader 按读者视角，只有 loginAdmin 按管理员视角。</p>
 *
 * <p>响应统一为 UTF-8 JSON：{"ok":true,"source":"ai|rule","reply":"..."}。</p>
 *
 * <p>该路径不在 LoginFilter 白名单内，因此未登录访问会拿到 401（AJAX 语义），
 * 不会泄露任何馆藏与借阅数据。</p>
 */
public class AgentChatServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    private final LibraryAgentService agentService = new LibraryAgentService();

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.setCharacterEncoding("UTF-8");
        response.setContentType("application/json;charset=UTF-8");
        response.setHeader("Cache-Control", "no-store");

        PrintWriter out = response.getWriter();
        try {
            String message = request.getParameter("message");
            if (message == null || message.trim().length() == 0) {
                response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                out.write(JsonUtil.fail("请输入问题内容"));
                return;
            }

            // 1) 话题与长度：明显无关的问题不送去模型，省调用也省费用
            String reject = AgentGuard.rejectReason(message);
            if (reject != null) {
                out.write(JsonUtil.fail(reject));
                return;
            }

            HttpSession session = request.getSession(false);

            // 2) 限流：单会话每分钟 10 次、每天 200 次；单 IP 每分钟 30 次
            String sessionKey = session == null ? null : session.getId();
            String ip = clientIp(request);
            String limited = AgentGuard.allow(sessionKey, ip);
            if (limited != null) {
                response.setStatus(429);
                out.write(JsonUtil.fail(limited));
                return;
            }

            Reader reader = null;
            boolean admin = false;
            if (session != null) {
                Object readerObj = session.getAttribute(SessionKeys.LOGIN_READER);
                if (readerObj instanceof Reader) {
                    reader = (Reader) readerObj;
                }
                Object adminObj = session.getAttribute(SessionKeys.LOGIN_ADMIN);
                admin = adminObj != null;
            }

            long start = System.currentTimeMillis();
            LibraryAgentService.AgentReply reply = agentService.answer(message, reader, admin);
            long elapsed = System.currentTimeMillis() - start;

            AgentGuard.log(reader != null ? reader.getRealName() : (admin ? "管理员" : "未登录"),
                    ip, message, reply.getSource(), elapsed);
            out.write(JsonUtil.okReply(reply.getText(), reply.getSource()));
        } catch (RuntimeException e) {
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            out.write(JsonUtil.fail("助手暂时不可用，请稍后再试"));
        } finally {
            out.flush();
        }
    }

    /**
     * 取客户端 IP，兼容 nginx 反代（X-Forwarded-For 取第一段）。
     *
     * @param request 请求
     * @return IP 文本
     */
    private String clientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && forwarded.trim().length() > 0) {
            int comma = forwarded.indexOf(',');
            return (comma > 0 ? forwarded.substring(0, comma) : forwarded).trim();
        }
        String real = request.getHeader("X-Real-IP");
        if (real != null && real.trim().length() > 0) {
            return real.trim();
        }
        return request.getRemoteAddr();
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        response.setContentType("application/json;charset=UTF-8");
        response.setStatus(HttpServletResponse.SC_METHOD_NOT_ALLOWED);
        PrintWriter out = response.getWriter();
        out.write(JsonUtil.fail("请用 POST 提交问题"));
        out.flush();
    }
}