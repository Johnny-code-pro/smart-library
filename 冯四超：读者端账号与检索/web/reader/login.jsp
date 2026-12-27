<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<%--
    读者登录页  F02 / UI-01
    设计：左侧实时数据可视化（馆藏/读者/今日借还/借阅排行 TOP5），右侧极简登录表单。
    数据：GET /public/stats （仅聚合值，不含个人信息，未登录可访问）
    技术约定：只用 EL + JSTL，不写 scriptlet；表单回填走 c:out 转义
--%>
<!DOCTYPE html>
<html lang="zh-CN">
<head>
<meta charset="UTF-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>读者登录 · 智慧图书借阅与信用管理系统</title>
<link rel="stylesheet" href="${pageContext.request.contextPath}/css/common.css">
<style>
* { box-sizing: border-box; }
html, body { height: 100%; margin: 0; }
body {
    display: flex; overflow: hidden;
    font-family: "Microsoft YaHei", "PingFang SC", Arial, sans-serif;
    background: #0b1220; color: #e2e8f0;
}
.visual {
    flex: 1 1 58%; min-width: 0; padding: 40px 48px;
    display: flex; flex-direction: column; gap: 22px; overflow: hidden;
    background:
        radial-gradient(1200px 600px at 10% 0%, rgba(37, 99, 235, .35), transparent 60%),
        radial-gradient(900px 500px at 90% 100%, rgba(14, 165, 233, .28), transparent 60%),
        linear-gradient(160deg, #0b1220 0%, #101a30 55%, #0b1220 100%);
}
.brand-row { display: flex; align-items: center; gap: 14px; }
.brand-mark {
    width: 44px; height: 44px; flex: 0 0 44px; border-radius: 12px;
    background: linear-gradient(135deg, #2563eb, #0ea5e9);
    display: flex; align-items: center; justify-content: center;
    font-size: 22px; font-weight: 700; color: #fff;
    box-shadow: 0 8px 20px rgba(37, 99, 235, .45);
}
.brand-title { font-size: 22px; font-weight: 700; letter-spacing: .5px; }
.brand-sub { font-size: 12.5px; color: #7f8ea8; margin-top: 2px; letter-spacing: 2px; }
.kpi-grid { display: grid; grid-template-columns: repeat(4, minmax(0, 1fr)); gap: 14px; }
.kpi {
    padding: 16px 18px; border-radius: 14px; position: relative; overflow: hidden;
    background: linear-gradient(180deg, rgba(30, 41, 59, .85), rgba(15, 23, 42, .85));
    border: 1px solid rgba(59, 130, 246, .22);
}
.kpi::after {
    content: ''; position: absolute; left: 0; top: 0; width: 3px; height: 100%;
    background: linear-gradient(180deg, #38bdf8, #2563eb);
}
.kpi-label { font-size: 12px; color: #8ba0bd; letter-spacing: .5px; }
.kpi-value {
    margin-top: 6px; font-size: 30px; font-weight: 700; line-height: 1.1;
    font-variant-numeric: tabular-nums;
    background: linear-gradient(180deg, #ffffff, #93c5fd);
    -webkit-background-clip: text; background-clip: text; color: transparent;
}
.kpi-unit { font-size: 12px; color: #64748b; margin-left: 3px; -webkit-text-fill-color: #64748b; }
.panel { flex: 1 1 auto; min-height: 0; display: grid; grid-template-columns: 1.1fr 1fr; gap: 16px; }
.card {
    padding: 18px 20px; border-radius: 14px;
    background: linear-gradient(180deg, rgba(30, 41, 59, .8), rgba(15, 23, 42, .8));
    border: 1px solid rgba(59, 130, 246, .2);
    display: flex; flex-direction: column; min-height: 0;
}
.card-title {
    font-size: 13px; color: #9fb3cd; letter-spacing: 1px; margin-bottom: 14px;
    display: flex; align-items: center; gap: 8px;
}
.card-title::before {
    content: ''; width: 4px; height: 14px; border-radius: 2px;
    background: linear-gradient(180deg, #38bdf8, #2563eb);
}
.rank { list-style: none; margin: 0; padding: 0; display: flex; flex-direction: column; gap: 11px; }
.rank li { display: flex; align-items: center; gap: 10px; font-size: 13px; }
.rank .no {
    width: 20px; height: 20px; flex: 0 0 20px; border-radius: 6px;
    font-size: 11px; font-weight: 700;
    display: flex; align-items: center; justify-content: center;
    background: rgba(59, 130, 246, .18); color: #93c5fd;
}
.rank li:nth-child(1) .no { background: linear-gradient(135deg, #f59e0b, #f97316); color: #fff; }
.rank li:nth-child(2) .no { background: linear-gradient(135deg, #94a3b8, #cbd5e1); color: #1e293b; }
.rank li:nth-child(3) .no { background: linear-gradient(135deg, #b45309, #d97706); color: #fff; }
.rank .bar-wrap { flex: 1 1 auto; min-width: 0; }
.rank .name { display: block; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; color: #dbeafe; margin-bottom: 4px; }
.rank .track { height: 5px; border-radius: 3px; background: rgba(148, 163, 184, .18); overflow: hidden; }
.rank .fill { height: 100%; border-radius: 3px; background: linear-gradient(90deg, #38bdf8, #2563eb); transition: width .6s ease; }
.rank .cnt { flex: 0 0 auto; font-size: 12px; color: #7dd3fc; font-variant-numeric: tabular-nums; }
.rank-empty { color: #64748b; font-size: 12.5px; }
.trend { flex: 1 1 auto; display: flex; align-items: flex-end; gap: 10px; min-height: 90px; }
.trend .col { flex: 1 1 0; height: 100%; display: flex; flex-direction: column; align-items: center; justify-content: flex-end; gap: 5px; }
.trend .bars { display: flex; align-items: flex-end; gap: 3px; height: 100%; width: 100%; justify-content: center; }
.trend .b1, .trend .b2 { width: 9px; border-radius: 3px 3px 0 0; min-height: 2px; }
.trend .b1 { background: linear-gradient(180deg, #38bdf8, #2563eb); }
.trend .b2 { background: linear-gradient(180deg, #34d399, #059669); }
.trend .d { font-size: 10px; color: #64748b; white-space: nowrap; }
.legend { display: flex; gap: 14px; font-size: 11.5px; color: #8ba0bd; margin-top: 10px; }
.legend i { display: inline-block; width: 8px; height: 8px; border-radius: 2px; margin-right: 5px; }
.legend .l1 i { background: #38bdf8; }
.legend .l2 i { background: #34d399; }
.login-side {
    flex: 0 0 42%; max-width: 520px; min-width: 380px;
    background: #f8fafc; color: #0f172a;
    display: flex; align-items: center; justify-content: center; padding: 40px 44px;
}
.login-box { width: 100%; max-width: 360px; }
.login-box h1 { margin: 0 0 6px; font-size: 26px; letter-spacing: .5px; }
.login-box .tip { margin: 0 0 28px; font-size: 13px; color: #64748b; }
.field { margin-bottom: 18px; }
.field label { display: block; font-size: 12.5px; color: #475569; margin-bottom: 7px; }
.field input {
    width: 100%; padding: 13px 14px; font-size: 15px;
    border: 1.5px solid #e2e8f0; border-radius: 10px; background: #fff; color: #0f172a;
    outline: none; transition: border-color .16s, box-shadow .16s;
}
.field input:focus { border-color: #2563eb; box-shadow: 0 0 0 4px rgba(37, 99, 235, .12); }
.field input::placeholder { color: #a8b3c4; }
.captcha-row { display: flex; gap: 10px; align-items: stretch; }
.captcha-row input { flex: 1 1 auto; min-width: 0; letter-spacing: 2px; }
.captcha-img {
    flex: 0 0 auto; width: 128px; height: 46px;
    border: 1.5px solid #e2e8f0; border-radius: 10px;
    background: #f8fafc; cursor: pointer; display: block;
    transition: border-color .16s, box-shadow .16s;
}
.captcha-img:hover { border-color: #2563eb; box-shadow: 0 0 0 3px rgba(37, 99, 235, .1); }
.captcha-hint { margin-top: 7px; font-size: 12px; color: #94a3b8; }
.captcha-hint a { color: #2563eb; text-decoration: none; }
.captcha-hint a:hover { text-decoration: underline; }
.btn-login {
    width: 100%; padding: 14px; margin-top: 6px; font-size: 16px; font-weight: 600;
    letter-spacing: 4px; color: #fff; border: 0; border-radius: 10px; cursor: pointer;
    background: linear-gradient(135deg, #2563eb, #1d4ed8);
    box-shadow: 0 10px 24px rgba(37, 99, 235, .32);
    transition: transform .12s, box-shadow .12s;
}
.btn-login:hover { transform: translateY(-1px); box-shadow: 0 14px 28px rgba(37, 99, 235, .4); }
.btn-login:active { transform: translateY(0); }
.msg { padding: 11px 13px; border-radius: 9px; font-size: 13px; margin-bottom: 18px; line-height: 1.55; }
.msg-error { background: #fef2f2; border: 1px solid #fecaca; color: #b91c1c; }
.msg-ok { background: #f0fdf4; border: 1px solid #bbf7d0; color: #15803d; }
.msg-info { background: #eff6ff; border: 1px solid #bfdbfe; color: #1d4ed8; }
.links { margin-top: 22px; font-size: 13px; color: #64748b; display: flex; justify-content: space-between; }
.links a { color: #2563eb; text-decoration: none; }
.links a:hover { text-decoration: underline; }
.demo-tip { margin-top: 26px; padding: 12px 14px; background: #f1f5f9; border-radius: 9px; font-size: 12px; color: #64748b; line-height: 1.8; }
.demo-tip code { background: #e2e8f0; padding: 1px 5px; border-radius: 4px; color: #334155; }
@media (max-width: 1024px) {
    body { flex-direction: column; overflow: auto; }
    .visual { flex: 0 0 auto; padding: 28px 22px; gap: 16px; }
    .kpi-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); }
    .panel { grid-template-columns: 1fr; }
    .login-side { flex: 0 0 auto; max-width: none; min-width: 0; padding: 34px 24px 48px; }
}
</style>
</head>
<body>
<section class="visual">
    <div class="brand-row">
        <div class="brand-mark">书</div>
        <div>
            <div class="brand-title">智慧图书借阅与信用管理系统</div>
            <div class="brand-sub">SMART LIBRARY · CREDIT SYSTEM</div>
        </div>
    </div>
    <div class="kpi-grid">
        <div class="kpi">
            <div class="kpi-label">馆藏总册数</div>
            <div class="kpi-value" id="kpiCopies" data-unit="册">—</div>
        </div>
        <div class="kpi">
            <div class="kpi-label">在册读者</div>
            <div class="kpi-value" id="kpiReaders" data-unit="人">—</div>
        </div>
        <div class="kpi">
            <div class="kpi-label">今日借出</div>
            <div class="kpi-value" id="kpiTodayBorrow" data-unit="册">—</div>
        </div>
        <div class="kpi">
            <div class="kpi-label">累计借阅</div>
            <div class="kpi-value" id="kpiTotalBorrow" data-unit="次">—</div>
        </div>
    </div>
    <div class="panel">
        <div class="card">
            <div class="card-title">借阅热度排行 TOP 5</div>
            <ul class="rank" id="rankList">
                <li class="rank-empty">数据加载中…</li>
            </ul>
        </div>
        <div class="card">
            <div class="card-title">近 7 日借出 / 归还</div>
            <div class="trend" id="trendBox"></div>
            <div class="legend">
                <span class="l1"><i></i>借出</span>
                <span class="l2"><i></i>归还</span>
            </div>
        </div>
    </div>
</section>
<section class="login-side">
    <div class="login-box">
        <h1>读者登录</h1>
        <p class="tip">使用借书证号与密码登录</p>

        <c:if test="${not empty errorMessage}">
            <div class="msg msg-error"><c:out value="${errorMessage}"/></div>
        </c:if>
        <c:if test="${param.registered eq '1'}">
            <div class="msg msg-ok">
                注册成功！您的借书证号是 <strong><c:out value="${param.cardNo}"/></strong>，请牢记并用它登录。
            </div>
        </c:if>
        <c:if test="${param.logout eq '1'}">
            <div class="msg msg-info">您已安全退出登录</div>
        </c:if>

        <form name="loginForm" method="post" action="${ctx}/login" onsubmit="return checkLogin();">
            <div class="field">
                <label for="cardNo">借书证号</label>
                <input type="text" id="cardNo" name="cardNo" maxlength="20"
                       value="<c:out value='${empty cardNo ? param.cardNo : cardNo}'/>"
                       placeholder="R20250001" autocomplete="username" autofocus>
            </div>
            <div class="field">
                <label for="password">密码</label>
                <input type="password" id="password" name="password" maxlength="16"
                       placeholder="请输入密码" autocomplete="current-password">
            </div>
            <div class="field">
                <label for="captcha">验证码</label>
                <div class="captcha-row">
                    <input type="text" id="captcha" name="captcha" maxlength="4"
                           placeholder="图中 4 位数字" autocomplete="off" inputmode="numeric">
                    <img class="captcha-img" id="captchaImg" alt="验证码，点击换一张" title="点击换一张">
                </div>
                <div class="captcha-hint">看不清？<a href="#" id="captchaRefresh">点击换一张</a></div>
            </div>
            <button type="submit" class="btn-login">登 录</button>
        </form>

        <div class="links">
            <a href="${ctx}/register">没有证号？立即注册</a>
            <a href="${ctx}/adminLogin.jsp">管理员登录 →</a>
        </div>

        <div class="demo-tip">
            演示账号：读者 <code>R20250001</code> / <code>123456</code>
        </div>
    </div>
</section>
<script>
function checkLogin() {
    var form = document.loginForm;
    var cardNo = form.cardNo.value.replace(/\s/g, "");
    if (cardNo.length === 0) {
        alert("请输入借书证号");
        form.cardNo.focus();
        return false;
    }
    if (form.password.value.length === 0) {
        alert("请输入密码");
        form.password.focus();
        return false;
    }
    if (!/^\d{4}$/.test(form.captcha.value.replace(/\s/g, ""))) {
        alert("请输入图中的 4 位数字验证码");
        form.captcha.focus();
        return false;
    }
    return true;
}

/* 验证码图片：答案只在服务端 Session，页面只负责发请求与刷新，绝不接触答案本身 */
(function () {
    var img = document.getElementById("captchaImg");
    var link = document.getElementById("captchaRefresh");
    var box = document.getElementById("captcha");

    function refresh() {
        var t = new Date().getTime();
        img.src = "${pageContext.request.contextPath}/public/captcha?t=" + t;
        if (box) { box.value = ""; }
    }

    if (img) {
        img.addEventListener("click", refresh);
        // 每次页面渲染都重新取一张：登录失败回到本页时，旧验证码已被服务端作废，
        // 必须重新请求，保证 Session 里的答案与用户看到的图一致
        refresh();
    }
    if (link) {
        link.addEventListener("click", function (e) {
            e.preventDefault();
            refresh();
        });
    }
})();

(function () {
    var ctxPath = "${pageContext.request.contextPath}";

    function num(v) {
        return (v === null || v === undefined) ? 0 : Number(v);
    }
    function setKpi(id, value) {
        var el = document.getElementById(id);
        if (!el) { return; }
        var unit = el.getAttribute('data-unit') || '';
        el.innerHTML = num(value).toLocaleString('zh-CN')
            + '<span class="kpi-unit">' + unit + '</span>';
    }
    function renderRank(list) {
        var box = document.getElementById('rankList');
        if (!list || list.length === 0) {
            box.innerHTML = '<li class="rank-empty">暂无借阅记录</li>';
            return;
        }
        var max = 1, i;
        for (i = 0; i < list.length; i++) {
            max = Math.max(max, num(list[i].count));
        }
        var html = '';
        for (i = 0; i < list.length; i++) {
            var it = list[i];
            var w = Math.max(6, Math.round(num(it.count) * 100 / max));
            var t = (it.title || '').replace(/</g, '&lt;');
            html += '<li><span class="no">' + (i + 1) + '</span>'
                 + '<span class="bar-wrap">'
                 + '<span class="name" title="' + t + '">' + t + '</span>'
                 + '<span class="track"><span class="fill" style="width:' + w + '%"></span></span>'
                 + '</span>'
                 + '<span class="cnt">' + num(it.count) + ' 次</span></li>';
        }
        box.innerHTML = html;
    }
    function renderTrend(list) {
        var box = document.getElementById('trendBox');
        if (!list || list.length === 0) {
            box.innerHTML = '<div class="rank-empty">暂无数据</div>';
            return;
        }
        var max = 1, i;
        for (i = 0; i < list.length; i++) {
            max = Math.max(max, num(list[i].borrow), num(list[i].ret));
        }
        var html = '';
        for (i = 0; i < list.length; i++) {
            var it = list[i];
            var h1 = Math.max(2, Math.round(num(it.borrow) * 100 / max));
            var h2 = Math.max(2, Math.round(num(it.ret) * 100 / max));
            var label = (it.date || '').slice(5);
            html += '<div class="col" title="' + it.date + ' 借出 ' + num(it.borrow)
                 + ' / 归还 ' + num(it.ret) + '">'
                 + '<div class="bars">'
                 + '<div class="b1" style="height:' + h1 + '%"></div>'
                 + '<div class="b2" style="height:' + h2 + '%"></div>'
                 + '</div><div class="d">' + label + '</div></div>';
        }
        box.innerHTML = html;
    }
    function load() {
        var xhr = new XMLHttpRequest();
        xhr.open('GET', ctxPath + '/public/stats', true);
        xhr.setRequestHeader('Accept', 'application/json');
        xhr.onreadystatechange = function () {
            if (xhr.readyState !== 4) { return; }
            var data = null;
            if (xhr.status === 200) {
                try { data = JSON.parse(xhr.responseText); } catch (e) { data = null; }
            }
            if (!data || !data.ok) {
                renderRank([]);
                renderTrend([]);
                return;
            }
            var ov = data.overview || {};
            setKpi('kpiCopies', ov.totalCopies);
            setKpi('kpiReaders', ov.readerCount);
            setKpi('kpiTodayBorrow', ov.todayBorrow);
            setKpi('kpiTotalBorrow', ov.borrowTotal);
            renderRank(data.top);
            renderTrend(data.daily);
        };
        xhr.send();
    }
    load();
})();
</script>
</body>
</html>
