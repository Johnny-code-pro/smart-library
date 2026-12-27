<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fmt" uri="http://java.sun.com/jsp/jstl/fmt" %>
<!DOCTYPE html>
<html lang="zh-CN">
<head>
  <meta charset="UTF-8">
  <title>我的借阅 · 智慧图书借阅系统</title>
  <link rel="stylesheet" href="${pageContext.request.contextPath}/static/css/borrow.css">
</head>
<body>
  <jsp:include page="/WEB-INF/views/borrow/_nav.jsp"/>
<div class="wrap">
  <h1>我的借阅 / 我的预约</h1>
  <p class="sub">借阅核心业务 · 成员C（卢俊翔）</p>

  <!-- 读者信息 -->
  <div class="card">
    <c:choose>
      <c:when test="${not empty reader}">
        <strong><c:out value="${reader.realName}"/></strong>
        （证号 <c:out value="${reader.cardNo}"/>）　
        信用分：<strong><c:out value="${reader.creditScore}"/></strong>　
        可借上限：<c:out value="${reader.maxBorrow}"/> 册　
        状态：
        <c:choose>
          <c:when test="${reader.status == 1}"><span class="tag t-ready">正常</span></c:when>
          <c:otherwise><span class="tag t-late">已冻结</span></c:otherwise>
        </c:choose>
      </c:when>
      <c:otherwise><span class="hint">未读取到读者信息（readerId 无效）。</span></c:otherwise>
    </c:choose>
  </div>

  <!-- 借阅记录 -->
  <h2>借阅记录</h2>
  <div class="card" style="padding:0; overflow:hidden;">
    <table>
      <thead>
        <tr>
          <th>书名</th><th>借出时间</th><th>应还时间</th><th>归还时间</th>
          <th>续借</th><th>状态</th><th>罚金(元)</th><th>操作</th>
        </tr>
      </thead>
      <tbody>
        <c:choose>
          <c:when test="${empty loans}">
            <tr><td colspan="8" class="empty">暂无借阅记录</td></tr>
          </c:when>
          <c:otherwise>
            <c:forEach var="b" items="${loans}">
              <tr>
                <td><c:out value="${b.bookTitle}" default="(书名未回填)"/></td>
                <td><fmt:formatDate value="${b.borrowTime}" pattern="yyyy-MM-dd HH:mm"/></td>
                <td><fmt:formatDate value="${b.dueTime}" pattern="yyyy-MM-dd HH:mm"/></td>
                <td><fmt:formatDate value="${b.returnTime}" pattern="yyyy-MM-dd HH:mm"/></td>
                <td><c:out value="${b.renewCount}"/> 次</td>
                <td>
                  <c:choose>
                    <c:when test="${b.status == 0}"><span class="tag t-out">借出中</span></c:when>
                    <c:when test="${b.status == 1}"><span class="tag t-done">已归还</span></c:when>
                    <c:when test="${b.status == 2}"><span class="tag t-late">逾期</span></c:when>
                    <c:otherwise><span class="tag t-off">未知</span></c:otherwise>
                  </c:choose>
                </td>
                <td><c:out value="${b.penaltyAmount}" default="0.00"/></td>
                <td>
                  <c:if test="${b.status == 0 or b.status == 2}">
                    <form class="inline" method="post" action="${pageContext.request.contextPath}/reader/return">
                      <input type="hidden" name="borrowId" value="${b.borrowId}">
                      <input type="hidden" name="debugReaderId" value="${param.debugReaderId}">
                      <button type="submit" class="ghost">还书</button>
                    </form>
                  </c:if>
                  <c:if test="${b.status == 0}">
                    <form class="inline" method="post" action="${pageContext.request.contextPath}/reader/renew">
                      <input type="hidden" name="borrowId" value="${b.borrowId}">
                      <input type="hidden" name="debugReaderId" value="${param.debugReaderId}">
                      <button type="submit" class="ghost">续借</button>
                    </form>
                  </c:if>
                </td>
              </tr>
            </c:forEach>
          </c:otherwise>
        </c:choose>
      </tbody>
    </table>
  </div>

  <!-- 预约记录 -->
  <h2>我的预约</h2>
  <div class="card" style="padding:0; overflow:hidden;">
    <table>
      <thead>
        <tr><th>书名</th><th>排队序号</th><th>状态</th><th>预约时间</th><th>保留截止</th><th>操作</th></tr>
      </thead>
      <tbody>
        <c:choose>
          <c:when test="${empty reservations}">
            <tr><td colspan="6" class="empty">暂无预约记录</td></tr>
          </c:when>
          <c:otherwise>
            <c:forEach var="s" items="${reservations}">
              <tr>
                <td><c:out value="${s.bookTitle}" default="(书名未回填)"/></td>
                <td><c:out value="${s.queueNo}"/></td>
                <td>
                  <c:choose>
                    <c:when test="${s.status == 0}"><span class="tag t-wait">排队中</span></c:when>
                    <c:when test="${s.status == 1}"><span class="tag t-ready">已通知可取</span></c:when>
                    <c:when test="${s.status == 2}"><span class="tag t-done">已取书</span></c:when>
                    <c:when test="${s.status == 3}"><span class="tag t-off">已取消</span></c:when>
                    <c:when test="${s.status == 4}"><span class="tag t-late">已过期</span></c:when>
                    <c:otherwise><span class="tag t-off">未知</span></c:otherwise>
                  </c:choose>
                </td>
                <td><fmt:formatDate value="${s.reserveTime}" pattern="yyyy-MM-dd HH:mm"/></td>
                <td><fmt:formatDate value="${s.expireTime}" pattern="yyyy-MM-dd HH:mm"/></td>
                <td>
                  <c:if test="${s.status == 1}">
                    <form class="inline" method="post" action="${pageContext.request.contextPath}/reader/borrow">
                      <input type="hidden" name="action" value="take">
                      <input type="hidden" name="reserveId" value="${s.reserveId}">
                      <input type="hidden" name="debugReaderId" value="${param.debugReaderId}">
                      <button type="submit">取书</button>
                    </form>
                  </c:if>
                  <c:if test="${s.status == 0 or s.status == 1}">
                    <form class="inline" method="post" action="${pageContext.request.contextPath}/reader/reserve">
                      <input type="hidden" name="action" value="cancel">
                      <input type="hidden" name="reserveId" value="${s.reserveId}">
                      <input type="hidden" name="debugReaderId" value="${param.debugReaderId}">
                      <button type="submit" class="danger">取消</button>
                    </form>
                  </c:if>
                </td>
              </tr>
            </c:forEach>
          </c:otherwise>
        </c:choose>
      </tbody>
    </table>
  </div>

  <!-- 开发期扫描入口（正式交付时应移到 E 的管理端） -->
  <div class="card">
    <h2 style="margin-top:0">维护操作（开发期自测）</h2>
    <form class="inline" method="post" action="${pageContext.request.contextPath}/reader/myLoan">
      <input type="hidden" name="action" value="scanOverdue">
      <input type="hidden" name="debugReaderId" value="${param.debugReaderId}">
      <button type="submit" class="ghost">逾期扫描</button>
    </form>
    <form class="inline" method="post" action="${pageContext.request.contextPath}/reader/myLoan">
      <input type="hidden" name="action" value="scanExpired">
      <input type="hidden" name="debugReaderId" value="${param.debugReaderId}">
      <button type="submit" class="ghost">到书保留过期扫描</button>
    </form>
    <p class="hint">组长 README 第 9 节说明当前无调度器，逾期/过期扫描需手动触发；交付时应由管理端按钮调用
      <code>BorrowService.scanOverdue()</code> / <code>scanExpiredHolds()</code>。</p>
  </div>

  <div class="links">
    <a class="primary" href="${pageContext.request.contextPath}/books">返回图书检索（主页）</a>
    <a href="${pageContext.request.contextPath}/reader/borrow">借书 / 预约入口</a>
  </div>
</div>
</body>
</html>
