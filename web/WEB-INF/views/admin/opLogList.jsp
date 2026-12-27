<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<!DOCTYPE html>
<html lang="zh-CN">
<head>
    <meta charset="UTF-8">
    <title>操作日志 - 智慧图书借阅系统</title>
    <link rel="stylesheet" href="${ctx}/static/css/admin.css">
</head>
<body>
<jsp:include page="/WEB-INF/views/admin/nav.jsp">
    <jsp:param name="active" value="oplog"/>
</jsp:include>

<div class="wrap">
    <c:if test="${not empty param.msg}">
        <div class="flash ok">${param.msg}</div>
    </c:if>
    <c:if test="${not empty param.err}">
        <div class="flash err">${param.err}</div>
    </c:if>

    <div class="card">
        <form class="toolbar" method="get" action="${ctx}/admin/oplog/list">
            <select name="adminId">
                <option value="">全部操作人</option>
                <c:forEach var="a" items="${admins}">
                    <option value="${a.adminId}" ${adminId == a.adminId ? 'selected' : ''}>${a.username}（${a.realName}）</option>
                </c:forEach>
            </select>
            <select name="opType">
                <option value="">全部类型</option>
                <c:forEach var="t" items="${opTypes}">
                    <option value="${t}" ${t == opType ? 'selected' : ''}>${empty opTypeLabels[t] ? t : opTypeLabels[t]}</option>
                </c:forEach>
            </select>
            <button class="btn primary" type="submit">筛选</button>
            <a class="btn" href="${ctx}/admin/oplog/list">重置</a>
            <span class="muted" style="margin-left:auto">日志只增不改，操作与业务在同一事务内写入</span>
        </form>
    </div>

    <div class="card">
        <table>
            <thead>
            <tr>
                <th style="width:60px">#</th>
                <th style="width:150px">时间</th>
                <th style="width:140px">操作人</th>
                <th style="width:150px">类型</th>
                <th>描述</th>
                <th style="width:130px">IP</th>
            </tr>
            </thead>
            <tbody>
            <c:forEach var="row" items="${logRows}">
                <c:set var="log" value="${row.log}"/>
                <tr>
                    <td class="muted">${log.logId}</td>
                    <td class="muted">${row.createTimeText}</td>
                    <td>
                        <c:choose>
                            <c:when test="${empty log.adminName}"><span class="muted">—</span></c:when>
                            <c:otherwise>${log.adminName}</c:otherwise>
                        </c:choose>
                    </td>
                    <td><span class="tag off">${empty opTypeLabels[log.opType] ? log.opType : opTypeLabels[log.opType]}</span></td>
                    <td>${log.opDesc}</td>
                    <td class="muted">${empty log.ip ? '—' : log.ip}</td>
                </tr>
            </c:forEach>
            <c:if test="${empty logRows}">
                <tr><td colspan="6" class="empty">暂无操作日志</td></tr>
            </c:if>
            </tbody>
        </table>

        <div class="pager">
            <c:if test="${pageNo > 1}">
                <a href="${ctx}/admin/oplog/list?page=${pageNo - 1}&adminId=${adminId}&opType=${opType}">上一页</a>
            </c:if>
            <span class="cur">${pageNo}</span>
            <c:if test="${pageNo < totalPages}">
                <a href="${ctx}/admin/oplog/list?page=${pageNo + 1}&adminId=${adminId}&opType=${opType}">下一页</a>
            </c:if>
            <span class="info">共 ${total} 条，${totalPages} 页</span>
        </div>
    </div>
</div>
</body>
</html>
