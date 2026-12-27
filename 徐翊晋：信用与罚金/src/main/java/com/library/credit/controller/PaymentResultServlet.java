package com.library.credit.controller;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;

public class PaymentResultServlet extends HttpServlet {
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.setCharacterEncoding("UTF-8");
        response.setCharacterEncoding("UTF-8");
        response.setHeader("Cache-Control", "no-store");

        Object result = request.getSession().getAttribute("paymentResult");
        if (result == null) {
            request.setAttribute("errorMessage", "尚未完成模拟支付。请先选择一笔未缴罚单进行支付。");
        } else {
            request.setAttribute("paymentResult", result);
        }
        request.getRequestDispatcher("/WEB-INF/views/module-d/payment-result.jsp").forward(request, response);
    }
}