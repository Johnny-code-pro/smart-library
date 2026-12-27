<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="com.library.util.SessionKeys" %>
<%
    String errorMessage = (String) session.getAttribute(SessionKeys.ERROR_MESSAGE);
    if (errorMessage != null) {
        session.removeAttribute(SessionKeys.ERROR_MESSAGE);
    }
    if (errorMessage == null) {
        errorMessage = "当前账号没有访问该页面的权限。";
    }
    request.setAttribute("errorMessage", errorMessage);
%>
<!DOCTYPE html>
<html lang="zh-CN">
<head>
    <meta charset="UTF-8">
    <title>无权访问</title>
</head>
<body>
<h1>403 · 无权访问</h1>
<p>${requestScope.errorMessage}</p>
<p><a href="${pageContext.request.contextPath}/index.jsp">返回首页</a></p>
</body>
</html>
