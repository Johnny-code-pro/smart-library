<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%--
    门户页：始终展示系统入口，不按登录态自动跳转（评审打开域名先看到入口）
    已登录用户会在标题上方看到「返回管理后台 / 继续检索图书」入口
    技术约定：只用 EL + JSTL，不写脚本块
--%>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<!DOCTYPE html>
<html lang="zh-CN">
<head>
    <meta charset="UTF-8">
    <title>智慧图书借阅与信用管理系统</title>
    <style>
        * { box-sizing: border-box; }
        body {
            margin: 0;
            min-height: 100vh;
            display: flex;
            align-items: center;
            justify-content: center;
            font-family: "Microsoft YaHei", "PingFang SC", Arial, sans-serif;
            background: linear-gradient(135deg, #0f172a 0%, #1e3a8a 60%, #1d4ed8 100%);
            color: #0f172a;
        }
        .box {
            width: 720px;
            padding: 44px 48px 40px;
            background: #fff;
            border-radius: 14px;
            box-shadow: 0 24px 60px rgba(0, 0, 0, .4);
        }
        h1 { margin: 0 0 8px; font-size: 26px; letter-spacing: .5px; }
        .topline { min-height: 20px; margin-bottom: 12px; font-size: 13px; }
        .topline a { color: #2563eb; text-decoration: none; }
        .topline a:hover { text-decoration: underline; }
        .sub { margin: 0 0 34px; font-size: 14px; color: #64748b; }
        .entries { display: flex; gap: 18px; }
        a.card {
            flex: 1;
            padding: 26px 22px;
            text-decoration: none;
            color: #0f172a;
            background: #f8fafc;
            border: 1px solid #e2e8f0;
            border-radius: 10px;
            transition: all .18s;
        }
        a.card:hover {
            border-color: #2563eb;
            background: #eff6ff;
            transform: translateY(-2px);
            box-shadow: 0 8px 22px rgba(37, 99, 235, .16);
        }
        .card .t { margin: 0 0 6px; font-size: 17px; font-weight: 600; }
        .card .d { margin: 0; font-size: 13px; color: #64748b; line-height: 1.6; }
        .card .arrow { margin-top: 12px; font-size: 13px; color: #2563eb; }
        .meta {
            margin-top: 30px;
            padding-top: 20px;
            border-top: 1px dashed #e2e8f0;
            font-size: 12px;
            color: #94a3b8;
            line-height: 1.9;
        }
        .meta code { color: #475569; background: #f1f5f9; padding: 1px 5px; border-radius: 3px; }
        .diag { margin-top: 6px; }
        .diag a { color: #2563eb; text-decoration: none; }
    </style>
</head>
<body>
<div class="box">
    <c:if test="${not empty sessionScope.loginAdmin}">
        <div class="topline"><a href="${ctx}/admin/book/list">← 返回管理后台</a></div>
    </c:if>
    <c:if test="${empty sessionScope.loginAdmin and not empty sessionScope.loginReader}">
        <div class="topline"><a href="${ctx}/books">← 继续检索图书</a></div>
    </c:if>
    <h1>智慧图书借阅与信用管理系统</h1>
    <p class="sub">JSP + Servlet + JavaBean + JDBC + DAO　·　课程设计</p>

    <div class="entries">
        <a class="card" href="${ctx}/login">
            <p class="t">读者入口</p>
            <p class="d">借书、还书、续借、预约<br>查看信用分与罚金</p>
            <div class="arrow">进入读者登录 →</div>
        </a>
        <a class="card" href="${ctx}/adminLogin.jsp">
            <p class="t">管理员入口</p>
            <p class="d">图书与读者管理<br>柜台借还、统计报表、操作日志</p>
            <div class="arrow">进入后台登录 →</div>
        </a>
    </div>

    <div class="meta">
        默认账号：读者 <code>R20250001 ~ R20250005</code> / 密码 <code>123456</code>　·　管理员 <code>admin</code> / <code>admin123</code>
        <div class="diag">环境自检：<a href="${ctx}/env-check">/env-check</a>　（book 30 行即数据库已就绪）</div>
    </div>
</div>
</body>
</html>
