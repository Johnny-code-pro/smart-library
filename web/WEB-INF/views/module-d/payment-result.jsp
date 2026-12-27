<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<c:set var="result" value="${requestScope.paymentResult}"/>
<c:set var="errorMessage" value="${requestScope.errorMessage}"/>
<!DOCTYPE html>
<html lang="zh-CN">
<head>
    <meta charset="UTF-8">
    <title>支付结果 - 智慧图书馆</title>
    <link rel="stylesheet" href="${ctx}/css/module-d.css">
</head>
<body>
<div class="page-shell narrow">
    <header class="topbar">
        <div>
            <p class="eyebrow">Smart Library · D 模块</p>
            <h1>模拟支付结果</h1>
        </div>
        <nav class="nav">
            <a href="${ctx}/module-d/credit">信用分</a>
            <a href="${ctx}/module-d/fines">罚单与支付</a>
        </nav>
    </header>

    <c:choose>
        <c:when test="${not empty errorMessage}">
            <div class="alert"><c:out value="${errorMessage}"/></div>
        </c:when>
        <c:when test="${not empty result}">
            <section class="receipt">
                <div class="receipt-icon">✓</div>
                <p class="eyebrow">Payment Success</p>
                <h2>模拟支付成功</h2>
                <div class="receipt-amount">¥<c:out value="${result.amountText}"/></div>
                <dl class="receipt-list">
                    <dt>罚单编号</dt><dd>#<c:out value="${result.penaltyId}"/></dd>
                    <dt>关联图书</dt><dd><c:out value="${result.bookTitle}"/></dd>
                    <dt>支付方式</dt><dd><c:out value="${result.paymentMethodLabel}"/></dd>
                    <dt>交易号</dt><dd class="mono"><c:out value="${result.transactionNo}"/></dd>
                    <dt>支付时间</dt><dd><c:out value="${result.paidTimeText}"/></dd>
                </dl>
                <p class="subtle">交易号仅保存在当前 Session，用于课程设计演示。</p>
                <div class="action-row">
                    <a class="button primary" href="${ctx}/module-d/fines">返回罚单列表</a>
                    <a class="button" href="${ctx}/module-d/credit">查看信用分</a>
                </div>
            </section>
        </c:when>
    </c:choose>

    <footer class="footer">模拟支付不会连接真实支付平台。</footer>
</div>
</body>
</html>