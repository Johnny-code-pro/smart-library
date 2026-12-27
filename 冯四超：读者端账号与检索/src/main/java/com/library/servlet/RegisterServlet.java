package com.library.servlet;

import com.library.entity.Reader;
import com.library.service.ReaderService;
import com.library.service.ServiceException;
import com.library.util.EmailVerifyUtil;
import com.library.util.SessionKeys;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;

/**
 * 读者注册（F01）。
 *
 * <p>GET  /register 显示注册页。</p>
 * <p>POST /register 校验并写库，成功后跳登录页并带 registered=1，
 * 由登录页显示「注册成功，请登录」；失败则带着错误提示与已填内容回到注册页，
 * 不让用户重新输入一遍。</p>
 *
 * <p>映射写在 web.xml，不使用 {@code @WebServlet} 注解（组内约定）。</p>
 */
public class RegisterServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    /** 注册页视图 */
    private static final String VIEW_REGISTER = "/reader/register.jsp";
    /** 注册成功后的落地页 */
    private static final String PAGE_LOGIN = "/login?registered=1";

    private final ReaderService readerService = new ReaderService();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        req.getRequestDispatcher(VIEW_REGISTER).forward(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        String cardNo = req.getParameter("cardNo");
        String password = req.getParameter("password");
        String confirmPassword = req.getParameter("confirmPassword");
        String realName = req.getParameter("realName");
        String phone = req.getParameter("phone");
        String email = req.getParameter("email");
        String genderText = req.getParameter("gender");
        String readerTypeText = req.getParameter("readerType");

        Reader form = new Reader();
        form.setCardNo(cardNo);
        form.setRealName(realName);
        form.setPhone(phone);
        form.setEmail(email);
        form.setGender(parseInt(genderText, 1));
        form.setReaderType(parseInt(readerTypeText, 1));
        // 头像选填：注册页提供 6 张内置头像，选中则透传路径；不选（空值/非法值）
        // 一律交给 ReaderService.register 按性别补默认头像
        String avatarChoice = req.getParameter("avatar");
        if (isBuiltinAvatar(avatarChoice)) {
            form.setAvatar(avatarChoice.trim());
        }

        String verifyCode = req.getParameter("verifyCode");
        String mailError = EmailVerifyUtil.verify(req.getSession(false), email, verifyCode);
        if (mailError != null) {
            req.setAttribute("form", form);
            req.setAttribute(SessionKeys.ERROR_MESSAGE, mailError);
            req.getRequestDispatcher(VIEW_REGISTER).forward(req, resp);
            return;
        }

        try {
            Reader registered = readerService.register(form, password, confirmPassword);
            // 借书证号由系统分配，跳登录页时带过去提示并自动回填
            String assignedCardNo = registered == null ? "" : registered.getCardNo();
            resp.sendRedirect(req.getContextPath() + PAGE_LOGIN
                    + "&cardNo=" + java.net.URLEncoder.encode(assignedCardNo, "UTF-8"));
        } catch (ServiceException e) {
            // 回填除密码外的所有字段
            req.setAttribute("form", form);
            req.setAttribute(SessionKeys.ERROR_MESSAGE, e.getMessage());
            req.getRequestDispatcher(VIEW_REGISTER).forward(req, resp);
        }
    }

    /**
     * 注册时只接受内置头像路径。
     *
     * <p>注册页的 6 个选项都是 {@code /static/img/avatar-*.png}，这里按前缀 + 后缀 + 无上跳
     * 三重限制校验，防止伪造表单提交外链（{@code http://...}）或路径穿越
     * （{@code /static/img/avatar-../../x.png}），非法值直接忽略、退回性别默认头像。</p>
     *
     * @param path 表单提交的头像路径，可为 null
     * @return true 表示是合法内置头像
     */
    private boolean isBuiltinAvatar(String path) {
        if (path == null) {
            return false;
        }
        String p = path.trim();
        return p.startsWith("/static/img/avatar-")
                && p.endsWith(".png")
                && p.indexOf("..") < 0;
    }

    /**
     * 解析整数参数，非法或缺失时返回默认值。
     *
     * @param text         原始文本
     * @param defaultValue 默认值
     * @return 解析结果
     */
    private int parseInt(String text, int defaultValue) {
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
