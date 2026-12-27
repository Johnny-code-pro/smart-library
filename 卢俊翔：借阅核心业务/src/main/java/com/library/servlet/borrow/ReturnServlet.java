package com.library.servlet.borrow;

import com.library.service.BizResult;
import com.library.service.BorrowService;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;

/**
 * F05 还书。URL：{@code /reader/return}，POST 参数 borrowId。
 *
 * <p>成员 E 的柜台还书可直接调用
 * {@code new BorrowService().returnBook(borrowId, 0, "ADMIN")}（readerId 传 0 跳过本人校验），
 * 无需走本 Servlet、也不依赖 Session。</p>
 */
public class ReturnServlet extends BaseReaderServlet {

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
        render(req, resp, new BorrowService().returnBook(borrowId, readerId, "READER"));
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        render(req, resp, BizResult.fail("METHOD_NOT_ALLOWED", "还书请使用 POST 提交"));
    }
}
