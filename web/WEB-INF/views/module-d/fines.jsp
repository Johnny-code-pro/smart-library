<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fn" uri="http://java.sun.com/jsp/jstl/functions" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<c:set var="pageData" value="${requestScope.pageData}"/>
<c:set var="account" value="${pageData.account}"/>
<c:set var="unpaidFines" value="${pageData.unpaidFines}"/>
<c:set var="paidFines" value="${pageData.paidFines}"/>
<c:set var="errorMessage" value="${requestScope.errorMessage}"/>
<!DOCTYPE html>
<html lang="zh-CN">
<head>
    <meta charset="UTF-8">
    <title>罚单与模拟支付 - 智慧图书馆</title>
    <link rel="stylesheet" href="${ctx}/css/module-d.css">
</head>
<body>
<div class="page-shell">
    <header class="topbar">
        <div>
            <p class="eyebrow">Smart Library · D 模块</p>
            <h1>罚单与模拟支付</h1>
        </div>
        <nav class="nav">
            <a href="${ctx}/">⌂ 主页</a>
            <a href="${ctx}/books">图书检索</a>
            <a href="${ctx}/reader/myLoan">我的借阅</a>
            <a href="${ctx}/module-d/credit">信用分</a>
            <a class="active" href="${ctx}/module-d/fines">罚单与支付</a>
        </nav>
    </header>

    <c:if test="${not empty errorMessage}">
        <div class="alert"><c:out value="${errorMessage}"/></div>
    </c:if>

    <c:choose>
        <c:when test="${not empty account}">
            <div class="summary-row">
                <div><span>读者</span><strong><c:out value="${account.realName}"/></strong></div>
                <div><span>当前信用分</span><strong><c:out value="${account.creditScore}"/></strong></div>
                <div>
                    <span>未缴罚单</span>
                    <strong>${empty unpaidFines ? 0 : fn:length(unpaidFines)} 笔</strong>
                </div>
                <div>
                    <span>已缴罚单</span>
                    <strong>${empty paidFines ? 0 : fn:length(paidFines)} 笔</strong>
                </div>
            </div>

            <section class="panel">
                <div class="panel-heading">
                    <div>
                        <p class="eyebrow">Unpaid Fines</p>
                        <h2>未缴罚单</h2>
                    </div>
                </div>
                <c:choose>
                    <c:when test="${empty unpaidFines}">
                        <div class="empty success-empty">当前没有未缴罚单。</div>
                    </c:when>
                    <c:otherwise>
                        <div class="table-wrap">
                            <table>
                                <thead>
                                <tr>
                                    <th>罚单</th>
                                    <th>图书</th>
                                    <th>应还时间</th>
                                    <th>逾期</th>
                                    <th>金额</th>
                                    <th>规则快照</th>
                                    <th>支付</th>
                                </tr>
                                </thead>
                                <tbody>
                                <c:forEach var="fine" items="${unpaidFines}">
                                    <tr>
                                        <td>
                                            <strong>#<c:out value="${fine.penaltyId}"/></strong><br>
                                            <span class="tag"><c:out value="${fine.penaltyTypeLabel}"/></span>
                                        </td>
                                        <td>
                                            <strong><c:out value="${fine.bookTitle}"/></strong><br>
                                            <span class="subtle"><c:out value="${fine.bookAuthor}"/></span>
                                        </td>
                                        <td class="nowrap"><c:out value="${fine.dueTimeText}"/></td>
                                        <td>
                                            <c:out value="${fine.overdueDays}"/> 天<br>
                                            <span class="subtle">均 ¥<c:out value="${fine.dailyRateText}"/>/天</span>
                                        </td>
                                        <td class="money">¥<c:out value="${fine.amountText}"/></td>
                                        <td class="rule-cell"><c:out value="${fine.remark}"/></td>
                                        <td>
                                            <form class="pay-form" method="post" action="${ctx}/module-d/fines/pay">
                                                <input type="hidden" name="penaltyId" value="${fine.penaltyId}">
                                                <button class="pay-alipay" type="submit" name="paymentMethod"
                                                        value="ALIPAY">支付宝模拟支付</button>
                                                <button class="pay-wechat" type="submit" name="paymentMethod"
                                                        value="WECHAT">微信模拟支付</button>
                                            </form>
                                        </td>
                                    </tr>
                                </c:forEach>
                                </tbody>
                            </table>
                        </div>
                    </c:otherwise>
                </c:choose>
            </section>

            <section class="panel">
                <div class="panel-heading">
                    <div>
                        <p class="eyebrow">Payment History</p>
                        <h2>已缴罚单</h2>
                    </div>
                </div>
                <c:choose>
                    <c:when test="${empty paidFines}">
                        <div class="empty">暂无已缴罚单。</div>
                    </c:when>
                    <c:otherwise>
                        <div class="table-wrap">
                            <table>
                                <thead>
                                <tr>
                                    <th>罚单</th>
                                    <th>图书</th>
                                    <th>逾期</th>
                                    <th>金额</th>
                                    <th>支付时间</th>
                                    <th>状态</th>
                                </tr>
                                </thead>
                                <tbody>
                                <c:forEach var="fine" items="${paidFines}">
                                    <tr>
                                        <td><strong>#<c:out value="${fine.penaltyId}"/></strong></td>
                                        <td><c:out value="${fine.bookTitle}"/></td>
                                        <td><c:out value="${fine.overdueDays}"/> 天</td>
                                        <td class="money">¥<c:out value="${fine.amountText}"/></td>
                                        <td class="nowrap"><c:out value="${fine.paidTimeText}"/></td>
                                        <td><span class="tag paid">已缴</span></td>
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
            <div class="empty">未读取到罚单信息。</div>
        </c:when>
    </c:choose>

    <footer class="footer">模拟支付仅更新本地数据库，不会连接真实支付平台。</footer>
</div>
</body>
</html>