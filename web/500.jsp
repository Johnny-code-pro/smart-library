<%--
    500 友好页  UI-02
    由 web.xml 的 error-page 接管，避免把异常堆栈直接甩到浏览器上
    技术约定：只用 EL + JSTL，异常类型与消息从 request 的 error 属性读取
--%>
<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<c:set var="typeText" value="${requestScope['javax.servlet.error.exception_type']}"/>
<c:set var="msgText" value="${requestScope['javax.servlet.error.message']}"/>
<!DOCTYPE html>
<html lang="zh-CN">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>系统繁忙 - 智慧图书借阅与信用管理系统</title>
    <link rel="stylesheet" href="${ctx}/css/common.css">
</head>
<body>
<div class="auth-wrap">
    <div class="auth-main">
        <div class="auth-card">
            <h2 class="auth-title">500 · 服务器处理出错</h2>
            <p class="auth-sub">页面暂时无法显示，请稍后重试；若持续出现请联系管理员</p>

            <c:if test="${not empty typeText}">
                <div class="alert alert-error">
                    <c:out value="${typeText}"/>
                    <c:if test="${not empty msgText}">
                        <br><c:out value="${msgText}"/>
                    </c:if>
                </div>
            </c:if>

            <a class="btn btn-primary btn-block" href="${ctx}/index.jsp">返回首页</a>
            <div class="auth-links">
                也可以<a href="${ctx}/books">回到图书检索</a>
            </div>
        </div>
    </div>
</div>
</body>
</html>