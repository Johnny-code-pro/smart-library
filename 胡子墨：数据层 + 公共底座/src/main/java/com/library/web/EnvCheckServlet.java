package com.library.web;

import com.library.util.DBUtil;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.PrintWriter;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

/**
 * 环境自检页，仅供开发阶段确认「JDK / 驱动 / 数据库 / 初始数据」是否就绪。
 * 访问地址：http://localhost:8080/smart-library/env-check
 * 映射在 web/WEB-INF/web.xml 中声明，不使用注解。
 * 上线前请删除本 Servlet 及其 web.xml 映射，避免暴露库内数据量。
 */
public class EnvCheckServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    /** 需要体检的 8 张表，顺序与建表脚本一致 */
    private static final String[] TABLES = {
            "admin", "reader", "book", "borrow", "reservation", "penalty", "credit_log", "op_log"
    };

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        response.setContentType("text/plain;charset=UTF-8");
        PrintWriter out = response.getWriter();

        out.println("=========== 智慧图书借阅系统 · 环境自检 ===========");
        out.println("Java 版本    : " + System.getProperty("java.version"));
        out.println("Java 厂商    : " + System.getProperty("java.vendor"));
        out.println("运行容器     : " + getServletContext().getServerInfo());
        out.println("Servlet API  : " + getServletContext().getMajorVersion() + "." + getServletContext().getMinorVersion());
        out.println("web.xml 路径 : " + getServletContext().getRealPath("/WEB-INF/web.xml"));
        out.println();

        printClassCheck(out, "com.mysql.cj.jdbc.Driver", "MySQL 驱动");
        printClassCheck(out, "javax.servlet.jsp.jstl.core.Config", "JSTL 标签库");
        printClassCheck(out, "org.apache.commons.fileupload.servlet.ServletFileUpload", "commons-fileupload");
        printClassCheck(out, "org.apache.commons.io.IOUtils", "commons-io");
        out.println();

        Connection conn = null;
        try {
            conn = DBUtil.getConnection();
            out.println("数据库连接   : 成功 " + conn.getMetaData().getURL());
            out.println("连接池状态   : " + DBUtil.poolStatus());
            out.println("数据库产品   : " + conn.getMetaData().getDatabaseProductName()
                    + " " + conn.getMetaData().getDatabaseProductVersion());
            out.println();
            out.println("---- 8 张表数据量 ----");
            for (String table : TABLES) {
                out.println(padRight(table, 14) + countRows(conn, table) + " 行");
            }
            out.println();
            out.println("期望值：admin=2  reader=5  book=30  业务表=0");
            out.println("若 book 为 0，说明建库脚本没执行或连到了空库。");
        } catch (Exception e) {
            out.println("数据库连接   : 失败");
            out.println("异常类型     : " + e.getClass().getName());
            out.println("异常信息     : " + e.getMessage());
            out.println();
            out.println("排查顺序：");
            out.println("1. MySQL 服务是否启动（服务管理器里找 MySQL80）");
            out.println("2. 是否把 db.properties.example 复制成了 db.properties");
            out.println("3. db.properties 里的密码是否与你自己 MySQL 的 root 密码一致");
            out.println("4. 是否执行过 db/smart_library.sql 建库");
            out.println("5. 工程 Libraries 里是否包含 mysql-connector-java，且已勾选放进 artifact");
        } finally {
            DBUtil.close();
        }

        out.println();
        out.println("================= 自检结束 =================");
        out.flush();
    }

    private void printClassCheck(PrintWriter out, String className, String label) {
        try {
            Class.forName(className);
            out.println(padRight(label, 18) + ": 已加载");
        } catch (Throwable t) {
            out.println(padRight(label, 18) + ": 缺失（" + className + "）");
        }
    }

    private int countRows(Connection conn, String table) {
        PreparedStatement ps = null;
        ResultSet rs = null;
        try {
            ps = conn.prepareStatement("SELECT COUNT(*) FROM " + table);
            rs = ps.executeQuery();
            if (rs.next()) {
                return rs.getInt(1);
            }
            return -1;
        } catch (Exception e) {
            return -1;
        } finally {
            DBUtil.closeQuietly(rs, ps);
        }
    }

    private String padRight(String text, int width) {
        StringBuilder sb = new StringBuilder(text);
        while (sb.length() < width) {
            sb.append(' ');
        }
        return sb.toString();
    }
}
