<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<!DOCTYPE html>
<html lang="zh-CN">
<head>
    <meta charset="UTF-8">
    <title>读者管理 - 智慧图书借阅系统</title>
    <link rel="stylesheet" href="${ctx}/static/css/admin.css">
    <script>
        /* 信用分调整：正数加分、负数扣分，提交前校验并明确告知操作内容 */
        function confirmCredit(form, name) {
            var d = parseInt(form.delta.value, 10);
            if (isNaN(d) || d === 0) {
                alert('请填写调整分值：正数加分，负数扣分（例如 5 或 -5）');
                form.delta.focus();
                return false;
            }
            var act = d > 0 ? '增加 ' + d + ' 分' : '扣减 ' + (-d) + ' 分';
            var reason = form.reason.value.trim();
            return confirm('确认将「' + name + '」的信用分' + act
                + (reason ? '，原因：' + reason : '') + '？');
        }
    </script>
</head>
<body>
<jsp:include page="/WEB-INF/views/admin/nav.jsp">
    <jsp:param name="active" value="reader"/>
</jsp:include>

<div class="wrap">
    <c:if test="${not empty param.msg}">
        <div class="flash ok">${param.msg}</div>
    </c:if>
    <c:if test="${not empty param.err}">
        <div class="flash err">${param.err}</div>
    </c:if>

    <div class="card">
        <form class="toolbar" method="get" action="${ctx}/admin/reader/list">
            <input type="text" name="keyword" value="${keyword}" placeholder="证号 / 姓名 / 用户名 / 电话（回车检索）"
                   onkeydown="if(event.keyCode==13){this.form.submit();return false;}">
            <select name="status" onchange="this.form.submit()">
                <option value="">全部状态</option>
                <option value="1" ${status == '1' ? 'selected' : ''}>正常</option>
                <option value="0" ${status == '0' ? 'selected' : ''}>已冻结</option>
            </select>
            <a class="btn" href="${ctx}/admin/reader/list">重置</a>
            <span class="muted" style="margin-left:auto">信用分低于 60 分不可借书，调整后会自动冻结</span>
        </form>
    </div>

    <div class="card">
        <table>
            <thead>
            <tr>
                <th>证号</th>
                <th>姓名</th>
                <th>类型</th>
                <th>电话</th>
                <th>信用分</th>
                <th>在借</th>
                <th>未缴罚金</th>
                <th>状态</th>
                <th>可借上限</th>
                <th style="width:360px">操作</th>
            </tr>
            </thead>
            <tbody>
            <c:forEach var="row" items="${readerRows}">
                <tr>
                    <td class="muted">${row.reader.cardNo}</td>
                    <td>
                        <div>${row.reader.realName}</div>
                        <div class="muted">${row.reader.username}</div>
                    </td>
                    <td>
                        <c:choose>
                            <c:when test="${row.reader.readerType == 1}">学生</c:when>
                            <c:when test="${row.reader.readerType == 2}">教师</c:when>
                            <c:otherwise>校外</c:otherwise>
                        </c:choose>
                    </td>
                    <td class="muted">${empty row.reader.phone ? '—' : row.reader.phone}</td>
                    <td class="num">
                        <c:choose>
                            <c:when test="${row.reader.creditScore >= 60}">${row.reader.creditScore}</c:when>
                            <c:otherwise><span class="tag bad">${row.reader.creditScore}</span></c:otherwise>
                        </c:choose>
                    </td>
                    <td class="num">${row.borrowingCount}</td>
                    <td class="num">
                        <c:choose>
                            <c:when test="${row.hasUnpaid}">
                                <span class="tag warn">￥${row.unpaidText}</span>
                            </c:when>
                            <c:otherwise><span class="muted">—</span></c:otherwise>
                        </c:choose>
                    </td>
                    <td>
                        <c:choose>
                            <c:when test="${row.reader.status == 1}"><span class="tag on">正常</span></c:when>
                            <c:otherwise><span class="tag off">已冻结</span></c:otherwise>
                        </c:choose>
                    </td>
                    <td class="num">${row.reader.maxBorrow}</td>
                    <td>
                        <div class="ops-row">
                            <form class="inline" method="post" action="${ctx}/admin/reader/freeze">
                                <input type="hidden" name="readerId" value="${row.reader.readerId}">
                                <input type="hidden" name="action" value="${row.reader.status == 1 ? 'freeze' : 'unfreeze'}">
                                <button class="btn mini" type="submit">${row.reader.status == 1 ? '冻结' : '解冻'}</button>
                            </form>
                            <form class="inline" method="post" action="${ctx}/admin/reader/delete"
                                  onsubmit="return confirm('确认删除读者「${row.reader.realName}」？有借阅/罚金/预约记录时会被拒绝。');">
                                <input type="hidden" name="readerId" value="${row.reader.readerId}">
                                <button class="btn mini danger" type="submit">删除</button>
                            </form>
                        </div>
                        <form class="credit-adjust" method="post" action="${ctx}/admin/reader/credit"
                              onsubmit="return confirmCredit(this, '${row.reader.realName}');">
                            <input type="hidden" name="readerId" value="${row.reader.readerId}">
                            <span class="ca-label">信用分调整</span>
                            <input type="number" name="delta" min="-100" max="100" step="1" placeholder="±分值"
                                   aria-label="调整分值，正数加分、负数扣分">
                            <input type="text" name="reason" placeholder="原因（选填）" maxlength="50"
                                   aria-label="调整原因">
                            <button class="btn mini" type="submit">调整</button>
                        </form>
                    </td>
                </tr>
            </c:forEach>
            <c:if test="${empty readerRows}">
                <tr><td colspan="10" class="empty">没有符合条件的读者</td></tr>
            </c:if>
            </tbody>
        </table>

        <div class="pager">
            <c:if test="${pageNo > 1}">
                <a href="${ctx}/admin/reader/list?page=${pageNo - 1}&keyword=${keyword}&status=${status}">上一页</a>
            </c:if>
            <span class="cur">${pageNo}</span>
            <c:if test="${pageNo < totalPages}">
                <a href="${ctx}/admin/reader/list?page=${pageNo + 1}&keyword=${keyword}&status=${status}">下一页</a>
            </c:if>
            <span class="info">共 ${total} 条，${totalPages} 页</span>
        </div>
    </div>
</div>
</body>
</html>
