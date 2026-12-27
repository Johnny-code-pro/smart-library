package com.library.servlet;

import com.library.entity.Reader;
import com.library.service.ReaderService;
import com.library.service.ServiceException;
import com.library.util.FileUploadUtil;
import com.library.util.SessionKeys;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import java.io.IOException;
import java.net.URLEncoder;

/**
 * 读者个人资料页：查看与修改头像。
 *
 * <p>GET  /reader/profile  打开个人资料页</p>
 * <p>POST /reader/profile  保存头像（multipart，可只选默认头像、也可上传自定义图片）</p>
 *
 * <p>头像选填：注册时未选择的账号由 {@link ReaderService#register} 按性别补默认头像；
 * 本页允许在「内置默认头像」和「自己上传的图片」之间任意切换。</p>
 */
public class ReaderProfileServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    /** 个人资料页视图 */
    private static final String VIEW_PROFILE = "/reader/profile.jsp";

    private final ReaderService readerService = new ReaderService();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        Reader me = currentReader(req);
        if (me == null) {
            resp.sendRedirect(req.getContextPath() + "/login");
            return;
        }
        req.getRequestDispatcher(VIEW_PROFILE).forward(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        Reader me = currentReader(req);
        if (me == null) {
            resp.sendRedirect(req.getContextPath() + "/login");
            return;
        }

        try {
            FileUploadUtil.UploadResult result =
                    FileUploadUtil.saveAvatar(req, getServletContext().getRealPath("/"));

            // 有上传文件优先用上传结果；否则按选中的内置头像（表单直接提交图片路径），
            // 两者都没有则保持原头像。路径合法性由 ReaderService.updateAvatar 统一校验。
            String avatar = result.getAvatarPath();
            if (avatar == null) {
                String choice = result.getField("choice");
                if ("male".equals(choice)) {
                    avatar = ReaderService.AVATAR_MALE;
                } else if ("female".equals(choice)) {
                    avatar = ReaderService.AVATAR_FEMALE;
                } else if (choice != null && !choice.trim().isEmpty() && !"upload".equals(choice)) {
                    avatar = choice.trim();
                } else {
                    avatar = me.getAvatar();
                }
            }

            Reader updated = readerService.updateAvatar(me.getReaderId(), avatar);
            HttpSession session = req.getSession(true);
            session.setAttribute(SessionKeys.LOGIN_READER, updated);

            resp.sendRedirect(req.getContextPath() + "/reader/profile?msg="
                    + URLEncoder.encode("头像已更新", "UTF-8"));
        } catch (FileUploadUtil.UploadException e) {
            forwardError(req, resp, e.getMessage());
        } catch (ServiceException e) {
            forwardError(req, resp, e.getMessage());
        }
    }

    /**
     * 从 Session 取当前登录读者。
     *
     * @param req 请求
     * @return 未登录返回 null
     */
    private Reader currentReader(HttpServletRequest req) {
        HttpSession session = req.getSession(false);
        if (session == null) {
            return null;
        }
        Object value = session.getAttribute(SessionKeys.LOGIN_READER);
        return value instanceof Reader ? (Reader) value : null;
    }

    /**
     * 出错时回到个人资料页并显示提示。
     *
     * @param req     请求
     * @param resp    响应
     * @param message 中文提示
     */
    private void forwardError(HttpServletRequest req, HttpServletResponse resp, String message)
            throws ServletException, IOException {
        req.setAttribute(SessionKeys.ERROR_MESSAGE, message);
        req.getRequestDispatcher(VIEW_PROFILE).forward(req, resp);
    }
}
