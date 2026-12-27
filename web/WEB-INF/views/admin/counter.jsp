<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<!DOCTYPE html>
<html lang="zh-CN">
<head>
    <meta charset="UTF-8">
    <title>柜台办理 - 智慧图书借阅系统</title>
    <link rel="stylesheet" href="${ctx}/static/css/admin.css">
</head>
<body>
<jsp:include page="/WEB-INF/views/admin/nav.jsp">
    <jsp:param name="active" value="counter"/>
</jsp:include>

<div class="wrap">
    <c:if test="${not empty msg}">
        <div class="flash ok"><c:out value="${msg}"/></div>
    </c:if>
    <c:if test="${not empty err}">
        <div class="flash err"><c:out value="${err}"/></div>
    </c:if>

    <div class="card">
        <h2>柜台办理（代借 / 代还 / 遗失赔偿）</h2>
        <p class="hint">
            读者到馆办理时使用。借书校验与读者自助完全一致（额度、信用分、停借、库存、重复借），
            还书会自动结算逾期罚金并处理预约保留；读者把书弄丢了就在这里登记遗失，
            系统会生成赔偿罚金、关闭借阅记录、扣减库存并扣信用分。
        </p>
        <form class="toolbar" method="get" action="${ctx}/admin/counter">
            <input type="text" name="cardNo" value="<c:out value='${param.cardNo}'/>"
                   placeholder="输入借书证号可缩小范围，如 R20250001" maxlength="20">
            <button type="submit" class="btn primary">调入读者</button>
            <a class="btn" href="${ctx}/admin/counter">显示全馆在借</a>
        </form>
    </div>

    <c:if test="${not empty reader}">
        <div class="card">
            <h2>读者信息</h2>
            <table class="table">
                <tr>
                    <th style="width:120px">姓名</th>
                    <td><c:out value="${reader.realName}"/></td>
                    <th style="width:120px">借书证号</th>
                    <td><c:out value="${reader.cardNo}"/></td>
                </tr>
                <tr>
                    <th>信用分</th>
                    <td><c:out value="${reader.creditScore}"/> / 100</td>
                    <th>在借 / 上限</th>
                    <td><c:out value="${borrowingCount}"/> / <c:out value="${reader.maxBorrow}"/> 册</td>
                </tr>
                <tr>
                    <th>账户状态</th>
                    <td>
                        <c:choose>
                            <c:when test="${reader.status == 1}"><span class="tag ok">正常</span></c:when>
                            <c:otherwise><span class="tag bad">已冻结</span></c:otherwise>
                        </c:choose>
                    </td>
                    <th>学院</th>
                    <td><c:out value="${empty reader.college ? '—' : reader.college}"/></td>
                </tr>
            </table>
        </div>

        <div class="card">
            <h2>代借（把书借给该读者）</h2>
            <form method="post" action="${ctx}/admin/counter"
                  onsubmit="return confirm('确认替该读者办理借书？');">
                <input type="hidden" name="action" value="borrow">
                <input type="hidden" name="cardNo" value="<c:out value='${reader.cardNo}'/>">
                <div class="toolbar">
                    <input type="number" name="bookId" min="1" placeholder="图书 ID（推荐）">
                    <span class="hint">或</span>
                    <input type="text" name="isbn" maxlength="20" placeholder="ISBN">
                    <button type="submit" class="btn primary">办理借出</button>
                    <a class="btn" href="${ctx}/admin/book/list">去图书列表查 ID</a>
                </div>
            </form>
        </div>
    </c:if>

    <%-- 在借清单独立于读者区块：不调入读者时展示全馆在借，功能入口始终可见 --%>
    <div class="card">
        <h2>代还 / 遗失赔偿</h2>
        <p class="hint">
            <c:choose>
                <c:when test="${not empty reader}">
                    当前只显示 <c:out value="${reader.realName}"/>（<c:out value="${reader.cardNo}"/>）的在借图书。
                    <a href="${ctx}/admin/counter">切换为全馆在借</a>
                </c:when>
                <c:otherwise>
                    当前显示全馆最近的在借图书（最多 ${loanListLimit} 条）。
                    输入借书证号点「调入读者」可只看某一位读者的。
                </c:otherwise>
            </c:choose>
        </p>
        <c:choose>
            <c:when test="${empty loans}">
                <p class="empty">
                    <c:choose>
                        <c:when test="${not empty reader}">该读者当前没有在借图书，无需代还或登记遗失。</c:when>
                        <c:otherwise>全馆当前没有在借图书。等读者借书后，这里会出现「办理还书」和「登记遗失」按钮。</c:otherwise>
                    </c:choose>
                </p>
            </c:when>
            <c:otherwise>
                <table class="table">
                    <thead>
                    <tr>
                        <th>记录ID</th>
                        <th>读者</th>
                        <th>书名</th>
                        <th>借出时间</th>
                        <th>应还时间</th>
                        <th>续借</th>
                        <th>状态</th>
                        <th>操作</th>
                    </tr>
                    </thead>
                    <tbody>
                    <c:forEach var="b" items="${loans}">
                        <tr>
                            <td><c:out value="${b.borrowId}"/></td>
                            <td>
                                <c:out value="${empty b.readerName ? '—' : b.readerName}"/>
                                <div class="sub">读者 ID ${b.readerId}</div>
                            </td>
                            <td><c:out value="${b.bookTitle}"/></td>
                            <td>${b.borrowTime}</td>
                            <td>${b.dueTime}</td>
                            <td><c:out value="${b.renewCount}"/> 次</td>
                            <td>
                                <c:choose>
                                    <c:when test="${b.status == 2}"><span class="tag bad">逾期</span></c:when>
                                    <c:otherwise><span class="tag">在借</span></c:otherwise>
                                </c:choose>
                            </td>
                            <td>
                                <div class="op-row">
                                    <form method="post" action="${ctx}/admin/counter" style="margin:0"
                                          onsubmit="return confirm('确认办理还书？逾期将自动生成罚金。');">
                                        <input type="hidden" name="action" value="return">
                                        <input type="hidden" name="cardNo" value="<c:out value='${reader.cardNo}'/>">
                                        <input type="hidden" name="borrowId" value="${b.borrowId}">
                                        <button type="submit" class="btn mini primary">办理还书</button>
                                    </form>
                                    <form method="post" action="${ctx}/admin/counter" style="margin:0"
                                          onsubmit="return confirm('确认该书已遗失？将按左侧金额生成赔偿罚金，并关闭这条借阅记录，操作不可撤销。');">
                                        <input type="hidden" name="action" value="lost">
                                        <input type="hidden" name="cardNo" value="<c:out value='${reader.cardNo}'/>">
                                        <input type="hidden" name="borrowId" value="${b.borrowId}">
                                        <input type="number" name="amount" step="0.01" min="0" style="width:76px"
                                               value="${bookPrices[b.borrowId]}"
                                               title="赔偿金额（元），默认按图书定价">
                                        <button type="submit" class="btn mini">登记遗失</button>
                                    </form>
                                </div>
                            </td>
                        </tr>
                    </c:forEach>
                    </tbody>
                </table>
            </c:otherwise>
        </c:choose>
        <p class="hint">
            「登记遗失」会一次性完成：生成赔偿罚金（类型「丢失」、状态未缴）→ 关闭借阅记录 →
            该书总册数减 1 → 读者信用分 -5，全过程在一个事务里，任一步失败整笔回滚。
            赔偿金额默认取图书定价，可现场改；读者缴清后信用分按缴费流程恢复。
            整册批量报损（读者已归还、只是馆藏盘点少了一册）仍请走「图书管理 → 库存维护」。
        </p>
    </div>
</div>
</body>
</html>
