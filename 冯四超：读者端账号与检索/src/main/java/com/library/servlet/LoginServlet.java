package com.library.servlet;

import com.library.entity.Reader;
import com.library.service.ReaderService;
import com.library.service.ServiceException;
import com.library.util.SessionKeys;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import java.io.IOException;

/**
 * 读者登录（F02）。
 *
 * <p>GET  /login 显示登录页；已登录则直接进入检索页。</p>
 * <p>POST /login 校验借书证号与密码，成功后把 Reader 写入 Session 并跳转检索页，
 * 失败则带着错误提示回到登录页并回填借书证号。</p>
 *
 * <p>映射写在 web.xml，不使用 {@code @WebServlet} 注解（组内约定）。</p>
 */
public class LoginServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    /** 登录页视图 */
    private static final String VIEW_LOGIN = "/reader/login.jsp";
    /** 登录成功后的落地页 */
    private static final String PAGE_BOOK_LIST = "/books";

    private final ReaderService readerService = new ReaderService();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        HttpSession session = req.getSession(false);
        if (session != null && session.getAttribute(SessionKeys.LOGIN_READER) != null) {
            resp.sendRedirect(req.getContextPath() + PAGE_BOOK_LIST);
            return;
        }
        req.getRequestDispatcher(VIEW_LOGIN).forward(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        String cardNo = req.getParameter("cardNo");
        String password = req.getParameter("password");

        // 先校验图形验证码：答案只在 Session，用完即清除（一次性），防止重放与机器人爆破
        String captchaError = checkCaptcha(req);
        if (captchaError != null) {
            req.setAttribute("cardNo", cardNo);
            req.setAttribute(SessionKeys.ERROR_MESSAGE, captchaError);
            req.getRequestDispatcher(VIEW_LOGIN).forward(req, resp);
            return;
        }

        try {
            Reader reader = readerService.login(cardNo, password);
            HttpSession session = req.getSession(true);
            session.setAttribute(SessionKeys.LOGIN_READER, reader);
            // 登录成功后把验证码一并清掉，不留残余
            session.removeAttribute(SessionKeys.CAPTCHA_CODE);
            session.removeAttribute(SessionKeys.CAPTCHA_TIME);
            resp.sendRedirect(req.getContextPath() + PAGE_BOOK_LIST);
        } catch (ServiceException e) {
            // 回填借书证号，密码不回填
            req.setAttribute("cardNo", cardNo);
            req.setAttribute(SessionKeys.ERROR_MESSAGE, e.getMessage());
            req.getRequestDispatcher(VIEW_LOGIN).forward(req, resp);
        }
    }

    /**
     * 校验登录图形验证码，并在校验后立即清除 Session 中的答案（无论对错），保证一次性。
     *
     * @param req 当前请求
     * @return null 表示通过；否则为可直接展示给用户的中文错误提示
     */
    private String checkCaptcha(HttpServletRequest req) {
        HttpSession session = req.getSession(false);
        if (session == null) {
            return "验证码已失效，请刷新页面后重试";
        }
        String answer = (String) session.getAttribute(SessionKeys.CAPTCHA_CODE);
        Object timeObj = session.getAttribute(SessionKeys.CAPTCHA_TIME);

        // 一次性：读到就立刻清除，避免同一张图被反复提交
        session.removeAttribute(SessionKeys.CAPTCHA_CODE);
        session.removeAttribute(SessionKeys.CAPTCHA_TIME);

        if (answer == null || timeObj == null) {
            return "请填写验证码，或点击图片换一张";
        }
        long created = ((Number) timeObj).longValue();
        if (System.currentTimeMillis() - created > CaptchaServlet.CAPTCHA_EXPIRE_MS) {
            return "验证码已过期（5 分钟），请点击图片换一张";
        }
        String input = req.getParameter("captcha");
        if (input == null || input.trim().length() == 0) {
            return "请填写图中的 4 位数字验证码";
        }
        if (!answer.equalsIgnoreCase(input.trim())) {
            return "验证码不正确，请点击图片换一张后重新输入";
        }
        return null;
    }
}
