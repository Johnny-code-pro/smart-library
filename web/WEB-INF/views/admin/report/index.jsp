<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<!DOCTYPE html>
<html lang="zh-CN">
<head>
    <meta charset="UTF-8">
    <title>统计报表 - 智慧图书借阅系统</title>
    <link rel="stylesheet" href="${ctx}/static/css/admin.css">
</head>
<body>
<jsp:include page="/WEB-INF/views/admin/nav.jsp">
    <jsp:param name="active" value="report"/>
</jsp:include>

<div class="wrap">
    <c:if test="${not empty param.msg}">
        <div class="flash ok">${param.msg}</div>
    </c:if>
    <c:if test="${not empty param.err}">
        <div class="flash err">${param.err}</div>
    </c:if>

    <div class="tabs">
        <a class="${view == 'top' ? 'active' : ''}" href="${ctx}/admin/report/top">借阅排行 TOP N</a>
        <a class="${view == 'overdue' ? 'active' : ''}" href="${ctx}/admin/report/overdue">逾期未还清单</a>
        <a class="${view == 'daily' ? 'active' : ''}" href="${ctx}/admin/report/daily">按日借还趋势</a>
        <a class="${view == 'stock' ? 'active' : ''}" href="${ctx}/admin/report/stock">藏量 vs 在借</a>
    </div>

    <%-- ================= 报表一：借阅排行 TOP N ================= --%>
    <c:if test="${view == 'top'}">
        <div class="card">
            <form class="toolbar" method="get" action="${ctx}/admin/report/top" style="margin-bottom:14px">
                <label>取前</label>
                <select name="topN">
                    <option value="10" ${topN == 10 ? 'selected' : ''}>10 名</option>
                    <option value="20" ${topN == 20 ? 'selected' : ''}>20 名</option>
                    <option value="30" ${topN == 30 ? 'selected' : ''}>30 名</option>
                </select>
                <button class="btn primary" type="submit">刷新</button>
                <span class="muted" style="margin-left:auto">口径：borrow 表按 book_id 分组统计借阅次数，降序取前 N</span>
            </form>
            <table>
                <thead>
                <tr>
                    <th style="width:60px">名次</th>
                    <th>书名</th>
                    <th>作者</th>
                    <th>分类</th>
                    <th style="width:110px">借阅次数</th>
                </tr>
                </thead>
                <tbody>
                <c:forEach var="row" items="${topList}" varStatus="st">
                    <tr>
                        <td class="num">${st.index + 1}</td>
                        <td>${row.title}</td>
                        <td class="muted">${row.author}</td>
                        <td>${row.categoryName}</td>
                        <td class="num">${row.borrowCount}</td>
                    </tr>
                </c:forEach>
                <c:if test="${empty topList}">
                    <tr><td colspan="5" class="empty">暂无借阅记录，先跑几笔借书再来看排行</td></tr>
                </c:if>
                </tbody>
            </table>
        </div>
    </c:if>

    <%-- ================= 报表二：逾期未还清单 ================= --%>
    <c:if test="${view == 'overdue'}">
        <div class="card">
            <div class="stat" style="margin-bottom:14px">
                <div class="item"><b>${overdueCount}</b><span>条逾期未还</span></div>
            </div>
            <table>
                <thead>
                <tr>
                    <th style="width:80px">借阅号</th>
                    <th>证号</th>
                    <th>读者</th>
                    <th>电话</th>
                    <th>书名</th>
                    <th>借出时间</th>
                    <th>应还时间</th>
                    <th style="width:100px">逾期天数</th>
                </tr>
                </thead>
                <tbody>
                <c:forEach var="row" items="${overdueList}">
                    <tr>
                        <td class="muted">${row.borrowId}</td>
                        <td class="muted">${row.cardNo}</td>
                        <td>${row.readerName}</td>
                        <td class="muted">${empty row.phone ? '—' : row.phone}</td>
                        <td>${row.title}</td>
                        <td class="muted">${row.borrowTimeText}</td>
                        <td class="muted">${row.dueTimeText}</td>
                        <td><span class="tag bad">${row.overdueDays} 天</span></td>
                    </tr>
                </c:forEach>
                <c:if test="${empty overdueList}">
                    <tr><td colspan="8" class="empty">当前没有逾期未还的图书</td></tr>
                </c:if>
                </tbody>
            </table>
        </div>
    </c:if>

    <%-- ================= 报表三：按日借还趋势（纯 CSS 柱状图） ================= --%>
    <c:if test="${view == 'daily'}">
        <div class="card">
            <form class="toolbar" method="get" action="${ctx}/admin/report/daily" style="margin-bottom:14px">
                <label>统计最近</label>
                <select name="days">
                    <option value="7" ${days == 7 ? 'selected' : ''}>7 天</option>
                    <option value="14" ${days == 14 ? 'selected' : ''}>14 天</option>
                    <option value="30" ${days == 30 ? 'selected' : ''}>30 天</option>
                </select>
                <button class="btn primary" type="submit">刷新</button>
                <span class="muted" style="margin-left:auto">无借还记录的日子也补 0，柱高按当日最大值等比缩放</span>
            </form>

            <div class="stat" style="margin-bottom:16px">
                <div class="item"><b>${sumBorrow}</b><span>区间借出合计</span></div>
                <div class="item"><b>${sumReturn}</b><span>区间归还合计</span></div>
                <div class="item"><b>${maxDaily}</b><span>单日峰值</span></div>
            </div>

            <div class="legend">
                <span><i class="b1"></i>借出</span>
                <span><i class="b2"></i>归还</span>
            </div>

            <%-- 柱状图：全部由 div + 百分比高度画出来，没有任何图表库 --%>
            <div class="chart">
                <c:forEach var="row" items="${dailyList}">
                    <div class="chart-col" title="${row.statDateFull} 借 ${row.borrowCount} / 还 ${row.returnCount}">
                        <div class="chart-bar" style="height:${row.borrowCount * 100 / maxDaily}%"></div>
                        <div class="chart-bar alt" style="height:${row.returnCount * 100 / maxDaily}%"></div>
                    </div>
                </c:forEach>
            </div>
            <div class="chart-x">
                <c:forEach var="row" items="${dailyList}">
                    <span>${row.statDateShort}</span>
                </c:forEach>
            </div>

            <c:if test="${sumBorrow == 0 && sumReturn == 0}">
                <p class="muted" style="margin-top:14px">
                    该区间没有借还记录（柱子均为最小值）。做几笔借还操作后再回来看，柱子会随数据变化。
                </p>
            </c:if>
        </div>

        <div class="card">
            <h2>明细数据</h2>
            <table>
                <thead>
                <tr><th>日期</th><th>借出</th><th>归还</th><th style="width:40%">柱高对比</th></tr>
                </thead>
                <tbody>
                <c:forEach var="row" items="${dailyList}">
                    <tr>
                        <td>${row.statDateFull}</td>
                        <td class="num">${row.borrowCount}</td>
                        <td class="num">${row.returnCount}</td>
                        <td>
                            <div class="hbar">
                                <div class="track"><div class="fill" style="width:${row.borrowCount * 100 / maxDaily}%"></div></div>
                                <span class="val">借 ${row.borrowCount} / 还 ${row.returnCount}</span>
                            </div>
                        </td>
                    </tr>
                </c:forEach>
                </tbody>
            </table>
        </div>
    </c:if>

    <%-- ================= 报表四：藏量 vs 在借量 ================= --%>
    <c:if test="${view == 'stock'}">
        <c:set var="sumTotal" value="0"/>
        <c:set var="sumBorrowed" value="0"/>
        <c:forEach var="row" items="${stockList}">
            <c:set var="sumTotal" value="${sumTotal + row.totalCount}"/>
            <c:set var="sumBorrowed" value="${sumBorrowed + row.borrowedCount}"/>
        </c:forEach>

        <div class="card">
            <div class="stat" style="margin-bottom:16px">
                <div class="item"><b>${sumTotal}</b><span>馆藏总册数</span></div>
                <div class="item"><b>${sumBorrowed}</b><span>当前在借册数</span></div>
                <div class="item"><b>${sumTotal - sumBorrowed}</b><span>可借册数</span></div>
                <div class="item"><b>${stockBookCount}</b><span>书目种类</span></div>
            </div>
            <div class="legend">
                <span><i class="b1"></i>在借比例</span>
                <span class="muted">条形长度为「在借 / 总册数」，超过 60% 标黄</span>
            </div>
        </div>

        <div class="card">
            <c:forEach var="row" items="${stockList}">
                <div class="hbar">
                    <span class="name" title="${row.title}">${row.title}</span>
                    <div class="track">
                        <div class="fill ${row.borrowedCount * 100 / row.totalCount >= 60 ? 'warn' : ''}"
                             style="width:${row.borrowedCount * 100 / row.totalCount}%"></div>
                    </div>
                    <span class="val">在借 ${row.borrowedCount} / 共 ${row.totalCount}（${row.borrowRate}%）</span>
                </div>
            </c:forEach>
            <c:if test="${empty stockList}">
                <p class="empty">暂无馆藏数据</p>
            </c:if>
        </div>
    </c:if>
</div>
</body>
</html>
