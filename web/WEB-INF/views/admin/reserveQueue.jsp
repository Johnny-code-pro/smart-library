<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<!DOCTYPE html>
<html lang="zh-CN">
<head>
    <meta charset="UTF-8">
    <title>预约队列 - 智慧图书借阅系统</title>
    <link rel="stylesheet" href="${ctx}/static/css/admin.css">
</head>
<body>
<jsp:include page="/WEB-INF/views/admin/nav.jsp">
    <jsp:param name="active" value="reserve"/>
</jsp:include>

<div class="wrap">
    <c:if test="${not empty msg}">
        <div class="flash ok"><c:out value="${msg}"/></div>
    </c:if>
    <c:if test="${not empty err}">
        <div class="flash err"><c:out value="${err}"/></div>
    </c:if>

    <div class="card">
        <h2>预约队列管理</h2>
        <p class="hint">
            排队中 <strong><c:out value="${waitingCount}"/></strong> 条，
            到书待取 <strong><c:out value="${notifiedCount}"/></strong> 条。
            待取状态保留 2 天，超时自动过期并扣信用分；确认取书会直接生成借阅记录。
        </p>
        <form class="toolbar" method="get" action="${ctx}/admin/reserve/list">
            <select name="status">
                <option value="all" ${status == 'all' ? 'selected' : ''}>全部状态</option>
                <option value="0" ${status == '0' ? 'selected' : ''}>排队中</option>
                <option value="1" ${status == '1' ? 'selected' : ''}>到书待取</option>
                <option value="2" ${status == '2' ? 'selected' : ''}>已取书</option>
                <option value="3" ${status == '3' ? 'selected' : ''}>已取消</option>
                <option value="4" ${status == '4' ? 'selected' : ''}>已过期</option>
            </select>
            <button type="submit" class="btn primary">筛选</button>
            <span class="hint">共 <c:out value="${total}"/> 条</span>
        </form>
    </div>

    <div class="card">
        <table class="table">
            <thead>
            <tr>
                <th>ID</th>
                <th>书名</th>
                <th>读者</th>
                <th>排队号</th>
                <th>状态</th>
                <th>预约时间</th>
                <th>到书通知</th>
                <th>保留截止</th>
                <th style="width:290px">操作</th>
            </tr>
            </thead>
            <tbody>
            <c:forEach var="r" items="${list}">
                <tr>
                    <td><c:out value="${r.reserveId}"/></td>
                    <td><c:out value="${r.bookTitle}"/></td>
                    <td><c:out value="${r.readerName}"/></td>
                    <td>第 <c:out value="${r.queueNo}"/> 位</td>
                    <td>
                        <c:choose>
                            <c:when test="${r.status == 0}"><span class="tag">排队中</span></c:when>
                            <c:when test="${r.status == 1}"><span class="tag ok">到书待取</span></c:when>
                            <c:when test="${r.status == 2}"><span class="tag">已取书</span></c:when>
                            <c:when test="${r.status == 3}"><span class="tag">已取消</span></c:when>
                            <c:otherwise><span class="tag bad">已过期</span></c:otherwise>
                        </c:choose>
                    </td>
                    <td>${r.reserveTime}</td>
                    <td>${empty r.notifyTime ? '—' : r.notifyTime}</td>
                    <td>${empty r.expireTime ? '—' : r.expireTime}</td>
                    <td>
                        <c:if test="${r.status == 0}">
                            <form method="post" action="${ctx}/admin/reserve/list" style="margin:0;display:inline">
                                <input type="hidden" name="action" value="notify">
                                <input type="hidden" name="reserveId" value="${r.reserveId}">
                                <input type="hidden" name="status" value="${status}">
                                <button type="submit" class="btn mini primary">通知到书</button>
                            </form>
                        </c:if>
                        <c:if test="${r.status == 1}">
                            <form method="post" action="${ctx}/admin/reserve/list" style="margin:0;display:inline"
                                  onsubmit="return confirm('确认该读者已到馆取书？将直接生成借阅记录。');">
                                <input type="hidden" name="action" value="take">
                                <input type="hidden" name="reserveId" value="${r.reserveId}">
                                <input type="hidden" name="status" value="${status}">
                                <button type="submit" class="btn mini primary">确认取书</button>
                            </form>
                        </c:if>
                        <c:if test="${r.status == 0 or r.status == 1}">
                            <form method="post" action="${ctx}/admin/reserve/list" style="margin:0;display:inline"
                                  onsubmit="return confirm('确认取消该预约？队列会自动前移。');">
                                <input type="hidden" name="action" value="cancel">
                                <input type="hidden" name="reserveId" value="${r.reserveId}">
                                <input type="hidden" name="status" value="${status}">
                                <button type="submit" class="btn mini">取消预约</button>
                            </form>
                            <form method="post" action="${ctx}/admin/reserve/list" style="margin:0;display:inline"
                                  onsubmit="return confirm('确认置为过期？会扣该读者信用分并释放保留副本。');">
                                <input type="hidden" name="action" value="expire">
                                <input type="hidden" name="reserveId" value="${r.reserveId}">
                                <input type="hidden" name="status" value="${status}">
                                <button type="submit" class="btn mini danger">置为过期</button>
                            </form>
                        </c:if>
                    </td>
                </tr>
            </c:forEach>
            <c:if test="${empty list}">
                <tr><td colspan="9" class="empty">该筛选条件下没有预约记录。</td></tr>
            </c:if>
            </tbody>
        </table>

        <c:if test="${pageCount > 1}">
            <div class="pager">
                <c:forEach var="p" begin="1" end="${pageCount}">
                    <c:choose>
                        <c:when test="${p == pageNo}">
                            <span class="current"><c:out value="${p}"/></span>
                        </c:when>
                        <c:otherwise>
                            <a href="${ctx}/admin/reserve/list?status=${status}&pageNo=${p}"><c:out value="${p}"/></a>
                        </c:otherwise>
                    </c:choose>
                </c:forEach>
            </div>
        </c:if>
    </div>
</div>
</body>
</html>