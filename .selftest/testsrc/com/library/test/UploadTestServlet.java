package com.library.test;

import com.library.util.FileUploadUtil;

import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;

/** 自测用：接收 multipart 上传并返回校验结果。不属于生产代码。 */
public class UploadTestServlet extends HttpServlet {

    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        resp.setContentType("text/plain;charset=UTF-8");
        try {
            String path = FileUploadUtil.saveCover(req, getServletContext().getRealPath("/"));
            resp.getWriter().write("OK " + path);
        } catch (FileUploadUtil.UploadException e) {
            resp.getWriter().write("REJECT " + e.getMessage());
        }
    }
}
