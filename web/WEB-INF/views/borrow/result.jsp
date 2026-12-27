<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<!DOCTYPE html>
<html lang="zh-CN">
<head>
  <meta charset="UTF-8">
  <title>操作结果 · 智慧图书借阅系统</title>
  <link rel="stylesheet" href="${pageContext.request.contextPath}/static/css/borrow.css">
</head>
<body>
  <jsp:include page="/WEB-INF/views/borrow/_nav.jsp"/>
<div class="wrap">
  <h1>操作结果</h1>
  <p class="sub">借阅核心业务 · 成员C（卢俊翔）</p>

  <div class="card">
    <c:choose>
      <c:when test="${not empty result and result.success}">
        <div class="notice ok"><strong>成功</strong>　<c:out value="${result.message}"/></div>
      </c:when>
      <c:when test="${not empty result}">
        <div class="notice bad"><strong>失败（<c:out value="${result.code}"/>）</strong>　<c:out value="${result.message}"/></div>
      </c:when>
      <c:otherwise>
        <div class="notice bad">未获取到业务结果，请通过 Servlet 访问本页。</div>
      </c:otherwise>
    </c:choose>

    <div class="links">
      <a class="primary" href="${pageContext.request.contextPath}/books">返回图书检索（主页）</a>
      <a href="${pageContext.request.contextPath}/reader/myLoan">查看我的借阅</a>
      <a href="${pageContext.request.contextPath}/reader/borrow">继续借书</a>
    </div>
  </div>

  <p class="hint">提示：B 的登录页交付后，Session 会带上 readerId/cardNo，URL 不再需要 <code>debugReaderId</code> 参数。</p>
</div>
</body>
</html>
