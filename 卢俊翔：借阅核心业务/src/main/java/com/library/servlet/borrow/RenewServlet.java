package com.library.servlet.borrow;

import com.library.service.BizResult;
import com.library.service.BorrowService;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;

/** F06 续借。URL：{@code /reader/renew}，POST 参数 borrowId。 */
public class RenewServlet extends BaseReaderServlet {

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
        int borrowId = intParam(req, "borrowId");
        if (borrowId <= 0) {
            render(req, resp, BizResult.fail("BAD_PARAM", "缺少 borrowId 参数"));
            return;
        }
        render(req, resp, new BorrowService().renew(borrowId, readerId, "READER"));
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        render(req, resp, BizResult.fail("METHOD_NOT_ALLOWED", "续借请使用 POST 提交"));
    }
}
