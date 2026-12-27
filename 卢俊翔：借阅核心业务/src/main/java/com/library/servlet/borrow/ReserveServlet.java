package com.library.servlet.borrow;

import com.library.service.BizResult;
import com.library.service.BorrowService;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;

/**
 * F07 预约与取消。URL：{@code /reader/reserve}
 * <ul>
 *   <li>POST action=reserve，参数 bookId —— 预约排队</li>
 *   <li>POST action=cancel，参数 reserveId —— 取消预约</li>
 * </ul>
 */
public class ReserveServlet extends BaseReaderServlet {

    private static final long serialVersionUID = 1L;

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        req.setCharacterEncoding("UTF-8");
        int readerId = currentReaderId(req);
        if (readerId <= 0) {
            render(req, resp, notLoggedIn());
            return;
        }
        String action = req.getParameter("action");
        int bookId = intParam(req, "bookId");
        int reserveId = intParam(req, "reserveId");
        BorrowService service = new BorrowService();
        BizResult result;

        if ("cancel".equals(action)) {
            if (reserveId <= 0) {
                result = BizResult.fail("BAD_PARAM", "缺少 reserveId 参数");
            } else {
                result = service.cancelReservation(reserveId, readerId);
            }
        } else {
            if (bookId <= 0) {
                result = BizResult.fail("BAD_PARAM", "缺少 bookId 参数");
            } else {
                result = service.reserve(readerId, bookId);
            }
        }
        render(req, resp, result);
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        render(req, resp, BizResult.fail("METHOD_NOT_ALLOWED", "预约/取消请使用 POST 提交"));
    }
}
