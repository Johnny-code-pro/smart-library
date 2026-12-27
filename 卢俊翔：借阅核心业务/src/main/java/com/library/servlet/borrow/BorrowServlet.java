package com.library.servlet.borrow;

import com.library.service.BizResult;
import com.library.service.BorrowService;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;

/**
 * F04 借书提交。
 *
 * <p>URL：{@code /reader/borrow}</p>
 * <ul>
 *   <li>GET：打开借书入口页（B 的图书详情页交付前可独立自测）</li>
 *   <li>POST action=borrow，参数 bookId —— 普通借书（5 项校验）</li>
 *   <li>POST action=take，参数 reserveId —— 预约到书后取书</li>
 * </ul>
 *
 * <p>B-D3-02 依赖本接口：B 的详情页「借阅」按钮 POST 到此处并带 bookId 即可。</p>
 */
public class BorrowServlet extends BaseReaderServlet {

    private static final long serialVersionUID = 1L;

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        req.getRequestDispatcher(VIEW_ENTRY).forward(req, resp);
    }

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

        if ("take".equals(action)) {
            if (reserveId <= 0) {
                result = BizResult.fail("BAD_PARAM", "缺少 reserveId 参数");
            } else {
                result = service.borrowByReservation(readerId, reserveId, "READER");
            }
        } else {
            if (bookId <= 0) {
                result = BizResult.fail("BAD_PARAM", "缺少 bookId 参数");
            } else {
                result = service.borrow(readerId, bookId, "READER");
            }
        }
        render(req, resp, result);
    }
}
