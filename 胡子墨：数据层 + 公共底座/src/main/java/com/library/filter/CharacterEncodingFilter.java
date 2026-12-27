package com.library.filter;

import com.library.util.DBUtil;

import javax.servlet.Filter;
import javax.servlet.FilterChain;
import javax.servlet.FilterConfig;
import javax.servlet.ServletException;
import javax.servlet.ServletRequest;
import javax.servlet.ServletResponse;
import java.io.IOException;

/**
 * 字符编码过滤器：在请求进入 Servlet 之前统一设置 request / response 编码为 UTF-8，
 * 解决表单中文乱码与响应输出乱码。
 *
 * <p>编码值可通过 web.xml 的 init-param encoding 覆盖，默认 UTF-8。
 * 本过滤器必须排在过滤器链最前面（web.xml 中第一个声明）。</p>
 */
public class CharacterEncodingFilter implements Filter {

    private String encoding = "UTF-8";

    @Override
    public void init(FilterConfig filterConfig) throws ServletException {
        String value = filterConfig.getInitParameter("encoding");
        if (value != null && value.trim().length() > 0) {
            this.encoding = value.trim();
        }
    }

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        request.setCharacterEncoding(encoding);
        response.setCharacterEncoding(encoding);
        try {
            chain.doFilter(request, response);
        } finally {
            // 全站兜底：请求结束后把本线程的数据库连接归还连接池。
            // 本过滤器是 web.xml 中第一个 /* 过滤器，finally 在整条链（含 Servlet）之后执行，
            // 因此即使某个 Servlet 漏写 DBUtil.close()，也不会把连接永久占在池外。
            // 若仍有未提交事务，DBUtil.close() 会自动回滚并打印告警，便于定位漏写 commit 的代码。
            DBUtil.close();
        }
    }

    @Override
    public void destroy() {
        // 无资源需要释放
    }
}
