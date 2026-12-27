<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<!DOCTYPE html>
<html lang="zh-CN">
<head>
    <meta charset="UTF-8">
    <title>管理员登录 - 智慧图书借阅与信用管理系统</title>
    <style>
        * { box-sizing: border-box; }
        body {
            margin: 0;
            min-height: 100vh;
            display: flex;
            align-items: center;
            justify-content: center;
            font-family: "Microsoft YaHei", "PingFang SC", Arial, sans-serif;
            background: linear-gradient(135deg, #1e293b 0%, #334155 100%);
        }
        .card {
            width: 380px;
            padding: 40px 36px 32px;
            background: #fff;
            border-radius: 10px;
            box-shadow: 0 18px 50px rgba(0, 0, 0, .35);
        }
        h1 { margin: 0 0 6px; font-size: 21px; color: #1e293b; }
        .sub { margin: 0 0 26px; font-size: 13px; color: #94a3b8; }
        label { display: block; margin-bottom: 6px; font-size: 13px; color: #475569; }
        input[type=text], input[type=password] {
            width: 100%;
            padding: 10px 12px;
            margin-bottom: 18px;
            font-size: 14px;
            border: 1px solid #cbd5e1;
            border-radius: 6px;
            outline: none;
        }
        input:focus { border-color: #2563eb; box-shadow: 0 0 0 3px rgba(37, 99, 235, .12); }
        button {
            width: 100%;
            padding: 11px;
            font-size: 15px;
            color: #fff;
            background: #2563eb;
            border: 0;
            border-radius: 6px;
            cursor: pointer;
        }
        button:hover { background: #1d4ed8; }
        .err {
            margin-bottom: 16px;
            padding: 9px 12px;
            font-size: 13px;
            color: #b91c1c;
            background: #fef2f2;
            border: 1px solid #fecaca;
            border-radius: 6px;
        }
        .notice {
            margin-bottom: 16px;
            padding: 9px 12px;
            font-size: 13px;
            color: #0f5132;
            background: #e7f7ed;
            border: 1px solid #b7e4c7;
            border-radius: 6px;
            line-height: 1.6;
        }
        .notice a { color: #146c43; font-weight: 600; text-decoration: none; }
        .notice a:hover { text-decoration: underline; }
        .foot { margin-top: 22px; font-size: 12px; color: #94a3b8; text-align: center; }
        .foot a { color: #2563eb; text-decoration: none; }
    </style>
</head>
<body>
<div class="card">
    <h1>管理员登录</h1>
    <p class="sub">智慧图书借阅与信用管理系统 · 后台</p>

    <c:if test="${not empty sessionScope.loginAdmin}">
        <div class="notice">
            当前已登录：<c:out value="${sessionScope.loginAdmin.realName}"/>　
            <a href="${pageContext.request.contextPath}/admin/book/list">直接进入后台 →</a>
        </div>
    </c:if>
    <c:if test="${not empty errorMessage}">
        <div class="err"><c:out value="${errorMessage}"/></div>
    </c:if>

    <form method="post" action="${pageContext.request.contextPath}/admin-login">
        <label for="username">管理员账号</label>
        <input type="text" id="username" name="username" value="<c:out value='${username}'/>" placeholder="请输入账号" autofocus>

        <label for="password">密码</label>
        <input type="password" id="password" name="password" placeholder="请输入密码">

        <button type="submit">登 录</button>
    </form>

    <p class="foot">默认账号 admin / admin123　·　<a href="${pageContext.request.contextPath}/login">读者登录入口</a></p>
</div>
</body>
</html>
