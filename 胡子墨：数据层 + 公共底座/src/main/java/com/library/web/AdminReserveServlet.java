package com.library.web;

import com.library.dao.ReservationDao;
import com.library.dao.impl.ReservationDaoImpl;
import com.library.entity.Reservation;
import com.library.service.BizResult;
import com.library.service.ReservationQueueService;
import com.library.util.DBUtil;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;

/**
 * 预约队列管理（A08）。
 *
 * <ul>
 *   <li>GET  /admin/reserve/list?status=0&pageNo=1 —— 按状态分页查看队列</li>
 *   <li>POST /admin/reserve/list action=notify|expire|cancel|take —— 四种队列操作</li>
 * </ul>
 *
 * <p>状态口径沿用借阅模块 BorrowRules：0 等待、1 到书待取、2 已取书、3 已取消、4 已过期。
 * 具体业务处理在 {@link ReservationQueueService}，本类只做参数校验与页面跳转。</p>
 */
public class AdminReserveServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    /** 每页条数 */
    private static final int PAGE_SIZE = 15;

    private final ReservationDao reservationDao = new ReservationDaoImpl();
    private final ReservationQueueService queueService = new ReservationQueueService();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.setCharacterEncoding("UTF-8");
        showList(request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.setCharacterEncoding("UTF-8");
        String action = trim(request.getParameter("action"));
        int reserveId = parseInt(request.getParameter("reserveId"));
        Integer statusParam = Integer.valueOf(parseInt(request.getParameter("status")));

        if (reserveId <= 0) {
            redirect(request, response, statusParam, "预约ID不合法", true);
            return;
        }

        BizResult result;
        if ("notify".equals(action)) {
            result = queueService.notifyReady(reserveId, "管理员标记");
        } else if ("expire".equals(action)) {
            result = queueService.expireNow(reserveId);
        } else if ("cancel".equals(action)) {
            result = queueService.cancelByAdmin(reserveId);
        } else if ("take".equals(action)) {
            result = queueService.takeByAdmin(reserveId);
        } else {
            redirect(request, response, statusParam, "未知操作：" + action, true);
            return;
        }
        redirect(request, response, statusParam, result.getMessage(), !result.isSuccess());
    }

    /**
     * 渲染队列列表。
     *
     * @param request  请求
     * @param response 响应
     * @throws ServletException 转发失败
     * @throws IOException      转发失败
     */
    private void showList(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        String statusText = trim(request.getParameter("status"));
        Integer status = null;
        if (statusText.length() > 0 && !"all".equals(statusText)) {
            status = Integer.valueOf(parseInt(statusText));
            if (status.intValue() < 0 || status.intValue() > 4) {
                status = null;
            }
        }
        int pageNo = parseInt(request.getParameter("pageNo"));
        if (pageNo <= 0) {
            pageNo = 1;
        }

        try {
            List<Reservation> list = reservationDao.findPage(null, status, pageNo, PAGE_SIZE);
            int total = reservationDao.count(null, status);
            int pageCount = (total + PAGE_SIZE - 1) / PAGE_SIZE;

            request.setAttribute("list", list);
            request.setAttribute("total", Integer.valueOf(total));
            request.setAttribute("pageNo", Integer.valueOf(pageNo));
            request.setAttribute("pageCount", Integer.valueOf(Math.max(1, pageCount)));
            request.setAttribute("status", statusText.length() == 0 ? "all" : statusText);
            request.setAttribute("waitingCount", Integer.valueOf(
                    reservationDao.count(null, Integer.valueOf(0))));
            request.setAttribute("notifiedCount", Integer.valueOf(
                    reservationDao.count(null, Integer.valueOf(1))));
            request.setAttribute("msg", request.getParameter("msg"));
            request.setAttribute("err", request.getParameter("err"));
        } finally {
            DBUtil.close();
        }
        request.getRequestDispatcher("/WEB-INF/views/admin/reserveQueue.jsp").forward(request, response);
    }

    /**
     * 操作完成后跳回列表，提示走 URL 参数避免刷新重复提交。
     *
     * @param request  请求
     * @param response 响应
     * @param status   当前筛选状态
     * @param message  提示
     * @param isError  是否错误
     * @throws IOException 重定向失败
     */
    private void redirect(HttpServletRequest request, HttpServletResponse response,
                          Integer status, String message, boolean isError) throws IOException {
        StringBuilder url = new StringBuilder(request.getContextPath())
                .append("/admin/reserve/list?status=")
                .append(status == null ? "all" : status.toString());
        url.append(isError ? "&err=" : "&msg=");
        url.append(java.net.URLEncoder.encode(message == null ? "" : message, "UTF-8"));
        response.sendRedirect(url.toString());
    }

    /**
     * 去空白，null 安全。
     *
     * @param value 原值
     * @return 处理后的字符串
     */
    private String trim(String value) {
        return value == null ? "" : value.trim();
    }

    /**
     * 字符串转整数，非法返回 0。
     *
     * @param value 原值
     * @return 整数
     */
    private int parseInt(String value) {
        if (value == null) {
            return 0;
        }
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}