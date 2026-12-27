package com.library.servlet.borrow;

import com.library.service.BorrowService;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;

/**
 * 我的借阅 / 我的预约列表页。URL：{@code /reader/myLoan}
 *
 * <p>另提供两个开发期扫描入口（组长 README 第 9 节：当前无调度器，需管理员手动触发），
 * 正式交付时应由 E 在管理端按钮调用 {@code BorrowService.scanOverdue()} /
 * {@code scanExpiredHolds()}：</p>
 * <ul>
 *   <li>{@code ?action=scanOverdue} —— 逾期扫描，把未还且过期的记录置 2-逾期</li>
 *   <li>{@code ?action=scanExpired} —— 到书保留过期扫描，置 4 并通知下一位</li>
 * </ul>
 */
public class MyLoanServlet extends BaseReaderServlet {

    private static final long serialVersionUID = 1L;

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        int readerId = currentReaderId(req);
        if (readerId <= 0) {
            render(req, resp, notLoggedIn());
            return;
        }

        BorrowService service = new BorrowService();
        String action = req.getParameter("action");
        if ("scanOverdue".equals(action)) {
            render(req, resp, service.scanOverdue());
            return;
        }
        if ("scanExpired".equals(action)) {
            render(req, resp, service.scanExpiredHolds());
            return;
        }

        req.setAttribute("reader", service.readerById(readerId));
        req.setAttribute("loans", service.myLoans(readerId, null, 1, 50));
        req.setAttribute("reservations", service.myReservations(readerId, null));
        req.getRequestDispatcher(VIEW_MY).forward(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        doGet(req, resp);
    }
}
