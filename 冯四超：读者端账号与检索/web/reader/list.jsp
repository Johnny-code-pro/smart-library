<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%--
    图书检索页  F03 / UI-01
    交互：输入关键字即时模糊检索（300ms 防抖）、切分类立即筛选、勾选仅看可借立即生效，
         结果区局部刷新，不整页跳转，也不用点「查询」。
    降级：JS 不可用时表单仍可 GET 提交（Enter 或 noscript 里的查询按钮）。
    技术约定：只用 EL + JSTL，不写 scriptlet；结果片段见 _bookList.jsp
--%>
<c:set var="pageTitle" value="图书检索"/>
<%@ include file="/reader/common/header.jsp" %>

<h1 class="page-title">图书检索</h1>
<p class="page-desc">输入关键字即时匹配书名、作者与 ISBN，选择分类立即筛选；列表显示当前可借册数</p>

<div class="search-panel">
    <form class="search-form" id="searchForm" method="get" action="${ctx}/books" autocomplete="off">
        <div class="search-field">
            <svg class="search-icon" viewBox="0 0 20 20" aria-hidden="true">
                <circle cx="9" cy="9" r="6"></circle>
                <line x1="13.6" y1="13.6" x2="18" y2="18"></line>
            </svg>
            <input type="text" id="keyword" name="keyword" maxlength="50"
                   value="<c:out value='${keyword}'/>" placeholder="搜索书名、作者或 ISBN…"
                   aria-label="关键字">
            <button type="button" class="search-clear" id="clearKeyword" aria-label="清空关键字" hidden>&times;</button>
        </div>

        <div class="search-select">
            <select id="category" name="category" aria-label="分类">
                <option value="">全部分类</option>
                <c:forEach items="${categories}" var="cat">
                    <option value="<c:out value='${cat}'/>" ${cat eq category ? 'selected' : ''}><c:out value="${cat}"/></option>
                </c:forEach>
            </select>
        </div>

        <label class="switch-pill">
            <input type="checkbox" id="onlyAvailable" name="onlyAvailable" value="1"
                   ${onlyAvailable eq '1' ? 'checked' : ''}>
            <span>仅看可借</span>
        </label>

        <button type="button" class="btn-reset" id="resetSearch">重置</button>

        <noscript>
            <button type="submit" class="btn btn-primary btn-sm">查 询</button>
        </noscript>
    </form>
    <div class="search-live" id="searchLive" aria-live="polite"></div>
</div>

<div class="book-list-box" id="bookListBox">
    <%@ include file="/reader/_bookList.jsp" %>
</div>

<script>
(function () {
    var ctx = "${ctx}";
    var form = document.getElementById("searchForm");
    var input = document.getElementById("keyword");
    var cat = document.getElementById("category");
    var only = document.getElementById("onlyAvailable");
    var clearBtn = document.getElementById("clearKeyword");
    var resetBtn = document.getElementById("resetSearch");
    var box = document.getElementById("bookListBox");
    var live = document.getElementById("searchLive");

    var timer = null;
    var seq = 0;
    var DEBOUNCE = 300;

    function query(pageNo) {
        var parts = [];
        var kw = input.value.replace(/^\s+|\s+$/g, "");
        if (kw) { parts.push("keyword=" + encodeURIComponent(kw)); }
        if (cat.value) { parts.push("category=" + encodeURIComponent(cat.value)); }
        if (only.checked) { parts.push("onlyAvailable=1"); }
        parts.push("pageNo=" + (pageNo || 1));
        return parts.join("&");
    }

    function setLoading(on, text) {
        box.classList[on ? "add" : "remove"]("is-loading");
        if (live) { live.textContent = on ? (text || "正在检索…") : ""; }
    }

    function load(pageNo, updateUrl) {
        var q = query(pageNo);
        var ticket = ++seq;
        setLoading(true);

        // 用 XMLHttpRequest，与登录页、邮箱验证码、管理端助手保持同一种写法
        var xhr = new XMLHttpRequest();
        xhr.open("GET", ctx + "/books?" + q + "&ajax=1", true);
        xhr.setRequestHeader("X-Requested-With", "XMLHttpRequest");
        xhr.onreadystatechange = function () {
            if (xhr.readyState !== 4) { return; }
            if (ticket !== seq) { return; }          // 已有更新的请求，丢弃这一次的结果
            if (xhr.status === 401) { location.href = ctx + "/login"; return; }
            if (xhr.status < 200 || xhr.status >= 300) {
                setLoading(false, "");
                if (live) { live.textContent = "检索失败，请检查网络后重试"; }
                return;
            }
            box.innerHTML = xhr.responseText;
            markKeyword();
            setLoading(false);
            if (updateUrl && window.history && history.replaceState) {
                history.replaceState(null, "", ctx + "/books?" + q);
            }
        };
        xhr.send(null);
    }

    function schedule() {
        clearTimeout(timer);
        timer = setTimeout(function () { load(1, true); }, DEBOUNCE);
    }

    // 输入即搜：防抖，避免每个字符都发请求
    input.addEventListener("input", function () {
        if (clearBtn) { clearBtn.hidden = input.value.length === 0; }
        schedule();
    });

    // 回车立即检索，不整页刷新
    form.addEventListener("submit", function (e) {
        e.preventDefault();
        clearTimeout(timer);
        load(1, true);
    });

    // 分类、仅看可借：改动即生效
    cat.addEventListener("change", function () {
        clearTimeout(timer);
        load(1, true);
    });
    only.addEventListener("change", function () {
        clearTimeout(timer);
        load(1, true);
    });

    if (clearBtn) {
        clearBtn.addEventListener("click", function () {
            input.value = "";
            clearBtn.hidden = true;
            input.focus();
            clearTimeout(timer);
            load(1, true);
        });
    }

    if (resetBtn) {
        resetBtn.addEventListener("click", function () {
            input.value = "";
            cat.value = "";
            only.checked = false;
            if (clearBtn) { clearBtn.hidden = true; }
            clearTimeout(timer);
            load(1, true);
        });
    }

    // 命中关键字高亮：只在书名与作者/出版信息里做纯文本着色，不拼 HTML，避免注入
    function markKeyword() {
        var kw = input.value.replace(/^\s+|\s+$/g, "");
        if (!kw) { return; }
        var lowerKw = kw.toLowerCase();
        var scopes = box.querySelectorAll(".book-title, .book-meta");

        function walk(root) {
            var kids = [].slice.call(root.childNodes);
            for (var k = 0; k < kids.length; k++) {
                var n = kids[k];
                if (n.nodeType === 3) {
                    var text = n.nodeValue;
                    var pos = text.toLowerCase().indexOf(lowerKw);
                    if (pos < 0) { continue; }
                    var frag = document.createDocumentFragment();
                    var rest = text;
                    while (true) {
                        var p = rest.toLowerCase().indexOf(lowerKw);
                        if (p < 0) {
                            frag.appendChild(document.createTextNode(rest));
                            break;
                        }
                        if (p > 0) { frag.appendChild(document.createTextNode(rest.slice(0, p))); }
                        var mark = document.createElement("mark");
                        mark.className = "hl";
                        mark.textContent = rest.substr(p, kw.length);
                        frag.appendChild(mark);
                        rest = rest.slice(p + kw.length);
                    }
                    root.replaceChild(frag, n);
                } else if (n.nodeType === 1 && n.tagName !== "MARK") {
                    walk(n);
                }
            }
        }

        for (var i = 0; i < scopes.length; i++) { walk(scopes[i]); }
    }

    // 向上找最近的满足条件的祖先：自己写 while 循环，不依赖 Element.closest
    function upTo(el, test) {
        while (el && el !== box) {
            if (el.nodeType === 1 && test(el)) { return el; }
            el = el.parentNode;
        }
        return null;
    }

    function hasClass(el, name) {
        return (" " + (el.className || "") + " ").indexOf(" " + name + " ") > -1;
    }

    // 分页：局部替换；卡片：整块可点进详情（标题与「查看详情」按钮仍走自己的链接）
    box.addEventListener("click", function (e) {
        var pageLink = upTo(e.target, function (n) {
            return n.tagName === "A" && n.getAttribute("data-page");
        });
        if (pageLink) {
            e.preventDefault();
            clearTimeout(timer);
            load(pageLink.getAttribute("data-page"), true);
            var top = box.getBoundingClientRect().top + window.pageYOffset - 90;
            if (top < 0) { top = 0; }
            if ("scrollBehavior" in document.documentElement.style) {
                window.scrollTo({ top: top, behavior: "smooth" });
            } else {
                window.scrollTo(0, top);
            }
            return;
        }

        var card = upTo(e.target, function (n) {
            return hasClass(n, "book-card") && n.getAttribute("data-href");
        });
        if (card) {
            // 点到卡片里的链接或按钮时，交给它们自己的默认行为（标题跳详情、按钮跳详情）
            var ownLink = upTo(e.target, function (n) { return n.tagName === "A" || n.tagName === "BUTTON"; });
            if (!ownLink) { location.href = card.getAttribute("data-href"); }
        }
    });

    box.addEventListener("keydown", function (e) {
        var key = e.key || (e.keyCode === 13 ? "Enter" : (e.keyCode === 32 ? " " : ""));
        if (key !== "Enter" && key !== " ") { return; }
        var card = upTo(e.target, function (n) {
            return hasClass(n, "book-card") && n.getAttribute("data-href");
        });
        if (card) {
            e.preventDefault();
            location.href = card.getAttribute("data-href");
        }
    });

    if (clearBtn) { clearBtn.hidden = input.value.length === 0; }
    markKeyword();
})();
</script>

<%@ include file="/reader/common/footer.jsp" %>
