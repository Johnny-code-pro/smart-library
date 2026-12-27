<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fmt" uri="http://java.sun.com/jsp/jstl/fmt" %>
<%--
    图书详情页  F04 / UI-01
    展示：封面、书目信息、馆藏/可借/在借、简介
    按钮互斥：可借 > 0 显示「借书」，可借 = 0 显示「预约」
    借书与预约入口由成员C 的借阅模块提供，路径为 /borrow/apply 与 /reserve/apply
    技术约定：只用 EL + JSTL，不写 scriptlet
--%>
<c:set var="pageTitle" value="图书详情"/>
<%@ include file="/reader/common/header.jsp" %>

<c:if test="${empty book}">
    <c:redirect url="/books"/>
</c:if>

<c:set var="onLoan" value="${book.totalCount - book.availableCount}"/>
<c:set var="available" value="${book.availableCount gt 0}"/>

<h1 class="page-title">图书详情</h1>
<p class="page-desc">
    <a href="${ctx}/books">图书检索</a> &nbsp;&gt;&nbsp; <c:out value="${book.title}"/>
</p>

<div class="card">
    <div class="detail-head">
        <img class="detail-cover" alt="封面"
             src="${ctx}<c:out value='${book.coverPath}'/>"
             onerror="this.onerror=null;this.src='data:image/gif;base64,R0lGODlhAQABAIAAAAAAAP///yH5BAEAAAAALAAAAAABAAEAAAIBRAA7';">

        <div class="detail-main">
            <h2 class="detail-title"><c:out value="${book.title}"/></h2>

            <table class="detail-table">
                <tr>
                    <th>作者</th>
                    <td><c:out value="${book.author}"/></td>
                    <th>出版社</th>
                    <td><c:out value="${book.publisher}"/></td>
                </tr>
                <tr>
                    <th>ISBN</th>
                    <td><c:out value="${book.isbn}"/></td>
                    <th>出版日期</th>
                    <td>
                        <c:choose>
                            <c:when test="${empty book.publishDate}">—</c:when>
                            <c:otherwise><fmt:formatDate value="${book.publishDate}" pattern="yyyy-MM-dd"/></c:otherwise>
                        </c:choose>
                    </td>
                </tr>
                <tr>
                    <th>分类</th>
                    <td><span class="tag tag-cat"><c:out value="${book.categoryName}"/></span></td>
                    <th>定价</th>
                    <td>
                        <c:choose>
                            <c:when test="${empty book.price}">—</c:when>
                            <c:otherwise><fmt:formatNumber value="${book.price}" pattern="0.00"/> 元</c:otherwise>
                        </c:choose>
                    </td>
                </tr>
                <tr>
                    <th>馆藏位置</th>
                    <td colspan="3"><c:out value="${book.location}"/></td>
                </tr>
            </table>

            <div class="stock-panel">
                <div class="stock-item">
                    <span class="label">馆藏总册</span>
                    <span class="value">${book.totalCount}</span>
                </div>
                <div class="stock-item">
                    <span class="label">当前可借</span>
                    <span class="value ${available ? '' : 'zero'}">${book.availableCount}</span>
                </div>
                <div class="stock-item">
                    <span class="label">已借出</span>
                    <span class="value">${onLoan}</span>
                </div>
            </div>

            <div class="detail-actions">
                <c:choose>
                    <c:when test="${available}">
                        <form method="post" action="${ctx}/reader/borrow" style="display:inline">
                            <input type="hidden" name="action" value="borrow"/>
                            <input type="hidden" name="bookId" value="${book.bookId}"/>
                            <button type="submit" class="btn btn-primary">借 书</button>
                        </form>
                        <span class="action-tip">当前可借 ${book.availableCount} 册，可直接借阅</span>
                    </c:when>
                    <c:otherwise>
                        <form method="post" action="${ctx}/reader/reserve" style="display:inline">
                            <input type="hidden" name="action" value="reserve"/>
                            <input type="hidden" name="bookId" value="${book.bookId}"/>
                            <button type="submit" class="btn btn-default">预 约</button>
                        </form>
                        <span class="action-tip">该书已全部借出，可预约排队，归还后将按顺序通知</span>
                    </c:otherwise>
                </c:choose>
            </div>

            <div class="detail-summary">
                <strong>内容简介：</strong>
                <c:out value="${book.summary}" default="暂无简介"/>
            </div>
        </div>
    </div>
</div>

<%@ include file="/reader/common/footer.jsp" %>
