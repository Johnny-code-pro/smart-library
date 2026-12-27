package com.library.servlet.admin;

import com.library.exception.BizException;
import com.library.service.ReaderManageService;
import com.library.service.impl.ReaderManageServiceImpl;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;

/**
 * 读者的写操作（模块 D）：冻结/解冻、信用分调整、删除。
 *
 * <p>URL 约定：</p>
 * <ul>
 *   <li>/admin/reader/freeze?readerId=x&amp;action=freeze|unfreeze</li>
 *   <li>/admin/reader/credit?readerId=x&amp;delta=±n&amp;reason=xxx</li>
 *   <li>/admin/reader/delete?readerId=x</li>
 * </ul>
 * <p>全部 POST 提交，处理完以 PRG 方式重定向回列表页，刷新不会重复提交。</p>
 */
public class ReaderActionServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    private final ReaderManageService readerManageService = new ReaderManageServiceImpl();

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        handle(request, response);
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        // 写操作不接 GET，避免被预取或误点链接触发
        response.sendRedirect(request.getContextPath() + "/admin/reader/list");
    }

    private void handle(HttpServletRequest request, HttpServletResponse response) throws IOException {
        request.setCharacterEncoding("UTF-8");

        String uri = request.getRequestURI();
        int readerId = parseInt(request.getParameter("readerId"), 0);
        if (readerId <= 0) {
            response.sendRedirect(AdminSupport.redirect(request, "/admin/reader/list", "读者ID不合法", true));
            return;
        }
        Integer operatorId = AdminSupport.currentAdminId(request);
        String ip = AdminSupport.clientIp(request);

        try {
            if (uri != null && uri.endsWith("/credit")) {
                handleCredit(request, response, readerId, operatorId, ip);
                return;
            }
            if (uri != null && uri.endsWith("/delete")) {
                readerManageService.delete(readerId, operatorId, ip);
                response.sendRedirect(AdminSupport.redirect(request, "/admin/reader/list", "已删除该读者", false));
                return;
            }
            handleFreeze(request, response, readerId, operatorId, ip);
        } catch (BizException e) {
            response.sendRedirect(AdminSupport.redirect(request, "/admin/reader/list", e.getMessage(), true));
        }
    }

    /**
     * 冻结 / 解冻。
     */
    private void handleFreeze(HttpServletRequest request, HttpServletResponse response,
                              int readerId, Integer operatorId, String ip) throws IOException {
        String action = request.getParameter("action");
        boolean toUnfreeze = "unfreeze".equals(action);
        if (toUnfreeze) {
            readerManageService.unfreeze(readerId, operatorId, ip);
            response.sendRedirect(AdminSupport.redirect(request, "/admin/reader/list", "已解冻该读者", false));
        } else {
            readerManageService.freeze(readerId, operatorId, ip);
            response.sendRedirect(AdminSupport.redirect(request, "/admin/reader/list", "已冻结该读者", false));
        }
    }

    /**
     * 信用分手工调整。
     */
    private void handleCredit(HttpServletRequest request, HttpServletResponse response,
                              int readerId, Integer operatorId, String ip) throws IOException {
        int delta = parseInt(request.getParameter("delta"), Integer.MIN_VALUE);
        if (delta == Integer.MIN_VALUE) {
            throw new BizException("请填写要增减的分数，例如 +5 或 -10");
        }
        String reason = request.getParameter("reason");
        int after = readerManageService.adjustCredit(readerId, delta, reason, operatorId, ip);
        StringBuilder msg = new StringBuilder("信用分已调整为 ").append(after).append(" 分");
        if (after < 60) {
            msg.append("；低于 60 分，该读者已自动冻结，借书会被拒绝");
        }
        response.sendRedirect(AdminSupport.redirect(request, "/admin/reader/list", msg.toString(), false));
    }

    private static int parseInt(String text, int defaultValue) {
        if (text == null || text.trim().length() == 0) {
            return defaultValue;
        }
        try {
            return Integer.parseInt(text.trim());
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }
}
