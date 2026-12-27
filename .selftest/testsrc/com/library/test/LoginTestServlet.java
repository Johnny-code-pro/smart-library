package com.library.test;

import com.library.dao.impl.AdminDaoImpl;
import com.library.dao.impl.ReaderDaoImpl;
import com.library.util.SessionKeys;

import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import java.io.IOException;

/** 自测用：模拟登录把身份写进 Session。不属于生产代码。 */
public class LoginTestServlet extends HttpServlet {

    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        resp.setContentType("text/plain;charset=UTF-8");
        String role = req.getParameter("role");
        HttpSession session = req.getSession(true);
        if ("admin".equals(role)) {
            session.setAttribute(SessionKeys.LOGIN_ADMIN, new AdminDaoImpl().findByUsername("admin"));
            resp.getWriter().write("ok admin");
        } else if ("reader".equals(role)) {
            session.setAttribute(SessionKeys.LOGIN_READER, new ReaderDaoImpl().findByUsername("reader01"));
            resp.getWriter().write("ok reader");
        } else {
            session.invalidate();
            resp.getWriter().write("ok logout");
        }
    }
}
