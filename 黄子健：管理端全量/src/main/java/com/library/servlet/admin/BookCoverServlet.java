package com.library.servlet.admin;

import com.library.exception.BizException;
import com.library.service.BookManageService;
import com.library.service.impl.BookManageServiceImpl;
import com.library.util.FileUploadUtil;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;

/**
 * 封面上传（模块 D）：POST /admin/book/cover?bookId=x，multipart/form-data。
 *
 * <p>单独一个请求，不与图书主表单混传：FileUploadUtil.saveCover 会独占解析请求体，
 * 因此 bookId 走查询串。校验与落盘全部由 FileUploadUtil 完成（2MB、jpg/png、魔数）。</p>
 */
public class BookCoverServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    private final BookManageService bookManageService = new BookManageServiceImpl();

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.setCharacterEncoding("UTF-8");

        int bookId = 0;
        String rawId = request.getParameter("bookId");
        if (rawId != null && rawId.trim().length() > 0) {
            try {
                bookId = Integer.parseInt(rawId.trim());
            } catch (NumberFormatException e) {
                bookId = 0;
            }
        }
        if (bookId <= 0) {
            response.sendRedirect(AdminSupport.redirect(request, "/admin/book/list", "图书ID不合法", true));
            return;
        }

        try {
            String realPath = getServletContext().getRealPath("/");
            String coverPath = FileUploadUtil.saveCover(request, realPath);
            bookManageService.updateCover(bookId, coverPath, AdminSupport.currentAdminId(request),
                    AdminSupport.clientIp(request));
            response.sendRedirect(AdminSupport.redirect(request, "/admin/book/form?bookId=" + bookId,
                    "封面已更新", false));
        } catch (FileUploadUtil.UploadException e) {
            response.sendRedirect(AdminSupport.redirect(request, "/admin/book/form?bookId=" + bookId,
                    e.getMessage(), true));
        } catch (BizException e) {
            response.sendRedirect(AdminSupport.redirect(request, "/admin/book/form?bookId=" + bookId,
                    e.getMessage(), true));
        }
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        response.sendRedirect(AdminSupport.redirect(request, "/admin/book/list", null, false));
    }
}