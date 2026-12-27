<%--
    404 友好页  UI-02
    由 web.xml 的 error-page 接管，任何不存在的地址都落到这里，不暴露 Tomcat 默认报错页
    技术约定：只用 EL + JSTL，请求地址从 request 的 error 属性读取
--%>
<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<c:set var="uriText" value="${requestScope['javax.servlet.error.request_uri']}"/>
<!DOCTYPE html>
<html lang="zh-CN">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>页面不存在 - 智慧图书借阅与信用管理系统</title>
    <link rel="stylesheet" href="${ctx}/css/common.css">
</head>
<body>

<div class="topbar">
    <div class="logo">智慧图书借阅 <span>· 信用管理系统</span></div>
    <div class="user-area">
        <a href="${ctx}/index.jsp">返回首页</a>
    </div>
</div>

<div class="auth-wrap">
    <div class="auth-main">
        <div class="auth-card">
            <h2 class="auth-title">404 · 页面不存在</h2>
            <p class="auth-sub">你访问的地址没有对应的页面，可能是链接过期或输入有误</p>

            <c:if test="${not empty uriText}">
                <div class="alert alert-info">
                    请求地址：<c:out value="${uriText}"/>
                </div>
            </c:if>

            <a class="btn btn-primary btn-block" href="${ctx}/index.jsp">返回首页</a>
            <div class="auth-links">
                如果是从图书检索进来的，<a href="${ctx}/books">回到检索页</a>
            </div>
        </div>
    </div>
</div>

</body>
</html>