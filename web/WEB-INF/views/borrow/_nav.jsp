<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%--
    借阅模块公共导航（与读者端 header.jsp 的顶栏风格保持一致）
    作用：让借阅相关页面都能一键回到图书检索主页面，避免「借完书回不去」的死路。
    用法：在 <body> 之后插入 <jsp:include page="/WEB-INF/views/borrow/_nav.jsp"/>
--%>
<c:set var="bctx" value="${pageContext.request.contextPath}"/>
<c:set var="bme" value="${sessionScope.loginReader}"/>
<div class="libnav">
    <div class="libnav-inner">
        <a class="brand" href="${bctx}/books">智慧图书借阅 <span>· 信用管理系统</span></a>
        <nav>
            <a href="${bctx}/" title="返回系统首页">⌂ 主页</a>
            <a href="${bctx}/books">图书检索</a>
            <a href="${bctx}/reader/myLoan">我的借阅</a>
            <a href="${bctx}/reader/borrow">借书 / 预约</a>
            <a href="${bctx}/module-d/credit">我的信用</a>
            <a href="${bctx}/module-d/fines">我的罚金</a>
        </nav>
        <div class="who">
            <c:choose>
                <c:when test="${not empty bme}">
                    <c:set var="bAvatar" value="${empty bme.avatar ? (bme.gender eq 0 ? '/static/img/avatar-female.png' : '/static/img/avatar-male.png') : bme.avatar}"/>
                    <a class="who-avatar" href="${bctx}/reader/profile" title="个人资料 · 修改头像">
                        <img src="${bctx}${bAvatar}" alt="我的头像">
                    </a>
                    <span><c:out value="${bme.realName}"/></span>
                    <a href="${bctx}/logout">退出</a>
                </c:when>
                <c:otherwise>
                    <a href="${bctx}/login">登录</a>
                </c:otherwise>
            </c:choose>
        </div>
    </div>
</div>
<jsp:include page="/WEB-INF/views/agent/widget.jsp"/>
