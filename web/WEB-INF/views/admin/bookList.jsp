<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fmt" uri="http://java.sun.com/jsp/jstl/fmt" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<!DOCTYPE html>
<html lang="zh-CN">
<head>
    <meta charset="UTF-8">
    <title>图书管理 - 智慧图书借阅系统</title>
    <link rel="stylesheet" href="${ctx}/static/css/admin.css">
</head>
<body>
<jsp:include page="/WEB-INF/views/admin/nav.jsp">
    <jsp:param name="active" value="book"/>
</jsp:include>
<div class="wrap">
    <c:if test="${not empty param.msg}">
        <div class="flash ok">${param.msg}</div>
    </c:if>
    <c:if test="${not empty param.err}">
        <div class="flash err">${param.err}</div>
    </c:if>

    <div class="card">
        <form class="toolbar" method="get" action="${ctx}/admin/book/list">
            <input type="text" name="keyword" value="${keyword}" placeholder="书名 / 作者 / ISBN（回车检索）"
                   onkeydown="if(event.keyCode==13){this.form.submit();return false;}">
            <select name="category" onchange="this.form.submit()">
                <option value="">全部分类</option>
                <c:forEach var="cat" items="${categories}">
                    <option value="${cat}" ${cat == category ? 'selected' : ''}>${cat}</option>
                </c:forEach>
            </select>
            <select name="status" onchange="this.form.submit()">
                <option value="">全部状态</option>
                <option value="1" ${status == '1' ? 'selected' : ''}>已上架</option>
                <option value="0" ${status == '0' ? 'selected' : ''}>已下架</option>
            </select>
            <c:if test="${deletedView}">
                <input type="hidden" name="view" value="deleted">
            </c:if>
            <a class="btn" href="${ctx}/admin/book/list<c:if test='${deletedView}'>?view=deleted</c:if>">重置</a>
            <c:choose>
                <c:when test="${deletedView}">
                    <a class="btn primary" href="${ctx}/admin/book/list" style="margin-left:auto">← 返回图书列表</a>
                </c:when>
                <c:otherwise>
                    <a class="btn" href="${ctx}/admin/book/list?view=deleted" style="margin-left:auto">🗑 回收站</a>
                    <a class="btn primary" href="${ctx}/admin/book/form">+ 新增图书</a>
                </c:otherwise>
            </c:choose>
        </form>
    </div>

    <div class="card">
        <table>
            <thead>
            <tr>
                <th style="width:56px">封面</th>
                <th>书名 / 作者</th>
                <th>ISBN</th>
                <th>分类</th>
                <th>定价</th>
                <th>库存（可借/总）</th>
                <th>状态</th>
                <th style="width:315px">操作</th>
            </tr>
            </thead>
            <tbody>
            <c:forEach var="book" items="${bookList}">
                <c:choose>
                    <c:when test="${deletedView}">
                        <tr>
                    </c:when>
                    <c:otherwise>
                        <tr class="row-link" onclick="location.href='${ctx}/admin/book/form?bookId=${book.bookId}'" title="点击编辑该图书">
                    </c:otherwise>
                </c:choose>
                    <td>
                        <%-- 默认封面 /upload/cover/default.jpg 在本仓库里没有对应图片文件，
                             这里用 onerror 兜底：加载失败就换成纯文字块，不出现浏览器破图图标 --%>
                        <c:choose>
                            <c:when test="${not empty book.coverPath}">
                                <img class="cover" src="${ctx}${book.coverPath}" alt="${book.title}"
                                     onerror="this.style.display='none';this.nextElementSibling.style.display='flex';">
                                <div class="cover-empty" style="display:none">书封</div>
                            </c:when>
                            <c:otherwise>
                                <div class="cover-empty">无</div>
                            </c:otherwise>
                        </c:choose>
                    </td>
                    <td>
                        <div>${book.title}</div>
                        <div class="muted">${book.author}<c:if test="${not empty book.publisher}"> · ${book.publisher}</c:if></div>
                    </td>
                    <td class="muted">${book.isbn}</td>
                    <td>${book.categoryName}</td>
                    <td>￥<fmt:formatNumber value="${book.price}" pattern="0.00"/></td>
                    <td>${book.availableCount} / ${book.totalCount}</td>
                    <td>
                        <c:choose>
                            <c:when test="${book.deleted == 1}"><span class="tag bad">已删除</span></c:when>
                            <c:when test="${book.status == 1}"><span class="tag on">上架</span></c:when>
                            <c:otherwise><span class="tag off">下架</span></c:otherwise>
                        </c:choose>
                    </td>
                    <td class="ops" onclick="event.stopPropagation()">
                        <c:choose>
                            <%-- 回收站视图：只给「撤销删除」--%>
                            <c:when test="${deletedView}">
                                <form class="inline" method="post" action="${ctx}/admin/book/restore">
                                    <input type="hidden" name="bookId" value="${book.bookId}">
                                    <input type="hidden" name="title" value="${book.title}">
                                    <button class="btn mini" type="submit"
                                            onclick="return confirm('确认恢复《${book.title}》？');">撤销删除</button>
                                </form>
                            </c:when>
                            <%-- 正常视图：编辑 / 库存 / 封面 + 上下架 + 删除 --%>
                            <c:otherwise>
                                <a class="btn mini" href="${ctx}/admin/book/form?bookId=${book.bookId}">编辑</a>
                                <a class="btn mini" href="${ctx}/admin/book/stock?bookId=${book.bookId}">库存</a>
                                <a class="btn mini" href="${ctx}/admin/book/form?bookId=${book.bookId}#cover">封面</a>
                                <form class="inline" method="post" action="${ctx}/admin/book/status?bookId=${book.bookId}">
                                    <input type="hidden" name="bookId" value="${book.bookId}">
                                    <input type="hidden" name="status" value="${book.status == 1 ? 0 : 1}">
                                    <button class="btn mini" type="submit">${book.status == 1 ? '下架' : '上架'}</button>
                                </form>
                                <form class="inline" method="post" action="${ctx}/admin/book/delete"
                                      onsubmit="return confirm('确认删除《${book.title}》？删除后可在回收站撤销恢复。');">
                                    <input type="hidden" name="bookId" value="${book.bookId}">
                                    <input type="hidden" name="title" value="${book.title}">
                                    <button class="btn mini danger" type="submit">删除</button>
                                </form>
                            </c:otherwise>
                        </c:choose>
                    </td>
                </tr>
            </c:forEach>
            <c:if test="${empty bookList}">
                <tr>
                    <td colspan="8" style="text-align:center;padding:36px;color:#98a2b3">
                        <c:choose>
                            <c:when test="${deletedView}">回收站为空，没有已删除的图书</c:when>
                            <c:otherwise>没有符合条件的图书</c:otherwise>
                        </c:choose>
                    </td>
                </tr>
            </c:if>
            </tbody>
        </table>

        <div class="pager">
            <c:url var="prevUrl" value="/admin/book/list">
                <c:param name="page" value="${pageNo - 1}"/>
                <c:param name="keyword" value="${keyword}"/>
                <c:param name="category" value="${category}"/>
                <c:param name="status" value="${status}"/>
                <c:if test="${deletedView}"><c:param name="view" value="deleted"/></c:if>
            </c:url>
            <c:url var="nextUrl" value="/admin/book/list">
                <c:param name="page" value="${pageNo + 1}"/>
                <c:param name="keyword" value="${keyword}"/>
                <c:param name="category" value="${category}"/>
                <c:param name="status" value="${status}"/>
                <c:if test="${deletedView}"><c:param name="view" value="deleted"/></c:if>
            </c:url>
            <c:if test="${pageNo > 1}">
                <a href="${prevUrl}">上一页</a>
            </c:if>
            <span class="cur">${pageNo}</span>
            <c:if test="${pageNo < totalPages}">
                <a href="${nextUrl}">下一页</a>
            </c:if>
            <span class="info">共 ${total} 条，${totalPages} 页</span>
        </div>
    </div>
</div>
</body>
</html>