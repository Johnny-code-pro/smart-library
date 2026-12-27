package com.library.credit.controller;

import com.library.credit.bean.CreditPageData;
import com.library.credit.service.BusinessException;
import com.library.credit.service.CreditService;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;

public class CreditServlet extends HttpServlet {
    private final CreditService creditService = new CreditService();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.setCharacterEncoding("UTF-8");
        response.setCharacterEncoding("UTF-8");
        response.setHeader("Cache-Control", "no-store");
        try {
            int readerId = DemoIdentitySupport.resolveReaderId(request);
            CreditPageData data = creditService.load(readerId);
            request.setAttribute("pageData", data);
        } catch (BusinessException e) {
            request.setAttribute("errorMessage", e.getMessage());
        } catch (Exception e) {
            getServletContext().log("读取信用分页失败", e);
            request.setAttribute("errorMessage", "信用信息读取失败，请检查数据库连接和初始化数据。");
        }
        request.getRequestDispatcher("/WEB-INF/views/module-d/credit.jsp").forward(request, response);
    }
}