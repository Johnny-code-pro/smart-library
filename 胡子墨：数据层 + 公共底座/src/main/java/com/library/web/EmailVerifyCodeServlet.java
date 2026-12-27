package com.library.web;

import com.library.util.EmailVerifyUtil;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.PrintWriter;

/**
 * 注册页「发送邮箱验证码」接口（辅助功能）。
 *
 * <p>请求：POST /register/send-code，参数 email。
 * 响应：JSON，仅包含 ok 与 message；验证码绝不返回页面</p>
 *
 * <p>响应只包含 ok 与 message。验证码绝不返回浏览器；必须配置真实 SMTP 发件账号才能发码。</p>
 */
public class EmailVerifyCodeServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        response.setContentType("application/json;charset=UTF-8");
        PrintWriter out = response.getWriter();

        String email = request.getParameter("email");
        EmailVerifyUtil.IssueResult result = EmailVerifyUtil.issue(request.getSession(true), email);

        StringBuilder json = new StringBuilder(160);
        json.append("{\"ok\":").append(result.isOk());
        json.append(",\"message\":\"").append(escape(result.getMessage())).append('"');
        json.append('}');

        out.write(json.toString());
        out.flush();
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        response.setStatus(HttpServletResponse.SC_METHOD_NOT_ALLOWED);
        response.setContentType("text/plain;charset=UTF-8");
        response.getWriter().write("请使用 POST 请求获取验证码");
    }

    /**
     * 转义 JSON 字符串里的双引号与反斜杠，并处理 null。
     *
     * @param text 原文
     * @return 转义后的文本
     */
    private String escape(String text) {
        if (text == null) {
            return "";
        }
        return text.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
