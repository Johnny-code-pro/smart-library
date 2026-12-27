<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<!DOCTYPE html>
<html lang="zh-CN">
<head>
    <meta charset="UTF-8">
    <title>功能开发中</title>
    <style>
        body {
            margin: 0; min-height: 100vh; display: flex; align-items: center; justify-content: center;
            font-family: "Microsoft YaHei", Arial, sans-serif; background: #f1f5f9;
        }
        .card {
            width: 520px; padding: 40px 44px; background: #fff; border-radius: 12px;
            box-shadow: 0 10px 30px rgba(15, 23, 42, .1); text-align: center;
        }
        .ico { font-size: 42px; line-height: 1; margin-bottom: 14px; }
        h1 { margin: 0 0 10px; font-size: 20px; color: #0f172a; }
        p { margin: 0 0 8px; font-size: 14px; color: #475569; line-height: 1.8; }
        .tag {
            display: inline-block; margin: 14px 0 24px; padding: 4px 12px; font-size: 12px;
            color: #92400e; background: #fef3c7; border-radius: 20px;
        }
        a.btn {
            display: inline-block; padding: 10px 22px; font-size: 14px; color: #fff;
            background: #2563eb; border-radius: 6px; text-decoration: none;
        }
        a.btn:hover { background: #1d4ed8; }
    </style>
</head>
<body>
<div class="card">
    <div class="ico">🚧</div>
    <h1><c:out value="${empty todoTitle ? '功能开发中' : todoTitle}"/></h1>
    <p><c:out value="${empty todoDesc ? '该功能尚未完成，请稍后再试。' : todoDesc}"/></p>
    <div class="tag">借阅核心业务模块待交付</div>
    <div><a class="btn" href="javascript:history.back()">返回上一页</a></div>
</div>
</body>
</html>
