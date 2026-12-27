<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%--
    管理端公共左侧导航（模块 D · 黄子健）
    用法：<jsp:include page="/WEB-INF/views/admin/nav.jsp"><jsp:param name="active" value="book"/></jsp:include>
    active 取值：book / reader / admin / oplog / report
--%>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<aside class="sidebar">
    <div class="brand">
        <span class="brand-title">智慧图书借阅系统</span>
        <span class="brand-sub">管理端</span>
    </div>
    <nav class="side-nav">
        <a class="${param.active == 'book' ? 'active' : ''}" href="${ctx}/admin/book/list">图书管理</a>
        <a class="${param.active == 'reader' ? 'active' : ''}" href="${ctx}/admin/reader/list">读者管理</a>
        <c:if test="${sessionScope.loginAdmin.role == 0}">
            <a class="${param.active == 'admin' ? 'active' : ''}" href="${ctx}/admin/admin/list">管理员管理</a>
        </c:if>
        <a class="${param.active == 'oplog' ? 'active' : ''}" href="${ctx}/admin/oplog/list">操作日志</a>
        <a class="${param.active == 'counter' ? 'active' : ''}" href="${ctx}/admin/counter">柜台办理</a>
        <a class="${param.active == 'reserve' ? 'active' : ''}" href="${ctx}/admin/reserve/list">预约队列</a>
        <a class="${param.active == 'report' ? 'active' : ''}" href="${ctx}/admin/report/top">统计报表</a>
    </nav>
    <div class="side-foot">
        <a class="home-link" href="${ctx}/" title="返回系统首页">⌂ 返回主页</a>
        <c:if test="${not empty sessionScope.loginAdmin}">
            <span class="who">
                ${sessionScope.loginAdmin.realName}（${sessionScope.loginAdmin.role == 0 ? '超级管理员' : '普通管理员'}）
            </span>
        </c:if>
    </div>
</aside>
<jsp:include page="/WEB-INF/views/agent/widget.jsp"/>
