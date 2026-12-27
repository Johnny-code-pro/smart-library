package com.library.credit.controller;

import com.library.credit.bean.FinePageData;
import com.library.credit.service.BusinessException;
import com.library.credit.service.FineService;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import java.io.IOException;

public class FinesServlet extends HttpServlet {
    private final FineService fineService = new FineService();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.setCharacterEncoding("UTF-8");
        response.setCharacterEncoding("UTF-8");
        response.setHeader("Cache-Control", "no-store");

        HttpSession session = request.getSession();
        Object flashError = session.getAttribute("finesError");
        if (flashError != null) {
            session.removeAttribute("finesError");
            request.setAttribute("errorMessage", String.valueOf(flashError));
        }

        try {
            int readerId = DemoIdentitySupport.resolveReaderId(request);
            FinePageData data = fineService.load(readerId);
            request.setAttribute("pageData", data);
        } catch (BusinessException e) {
            request.setAttribute("errorMessage", e.getMessage());
        } catch (Exception e) {
            getServletContext().log("读取罚单页失败", e);
            request.setAttribute("errorMessage", "罚单信息读取失败，请检查数据库连接和初始化数据。");
        }
        request.getRequestDispatcher("/WEB-INF/views/module-d/fines.jsp").forward(request, response);
    }
}