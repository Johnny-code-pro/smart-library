<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<!DOCTYPE html>
<html lang="zh-CN">
<head>
    <meta charset="UTF-8">
    <title>馆藏维护 - ${book.title} - 智慧图书借阅系统</title>
    <link rel="stylesheet" href="${ctx}/static/css/admin.css">
</head>
<body>
<jsp:include page="/WEB-INF/views/admin/nav.jsp">
    <jsp:param name="active" value="book"/>
</jsp:include>
<div class="wrap narrow">
    <c:if test="${not empty param.msg}">
        <div class="flash ok">${param.msg}</div>
    </c:if>
    <c:if test="${not empty param.err}">
        <div class="flash err">${param.err}</div>
    </c:if>

    <div class="card">
        <h2>馆藏维护 ·《${book.title}》</h2>
        <div class="muted" style="margin-bottom:12px">
            ISBN ${book.isbn}
            <c:if test="${not empty book.publisher}"> · ${book.publisher}</c:if>
            <c:if test="${not empty book.location}"> · 馆藏位置 ${book.location}</c:if>
        </div>

        <table>
            <thead>
            <tr>
                <th>馆藏总册数</th>
                <th>当前可借</th>
                <th>在借（读者手上）</th>
                <th>最多可报损</th>
            </tr>
            </thead>
            <tbody>
            <tr>
                <td><b>${book.totalCount}</b> 册</td>
                <td><b>${book.availableCount}</b> 册</td>
                <td>${borrowedCount} 册</td>
                <td>${book.availableCount} 册</td>
            </tr>
            </tbody>
        </table>
        <div class="muted" style="margin-top:10px">
            可借数量 = 总册数 − 在借册数，任何操作都不会让它变成负数：
            在借的书必须先归还，才能做遗失登记或损坏报损。
        </div>
    </div>

    <div class="card">
        <h2>增加藏量</h2>
        <div class="muted" style="margin-bottom:10px">新购入 / 补录入一批副本，总册数与可借册数同步增加。</div>
        <form method="post" action="${ctx}/admin/book/stock/add">
            <input type="hidden" name="bookId" value="${book.bookId}">
            <div class="grid">
                <div class="field">
                    <label>增加册数 <b>*</b></label>
                    <input type="number" name="amount" value="1" min="1" max="999" required>
                </div>
                <div class="field">
                    <label>备注</label>
                    <input type="text" name="reason" maxlength="100" placeholder="如：2026 秋季采购批次">
                </div>
            </div>
            <div class="actions">
                <button class="btn primary" type="submit">确认增加</button>
            </div>
        </form>
    </div>

    <div class="card">
        <h2>遗失登记</h2>
        <div class="muted" style="margin-bottom:10px">
            读者遗失或馆内找不到的副本。最多可登记 ${book.availableCount} 册
            <c:if test="${borrowedCount > 0}">（另有 ${borrowedCount} 册在借，归还前不可报损）</c:if>。
        </div>
        <form method="post" action="${ctx}/admin/book/stock/lost"
              onsubmit="return confirm('确认登记遗失 ${book.title} 的副本？登记后总册数会减少，且不可撤销。');">
            <input type="hidden" name="bookId" value="${book.bookId}">
            <div class="grid">
                <div class="field">
                    <label>遗失册数 <b>*</b></label>
                    <input type="number" name="amount" value="1" min="1" max="${book.availableCount}" required>
                </div>
                <div class="field">
                    <label>原因</label>
                    <input type="text" name="reason" maxlength="100" placeholder="如：读者遗失已赔偿 / 盘点缺失">
                </div>
            </div>
            <div class="actions">
                <button class="btn danger" type="submit">登记遗失</button>
            </div>
        </form>
    </div>

    <div class="card">
        <h2>损坏报损</h2>
        <div class="muted" style="margin-bottom:10px">
            污损、缺页等无法继续流通的副本。最多可报损 ${book.availableCount} 册
            <c:if test="${borrowedCount > 0}">（另有 ${borrowedCount} 册在借，归还前不可报损）</c:if>。
        </div>
        <form method="post" action="${ctx}/admin/book/stock/damage"
              onsubmit="return confirm('确认报损 ${book.title} 的副本？报损后总册数会减少，且不可撤销。');">
            <input type="hidden" name="bookId" value="${book.bookId}">
            <div class="grid">
                <div class="field">
                    <label>报损册数 <b>*</b></label>
                    <input type="number" name="amount" value="1" min="1" max="${book.availableCount}" required>
                </div>
                <div class="field">
                    <label>损坏原因</label>
                    <input type="text" name="reason" maxlength="100" placeholder="如：水浸 / 书页大面积破损">
                </div>
            </div>
            <div class="actions">
                <button class="btn danger" type="submit">确认报损</button>
            </div>
        </form>
    </div>

    <div class="actions" style="margin-top:16px">
        <a class="btn" href="${ctx}/admin/book/list">返回图书列表</a>
        <a class="btn" href="${ctx}/admin/book/form?bookId=${book.bookId}">编辑图书信息</a>
    </div>
</div>
</body>
</html>
