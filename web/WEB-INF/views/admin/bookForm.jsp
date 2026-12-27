<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fmt" uri="http://java.sun.com/jsp/jstl/fmt" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<c:set var="isEdit" value="${book.bookId > 0}"/>
<!DOCTYPE html>
<html lang="zh-CN">
<head>
    <meta charset="UTF-8">
    <title>${isEdit ? '编辑图书' : '新增图书'} - 智慧图书借阅系统</title>
    <link rel="stylesheet" href="${ctx}/static/css/admin.css">
</head>
<body>
<jsp:include page="/WEB-INF/views/admin/nav.jsp">
    <jsp:param name="active" value="book"/>
</jsp:include>
<div class="wrap narrow">
    <c:if test="${not empty error}">
        <div class="flash err">${error}</div>
    </c:if>
    <c:if test="${not empty param.msg}">
        <div class="flash ok">${param.msg}</div>
    </c:if>
    <c:if test="${not empty param.err}">
        <div class="flash err">${param.err}</div>
    </c:if>

    <div class="card">
        <div style="display:flex;align-items:center;gap:12px;margin-bottom:6px">
            <h2 style="margin:0">${isEdit ? '编辑图书' : '新增图书'}</h2>
            <a class="btn" href="${ctx}/admin/book/list">← 返回图书列表</a>
        </div>
        <form method="post" action="${ctx}/admin/book/save">
            <input type="hidden" name="bookId" value="${book.bookId}">
            <div class="grid">
                <div class="field">
                    <label>书名 <b>*</b></label>
                    <input type="text" name="title" value="${book.title}" maxlength="100" required>
                </div>
                <div class="field">
                    <label>ISBN <b>*</b></label>
                    <input type="text" name="isbn" value="${book.isbn}" maxlength="20" required>
                </div>
                <div class="field">
                    <label>作者 <b>*</b></label>
                    <input type="text" name="author" value="${book.author}" maxlength="60" required>
                </div>
                <div class="field">
                    <label>出版社</label>
                    <input type="text" name="publisher" value="${book.publisher}" maxlength="80">
                </div>
                <div class="field">
                    <label>分类 <b>*</b></label>
                    <input type="text" name="categoryName" value="${book.categoryName}" list="categoryOptions" maxlength="30" required>
                    <datalist id="categoryOptions">
                        <c:forEach var="cat" items="${categories}">
                            <option value="${cat}"></option>
                        </c:forEach>
                    </datalist>
                </div>
                <div class="field">
                    <label>出版日期</label>
                    <input type="date" name="publishDate" value="<c:if test='${not empty book.publishDate}'><fmt:formatDate value='${book.publishDate}' pattern='yyyy-MM-dd'/></c:if>">
                </div>
                <div class="field">
                    <label>定价（元）</label>
                    <input type="text" name="price" value="${book.price}" placeholder="0.00">
                </div>
                <div class="field">
                    <label>馆藏位置</label>
                    <input type="text" name="location" value="${book.location}" maxlength="40" placeholder="如 A区-3排-2架">
                </div>
                <div class="field">
                    <label>总册数 <b>*</b></label>
                    <input type="number" name="totalCount" value="${book.totalCount}" min="0" max="9999" required>
                    <c:if test="${isEdit}">
                        <span class="muted">当前可借 ${book.availableCount} 本；改总册数会按已借出册数自动同步可借数</span>
                    </c:if>
                </div>
                <div class="field">
                    <label>上架状态</label>
                    <select name="status">
                        <option value="1" ${book.status == 1 ? 'selected' : ''}>上架</option>
                        <option value="0" ${book.status == 0 ? 'selected' : ''}>下架</option>
                    </select>
                </div>
                <div class="field full">
                    <label>内容简介</label>
                    <textarea name="summary" maxlength="500">${book.summary}</textarea>
                </div>
            </div>
            <div class="actions">
                <button class="btn primary" type="submit">保存</button>
                <a class="btn" href="${ctx}/admin/book/list">返回列表</a>
            </div>
        </form>
    </div>

    <c:if test="${isEdit}">
        <div class="card" id="cover">
            <h2>封面</h2>
            <div class="cover-box">
                <c:choose>
                    <c:when test="${not empty book.coverPath}">
                        <%-- 默认封面文件不存在时兜底成文字块，避免表单页出现破图 --%>
                        <img class="cover-preview" src="${ctx}${book.coverPath}" alt="${book.title}"
                             onerror="this.style.display='none';this.nextElementSibling.style.display='flex';">
                        <div class="cover-none" style="display:none">暂无封面</div>
                    </c:when>
                    <c:otherwise>
                        <div class="cover-none">暂无封面</div>
                    </c:otherwise>
                </c:choose>
                <form method="post" action="${ctx}/admin/book/cover?bookId=${book.bookId}" enctype="multipart/form-data">
                    <div class="field">
                        <label>选择图片（jpg / jpeg / png，不超过 2MB，边长 60–4096 像素）</label>
                        <input type="file" name="cover" accept=".jpg,.jpeg,.png" required>
                    </div>
                    <div class="actions">
                        <button class="btn primary" type="submit">上传封面</button>
                    </div>
                </form>
            </div>
        </div>
    </c:if>
</div>
</body>
</html>