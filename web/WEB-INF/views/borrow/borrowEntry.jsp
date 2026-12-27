<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<!DOCTYPE html>
<html lang="zh-CN">
<head>
  <meta charset="UTF-8">
  <title>借书 · 智慧图书借阅系统</title>
  <link rel="stylesheet" href="${pageContext.request.contextPath}/static/css/borrow.css">
</head>
<body>
  <jsp:include page="/WEB-INF/views/borrow/_nav.jsp"/>
<div class="wrap">
  <h1>借书 / 预约取书</h1>
  <p class="sub">借阅核心业务 · 成员C（卢俊翔）· B 的图书详情页交付前用于独立自测</p>

  <div class="card">
    <h2 style="margin-top:0">普通借书（F04）</h2>
    <form method="post" action="${pageContext.request.contextPath}/reader/borrow">
      <input type="hidden" name="action" value="borrow">
      <input type="hidden" name="debugReaderId" value="${param.debugReaderId}">
      <label>图书ID bookId：</label>
      <input type="number" name="bookId" min="1" required placeholder="例如 1">
      <button type="submit">提交借书</button>
    </form>
    <p class="hint">借书会依次执行 5 项校验：可用额度 → 信用档位 → 停借状态 → 可借数量 → 同书未还。</p>
  </div>

  <div class="card">
    <h2 style="margin-top:0">预约到书后取书</h2>
    <form method="post" action="${pageContext.request.contextPath}/reader/borrow">
      <input type="hidden" name="action" value="take">
      <input type="hidden" name="debugReaderId" value="${param.debugReaderId}">
      <label>预约ID reserveId：</label>
      <input type="number" name="reserveId" min="1" required>
      <button type="submit">确认取书</button>
    </form>
    <p class="hint">仅当该预约状态为「已通知可取」且在保留期内时可取书。</p>
  </div>

  <div class="card">
    <h2 style="margin-top:0">预约排队（F07）</h2>
    <form method="post" action="${pageContext.request.contextPath}/reader/reserve">
      <input type="hidden" name="action" value="reserve">
      <input type="hidden" name="debugReaderId" value="${param.debugReaderId}">
      <label>图书ID bookId：</label>
      <input type="number" name="bookId" min="1" required>
      <button type="submit">提交预约</button>
    </form>
    <p class="hint">仅当该书当前无可借册数时才允许排队；已有有效预约不可重复提交。</p>
  </div>

  <div class="links">
    <a class="primary" href="${pageContext.request.contextPath}/books">返回图书检索（主页）</a>
    <a href="${pageContext.request.contextPath}/reader/myLoan">我的借阅 / 我的预约</a>
  </div>
</div>
</body>
</html>
