package com.library.credit.controller;

import com.library.credit.bean.PaymentResult;
import com.library.credit.service.BusinessException;
import com.library.credit.service.PaymentService;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;

public class PayServlet extends HttpServlet {
    private final PaymentService paymentService = new PaymentService();

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.setCharacterEncoding("UTF-8");
        response.setCharacterEncoding("UTF-8");

        try {
            int penaltyId = Integer.parseInt(request.getParameter("penaltyId"));
            String paymentMethod = request.getParameter("paymentMethod");
            int readerId = DemoIdentitySupport.resolveReaderId(request);
            PaymentResult result = paymentService.pay(readerId, penaltyId, paymentMethod);
            request.getSession().setAttribute("paymentResult", result);
            redirect(response, request.getContextPath() + "/module-d/payment-result");
        } catch (NumberFormatException e) {
            redirectWithError(request, response, "罚单参数无效。");
        } catch (BusinessException e) {
            redirectWithError(request, response, e.getMessage());
        } catch (Exception e) {
            getServletContext().log("模拟支付失败", e);
            redirectWithError(request, response, "支付失败，请检查数据库连接后重试。");
        }
    }

    private void redirectWithError(HttpServletRequest request, HttpServletResponse response,
                                   String message) throws IOException {
        request.getSession().setAttribute("finesError", message);
        redirect(response, request.getContextPath() + "/module-d/fines");
    }

    private void redirect(HttpServletResponse response, String location) throws IOException {
        response.setStatus(HttpServletResponse.SC_SEE_OTHER);
        response.setHeader("Location", location);
    }
}