<%@ page pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fn" uri="http://java.sun.com/jsp/jstl/functions" %>
<%--
    读者端公共头部  UI-01
    用法：
        <c:set var="pageTitle" value="页面标题"/>
        <%@ include file="/reader/common/header.jsp" %>
    本文件负责：<!DOCTYPE>、<head>、顶栏、左侧导航、内容区开始标签
    结束标签统一由 footer.jsp 输出，两者必须成对使用
    技术约定：只用 EL + JSTL，不写 scriptlet
--%>
<c:if test="${empty pageTitle}">
    <c:set var="pageTitle" value="智慧图书借阅"/>
</c:if>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<c:set var="currentPath" value="${fn:substring(pageContext.request.requestURI, fn:length(ctx), -1)}"/>
<c:set var="me" value="${sessionScope.loginReader}"/>
<!DOCTYPE html>
<html lang="zh-CN">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>${pageTitle} - 智慧图书借阅与信用管理系统</title>
    <link rel="stylesheet" href="${ctx}/css/common.css">
</head>
<body>



<!-- 顶栏 -->
<div class="topbar">
    <div class="logo">智慧图书借阅 <span>· 信用管理系统</span></div>

    <div class="user-area">
        <c:choose>
            <c:when test="${not empty me}">
                <c:set var="myAvatar" value="${empty me.avatar ? (me.gender eq 0 ? '/static/img/avatar-female.png' : '/static/img/avatar-male.png') : me.avatar}"/>
                <a class="user-link" href="${ctx}/reader/profile" title="个人资料 · 修改头像">
                    <img class="avatar" src="${ctx}${myAvatar}" alt="我的头像">
                </a>
                <span class="name"><c:out value="${me.realName}"/></span>
                <span>（<c:out value="${me.cardNo}"/>）</span>
                <span>信用分 ${me.creditScore}</span>
                <a href="${ctx}/reader/profile">个人资料</a>
                <a href="${ctx}/logout">退出登录</a>
            </c:when>
            <c:otherwise>
                <a href="${ctx}/login">登录</a>
                <a href="${ctx}/register">注册</a>
            </c:otherwise>
        </c:choose>
    </div>
</div>

<c:choose>
    <c:when test="${not empty me}">
        <!-- 主体：左侧导航 + 内容区 -->
        <div class="layout">
            <aside class="sidebar">
                <div class="menu-title">读者功能</div>
                <a href="${ctx}/" class="${fn:startsWith(currentPath, '/index') ? 'active' : ''}">⌂ 主页</a>
                <a href="${ctx}/books" class="${fn:startsWith(currentPath, '/books') or fn:startsWith(currentPath, '/book/') ? 'active' : ''}">图书检索</a>
                <a href="${ctx}/reader/myLoan" class="${fn:startsWith(currentPath, '/reader/myLoan') ? 'active' : ''}">我的借阅</a>
                <a href="${ctx}/reader/borrow" class="${fn:startsWith(currentPath, '/reader/borrow') ? 'active' : ''}">借书 / 预约</a>
                <a href="${ctx}/module-d/credit" class="${fn:startsWith(currentPath, '/module-d/credit') ? 'active' : ''}">我的信用</a>
                <a href="${ctx}/module-d/fines" class="${fn:startsWith(currentPath, '/module-d/fines') ? 'active' : ''}">我的罚金</a>
                <a href="${ctx}/reader/profile" class="${fn:startsWith(currentPath, '/reader/profile') ? 'active' : ''}">个人资料</a>
            </aside>
            <div class="main">
    </c:when>
    <c:otherwise>
        <!-- 未登录：登录 / 注册页面采用居中卡片布局 -->
        <div class="auth-wrap">
            <div class="auth-main">
    </c:otherwise>
</c:choose>
<jsp:include page="/WEB-INF/views/agent/widget.jsp"/>
