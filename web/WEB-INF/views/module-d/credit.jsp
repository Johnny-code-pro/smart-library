<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fn" uri="http://java.sun.com/jsp/jstl/functions" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<c:set var="pageData" value="${requestScope.pageData}"/>
<c:set var="account" value="${pageData.account}"/>
<c:set var="logs" value="${pageData.logs}"/>
<c:set var="errorMessage" value="${requestScope.errorMessage}"/>
<!DOCTYPE html>
<html lang="zh-CN">
<head>
    <meta charset="UTF-8">
    <title>信用分与流水 - 智慧图书馆</title>
    <link rel="stylesheet" href="${ctx}/css/module-d.css">
</head>
<body>
<div class="page-shell">
    <header class="topbar">
        <div>
            <p class="eyebrow">Smart Library · D 模块</p>
            <h1>信用分与流水</h1>
        </div>
        <nav class="nav">
            <a href="${ctx}/">⌂ 主页</a>
            <a href="${ctx}/books">图书检索</a>
            <a href="${ctx}/reader/myLoan">我的借阅</a>
            <a class="active" href="${ctx}/module-d/credit">信用分</a>
            <a href="${ctx}/module-d/fines">罚单与支付</a>
        </nav>
    </header>

    <c:if test="${not empty errorMessage}">
        <div class="alert"><c:out value="${errorMessage}"/></div>
    </c:if>

    <c:choose>
        <c:when test="${not empty account}">
            <section class="credit-hero ${account.levelCssClass}">
                <div class="profile">
                    <p class="subtle">读者</p>
                    <h2><c:out value="${account.realName}"/></h2>
                    <p class="subtle">
                        账号：<c:out value="${account.username}"/> · 读者 ID：<c:out value="${account.readerId}"/>
                    </p>
                </div>
                <div class="score-block">
                    <span class="score"><c:out value="${account.creditScore}"/></span>
                    <span class="score-unit">/ 100</span>
                    <strong class="level"><c:out value="${account.creditLevel}"/></strong>
                </div>
                <div class="quota-row">
                    <div class="quota-card">
                        <span>基础额度</span>
                        <strong><c:out value="${account.maxBorrow}"/><small> 册</small></strong>
                    </div>
                    <div class="quota-card">
                        <span>当前已借</span>
                        <strong><c:out value="${account.currentBorrowedCount}"/><small> 册</small></strong>
                    </div>
                    <div class="quota-card quota-card-accent">
                        <span>当前可用额度</span>
                        <strong><c:out value="${account.currentAvailableBorrowCount}"/><small> 册</small></strong>
                    </div>
                </div>
                <div class="progress-wrap">
                    <div class="progress-track">
                        <div class="progress-fill" style="width: ${account.progressPercent}%"></div>
                    </div>
                    <p class="rule-line">按时/提前归还 +2 · 逾期归还 -5 · 支付罚金不恢复信用 · 区间 0-100</p>
                </div>
            </section>

            <section class="panel">
                <div class="panel-heading">
                    <div>
                        <p class="eyebrow">Credit Log</p>
                        <h2>信用流水</h2>
                    </div>
                    <span class="count">${empty logs ? 0 : fn:length(logs)} 条</span>
                </div>
                <c:choose>
                    <c:when test="${empty logs}">
                        <div class="empty">暂无信用变动记录。</div>
                    </c:when>
                    <c:otherwise>
                        <div class="table-wrap">
                            <table>
                                <thead>
                                <tr>
                                    <th>时间</th>
                                    <th>类型</th>
                                    <th>变动</th>
                                    <th>分数轨迹</th>
                                    <th>原因</th>
                                    <th>关联 ID</th>
                                </tr>
                                </thead>
                                <tbody>
                                <c:forEach var="log" items="${logs}">
                                    <tr>
                                        <td class="nowrap"><c:out value="${log.createTimeText}"/></td>
                                        <td><span class="tag"><c:out value="${log.changeTypeLabel}"/></span></td>
                                        <td class="${log.changeScore >= 0 ? 'score-up' : 'score-down'} nowrap">
                                            <c:if test="${log.changeScore >= 0}">+</c:if><c:out value="${log.changeScore}"/>
                                        </td>
                                        <td class="nowrap">
                                            <c:out value="${log.beforeScore}"/> → <strong><c:out value="${log.afterScore}"/></strong>
                                        </td>
                                        <td><c:out value="${log.reason}"/></td>
                                        <td><c:out value="${empty log.refId ? '--' : log.refId}"/></td>
                                    </tr>
                                </c:forEach>
                                </tbody>
                            </table>
                        </div>
                    </c:otherwise>
                </c:choose>
            </section>
        </c:when>
        <c:when test="${empty errorMessage}">
            <div class="empty">未读取到信用信息。</div>
        </c:when>
    </c:choose>

    <footer class="footer">智慧图书借阅与信用管理系统 · Java Web 课程设计 D 模块</footer>
</div>
</body>
</html>