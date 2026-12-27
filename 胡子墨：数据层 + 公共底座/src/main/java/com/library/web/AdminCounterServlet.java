package com.library.web;

import com.library.dao.BookDao;
import com.library.dao.BorrowDao;
import com.library.dao.ReaderDao;
import com.library.dao.impl.BookDaoImpl;
import com.library.dao.impl.BorrowDaoImpl;
import com.library.dao.impl.ReaderDaoImpl;
import com.library.entity.Book;
import com.library.entity.Borrow;
import com.library.entity.Reader;
import com.library.entity.Admin;
import com.library.service.BizResult;
import com.library.service.BorrowService;
import com.library.service.LostCompensationService;
import com.library.util.DBUtil;
import com.library.util.SessionKeys;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 柜台办理（A07）：管理员代替读者借书、还书。
 *
 * <ul>
 *   <li>GET  /admin/counter                —— 打开柜台页</li>
 *   <li>GET  /admin/counter?cardNo=xxx     —— 同上，并带出该读者在借清单</li>
 *   <li>POST /admin/counter action=borrow  —— 代借：cardNo + bookId（或 isbn）</li>
 *   <li>POST /admin/counter action=return  —— 代还：borrowId</li>
 *   <li>POST /admin/counter action=lost    —— 遗失赔偿：borrowId + amount + reason</li>
 * </ul>
 *
 * <p>业务规则不在这里重写：代借走 {@link BorrowService#borrow(int, int, String)}，
 * 代还走 {@link BorrowService#returnBook(int, int, String)} 且把读者 ID 传 0
 * 表示「柜台办理、跳过只能还自己的书」的校验；遗失赔偿走
 * {@link LostCompensationService#registerLost(int, BigDecimal, String, Integer, String)}，
 * 在一个事务里生成罚金、关闭借阅、扣库存、扣信用分。
 * 库存、罚金、到书保留全部由业务层按原有规则处理，与本类无关。</p>
 */
public class AdminCounterServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    /**
     * 柜台在借清单最多显示的条数。
     *
     * <p>柜台是当面办理的场景，实际同时在借的量不大；这个上限只是防止
     * 全馆在借几千条时把页面撑爆、把逐条查定价的循环拖慢。</p>
     */
    private static final int LOAN_LIST_LIMIT = 50;

    private final BorrowService borrowService = new BorrowService();
    private final LostCompensationService lostCompensationService = new LostCompensationService();
    private final ReaderDao readerDao = new ReaderDaoImpl();
    private final BookDao bookDao = new BookDaoImpl();
    private final BorrowDao borrowDao = new BorrowDaoImpl();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.setCharacterEncoding("UTF-8");
        String cardNo = trim(request.getParameter("cardNo"));
        loadCounterContext(request, cardNo);
        request.getRequestDispatcher("/WEB-INF/views/admin/counter.jsp").forward(request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.setCharacterEncoding("UTF-8");
        String action = trim(request.getParameter("action"));
        String cardNo = trim(request.getParameter("cardNo"));

        if ("borrow".equals(action)) {
            doBorrow(request, response, cardNo);
        } else if ("return".equals(action)) {
            doReturn(request, response, cardNo);
        } else if ("lost".equals(action)) {
            doLost(request, response, cardNo);
        } else {
            forwardMessage(request, response, cardNo, "未知操作", true);
        }
    }

    /**
     * 代借：证号 + 图书 ID/ISBN → 走读者借书同一套校验。
     *
     * @param request  请求
     * @param response 响应
     * @param cardNo   借书证号
     * @throws ServletException 转发失败
     * @throws IOException      转发失败
     */
    private void doBorrow(HttpServletRequest request, HttpServletResponse response,
                          String cardNo) throws ServletException, IOException {
        Reader reader = readerDao.findByCardNo(cardNo);
        if (reader == null) {
            forwardMessage(request, response, cardNo, "借书证号不存在：" + cardNo, true);
            return;
        }
        Book book = resolveBook(request);
        if (book == null) {
            forwardMessage(request, response, cardNo, "找不到这本图书，请填写正确的图书 ID 或 ISBN", true);
            return;
        }
        BizResult result = borrowService.borrow(reader.getReaderId(), book.getBookId(), "ADMIN");
        String msg = "《" + book.getTitle() + "》"
                + (result.isSuccess() ? "借出成功" : "借出失败：" + result.getMessage());
        forwardMessage(request, response, cardNo, msg, !result.isSuccess());
    }

    /**
     * 代还：按借阅记录 ID 归还，读者 ID 传 0 表示柜台代办。
     *
     * @param request  请求
     * @param response 响应
     * @param cardNo   借书证号，仅用于回填页面
     * @throws ServletException 转发失败
     * @throws IOException      转发失败
     */
    private void doReturn(HttpServletRequest request, HttpServletResponse response,
                          String cardNo) throws ServletException, IOException {
        int borrowId = parseInt(request.getParameter("borrowId"));
        if (borrowId <= 0) {
            forwardMessage(request, response, cardNo, "请选择要归还的借阅记录", true);
            return;
        }
        Borrow borrow = borrowDao.findById(borrowId);
        if (borrow == null) {
            forwardMessage(request, response, cardNo, "借阅记录不存在，ID=" + borrowId, true);
            return;
        }
        BizResult result = borrowService.returnBook(borrowId, 0, "ADMIN");
        String title = borrow.getBookTitle() == null ? ("图书#" + borrow.getBookId()) : borrow.getBookTitle();
        String msg = "《" + title + "》"
                + (result.isSuccess() ? result.getMessage() : "归还失败：" + result.getMessage());
        String readerCard = cardNo.length() > 0 ? cardNo : "";
        if (readerCard.length() == 0) {
            Reader owner = readerDao.findById(borrow.getReaderId());
            if (owner != null) {
                readerCard = owner.getCardNo();
            }
        }
        forwardMessage(request, response, readerCard, msg, !result.isSuccess());
    }

    /**
     * 遗失赔偿：按借阅记录登记，生成 penalty(type=3)+关闭借阅+扣库存+扣信用分。
     *
     * <p>金额留空或填 0 时由业务层按图书定价自动计算，柜台只需点一下即可。</p>
     *
     * @param request  请求
     * @param response 响应
     * @param cardNo   借书证号，用于回填页面
     * @throws ServletException 转发失败
     * @throws IOException      转发失败
     */
    private void doLost(HttpServletRequest request, HttpServletResponse response,
                        String cardNo) throws ServletException, IOException {
        int borrowId = parseInt(request.getParameter("borrowId"));
        if (borrowId <= 0) {
            forwardMessage(request, response, cardNo, "请选择要登记遗失的借阅记录", true);
            return;
        }
        Borrow borrow = borrowDao.findById(borrowId);
        if (borrow == null) {
            forwardMessage(request, response, cardNo, "借阅记录不存在，ID=" + borrowId, true);
            return;
        }
        BigDecimal amount = parseAmount(request.getParameter("amount"));
        String reason = trim(request.getParameter("reason"));
        BizResult result = lostCompensationService.registerLost(borrowId, amount, reason,
                currentAdminId(request), clientIp(request));

        String readerCard = cardNo;
        if (readerCard.length() == 0) {
            Reader owner = readerDao.findById(borrow.getReaderId());
            if (owner != null) {
                readerCard = owner.getCardNo();
            }
        }
        forwardMessage(request, response, readerCard, result.getMessage(), !result.isSuccess());
    }

    /**
     * 解析图书：优先 bookId，其次 ISBN。
     *
     * @param request 请求
     * @return 图书，找不到返回 null
     */
    private Book resolveBook(HttpServletRequest request) {
        int bookId = parseInt(request.getParameter("bookId"));
        if (bookId > 0) {
            return bookDao.findById(bookId);
        }
        String isbn = trim(request.getParameter("isbn"));
        if (isbn.length() > 0) {
            return bookDao.findByIsbn(isbn);
        }
        return null;
    }

    /**
     * 带提示信息回到柜台页，并重新加载上下文。
     *
     * @param request  请求
     * @param response 响应
     * @param cardNo   借书证号
     * @param message  提示
     * @param isError  是否错误提示
     * @throws ServletException 转发失败
     * @throws IOException      转发失败
     */
    private void forwardMessage(HttpServletRequest request, HttpServletResponse response,
                                String cardNo, String message, boolean isError)
            throws ServletException, IOException {
        if (isError) {
            request.setAttribute("err", message);
        } else {
            request.setAttribute("msg", message);
        }
        loadCounterContext(request, cardNo);
        // 上下文装载时可能已写入「借书证号不存在」，此时以更具体的业务提示为准
        if (isError) {
            request.setAttribute("err", message);
        }
        request.getRequestDispatcher("/WEB-INF/views/admin/counter.jsp").forward(request, response);
    }

    /**
     * 装载柜台页需要的全部上下文：读者（可选）+ 在借清单 + 各借阅对应图书的定价。
     *
     * <p><b>为什么读者不是必填：</b>「办理还书」「登记遗失」本质上是按<b>借阅记录</b>
     * 操作，而不是按读者操作。原来只在「调入读者且该读者有在借」时才渲染这两个按钮，
     * 导致库里没有在借记录时整个功能从界面上消失，柜台会以为功能不存在。
     * 现在默认列出全馆最近的在借记录，调入读者只是把范围收窄到该读者。</p>
     *
     * <p>清单只取 status in (0,2) 的未归还记录：已归还的书不可能再「遗失」，
     * 混在里面只会让柜台点错。同时每条都带出图书定价，页面据此预填赔偿金额。</p>
     *
     * @param request 请求
     * @param cardNo  借书证号；为空表示不过滤读者
     */
    private void loadCounterContext(HttpServletRequest request, String cardNo) {
        try {
            Reader reader = null;
            if (cardNo != null && cardNo.length() > 0) {
                reader = readerDao.findByCardNo(cardNo);
                request.setAttribute("reader", reader);
                request.setAttribute("cardNo", cardNo);
                if (reader == null) {
                    request.setAttribute("err", "借书证号不存在：" + cardNo);
                }
            }

            List<Borrow> active = new ArrayList<Borrow>();
            Integer readerId = reader == null ? null : Integer.valueOf(reader.getReaderId());
            for (Borrow b : borrowDao.findPage(readerId, null, null, 1, LOAN_LIST_LIMIT)) {
                if (b.getStatus() == 0 || b.getStatus() == 2) {
                    active.add(b);
                }
            }
            request.setAttribute("loans", active);
            request.setAttribute("loanListLimit", Integer.valueOf(LOAN_LIST_LIMIT));

            Map<Integer, BigDecimal> prices = new LinkedHashMap<Integer, BigDecimal>();
            for (Borrow b : active) {
                Book book = bookDao.findById(b.getBookId());
                prices.put(Integer.valueOf(b.getBorrowId()),
                        lostCompensationService.suggestAmount(book));
            }
            request.setAttribute("bookPrices", prices);

            if (reader != null) {
                request.setAttribute("borrowingCount",
                        Integer.valueOf(borrowDao.countBorrowing(reader.getReaderId())));
            }
        } finally {
            DBUtil.close();
        }
    }

    /**
     * 解析赔偿金额：空串或非法返回 null（交给业务层按定价兜底）。
     *
     * @param value 表单值
     * @return 金额，无法解析时返回 null
     */
    private BigDecimal parseAmount(String value) {
        if (value == null || value.trim().length() == 0) {
            return null;
        }
        try {
            return new BigDecimal(value.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /**
     * 取当前管理员ID，写操作日志用。
     *
     * <p>请求属性优先（AdminAuthFilter 已放入），取不到再读 Session，
     * 保证 Servlet 单独被调用时也能拿到操作人；两者都没有就返回 null，
     * 日志照样记，只是 admin_id 为空。</p>
     *
     * @param request 请求
     * @return 管理员ID，取不到返回 null
     */
    private Integer currentAdminId(HttpServletRequest request) {
        Object value = request.getAttribute(SessionKeys.CURRENT_ADMIN);
        if (value instanceof Admin) {
            return Integer.valueOf(((Admin) value).getAdminId());
        }
        HttpSession session = request.getSession(false);
        if (session != null) {
            Object login = session.getAttribute(SessionKeys.LOGIN_ADMIN);
            if (login instanceof Admin) {
                return Integer.valueOf(((Admin) login).getAdminId());
            }
        }
        return null;
    }

    /**
     * 取客户端IP，兼容反向代理。
     *
     * @param request 请求
     * @return IP，最长 50 字符，取不到返回空串
     */
    private String clientIp(HttpServletRequest request) {
        String ip = request.getHeader("X-Forwarded-For");
        if (ip != null && ip.trim().length() > 0) {
            int comma = ip.indexOf(',');
            ip = comma > 0 ? ip.substring(0, comma) : ip;
        } else {
            ip = request.getRemoteAddr();
        }
        if (ip == null) {
            return "";
        }
        ip = ip.trim();
        return ip.length() > 50 ? ip.substring(0, 50) : ip;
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