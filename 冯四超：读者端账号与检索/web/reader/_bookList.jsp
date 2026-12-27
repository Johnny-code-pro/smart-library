<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%--
    图书检索结果片段（F03）
    被 list.jsp 静态包含，也被 BookListServlet 在 ajax=1 时直接 forward。
    只输出「统计行 + 图书列表 + 分页条」，不含 html/head/导航，便于前端局部替换。
    技术约定：只用 EL + JSTL，不写 scriptlet。
--%>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>

<c:url var="baseUrl" value="/books">
    <c:param name="keyword" value="${keyword}"/>
    <c:param name="category" value="${category}"/>
    <c:param name="onlyAvailable" value="${onlyAvailable}"/>
</c:url>

<c:choose>
    <c:when test="${empty pageInfo}">
        <div class="empty mt-16">
            <div class="empty-title">查询未执行</div>
            请设置条件后重试
        </div>
    </c:when>
    <c:when test="${pageInfo.total eq 0}">
        <div class="empty mt-16">
            <div class="empty-title">没有找到符合条件的图书</div>
            <c:choose>
                <c:when test="${onlyAvailable eq '1'}">可以取消「仅看可借」再看一次，或换个关键字试试</c:when>
                <c:otherwise>换个关键字，或把分类切回「全部分类」</c:otherwise>
            </c:choose>
        </div>
    </c:when>
    <c:otherwise>
        <div class="result-summary">
            共找到 <strong>${pageInfo.total}</strong> 本图书，当前第 ${pageInfo.pageNo} / ${pageInfo.totalPages} 页
        </div>

        <div class="book-list">
            <c:forEach items="${pageInfo.books}" var="book">
                <div class="book-card is-clickable" tabindex="0" role="link"
                     data-href="${ctx}/book/detail?id=${book.bookId}"
                     title="点击查看《${book.title}》详情">
                    <img class="book-cover" alt="封面"
                         src="${ctx}<c:out value='${book.coverPath}'/>"
                         onerror="this.onerror=null;this.src='data:image/gif;base64,R0lGODlhAQABAIAAAAAAAP///yH5BAEAAAAALAAAAAABAAEAAAIBRAA7';">

                    <div class="book-info">
                        <div class="book-title">
                            <a href="${ctx}/book/detail?id=${book.bookId}"><c:out value="${book.title}"/></a>
                        </div>
                        <div class="book-meta">
                            <span><c:out value="${book.author}"/></span>
                            <span class="sep">|</span>
                            <span><c:out value="${book.publisher}"/></span>
                            <span class="sep">|</span>
                            <span class="tag tag-cat"><c:out value="${book.categoryName}"/></span>
                            <span class="sep">|</span>
                            <span class="text-muted">馆藏位置 <c:out value="${book.location}"/></span>
                        </div>
                        <div class="book-summary"><c:out value="${book.summary}"/></div>
                    </div>

                    <div class="book-side">
                        <div class="stock">
                            可借 <span class="num ${book.availableCount gt 0 ? '' : 'zero'}">${book.availableCount}</span> /
                            共 ${book.totalCount} 册
                        </div>
                        <c:choose>
                            <c:when test="${book.availableCount gt 0}">
                                <span class="tag tag-ok">可借阅</span>
                            </c:when>
                            <c:otherwise>
                                <span class="tag tag-none">已借完</span>
                            </c:otherwise>
                        </c:choose>
                        <a class="btn btn-default btn-sm" href="${ctx}/book/detail?id=${book.bookId}">查看详情</a>
                    </div>
                </div>
            </c:forEach>
        </div>

        <!-- 分页条：页码只显示当前页前后各 2 页，首尾页始终可见 -->
        <c:set var="winStart" value="${pageInfo.pageNo - 2 lt 1 ? 1 : pageInfo.pageNo - 2}"/>
        <c:set var="winEnd" value="${pageInfo.pageNo + 2 gt pageInfo.totalPages ? pageInfo.totalPages : pageInfo.pageNo + 2}"/>
        <div class="pager">
            <c:choose>
                <c:when test="${pageInfo.hasPrev}">
                    <a href="${baseUrl}&pageNo=${pageInfo.pageNo - 1}" data-page="${pageInfo.pageNo - 1}">上一页</a>
                </c:when>
                <c:otherwise>
                    <span class="page disabled">上一页</span>
                </c:otherwise>
            </c:choose>

            <c:if test="${winStart gt 1}">
                <a href="${baseUrl}&pageNo=1" data-page="1">1</a>
                <c:if test="${winStart gt 2}">
                    <span class="gap">…</span>
                </c:if>
            </c:if>

            <c:forEach begin="${winStart}" end="${winEnd}" var="p">
                <c:choose>
                    <c:when test="${p eq pageInfo.pageNo}">
                        <span class="current">${p}</span>
                    </c:when>
                    <c:otherwise>
                        <a href="${baseUrl}&pageNo=${p}" data-page="${p}">${p}</a>
                    </c:otherwise>
                </c:choose>
            </c:forEach>

            <c:if test="${winEnd lt pageInfo.totalPages}">
                <c:if test="${winEnd lt pageInfo.totalPages - 1}">
                    <span class="gap">…</span>
                </c:if>
                <a href="${baseUrl}&pageNo=${pageInfo.totalPages}" data-page="${pageInfo.totalPages}">${pageInfo.totalPages}</a>
            </c:if>

            <c:choose>
                <c:when test="${pageInfo.hasNext}">
                    <a href="${baseUrl}&pageNo=${pageInfo.pageNo + 1}" data-page="${pageInfo.pageNo + 1}">下一页</a>
                </c:when>
                <c:otherwise>
                    <span class="page disabled">下一页</span>
                </c:otherwise>
            </c:choose>

            <span class="total">共 ${pageInfo.total} 条 · 每页 ${pageInfo.pageSize} 条</span>
        </div>
    </c:otherwise>
</c:choose>
