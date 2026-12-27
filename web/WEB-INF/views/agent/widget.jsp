<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%--
    图书馆助手浮窗（智能体入口）
    用法：在已登录页面的 </body> 之前插入
         <jsp:include page="/WEB-INF/views/agent/widget.jsp"/>
    依赖：POST /agent/chat ，返回 {"ok":true,"source":"ai|rule","reply":"..."}
--%>
<c:set var="agentCtx" value="${pageContext.request.contextPath}"/>
<c:if test="${not empty sessionScope.loginReader or not empty sessionScope.loginAdmin}">
<div class="agent-root" id="agentRoot">
    <button type="button" class="agent-fab" id="agentFab" aria-label="打开图书馆助手">
        <span class="agent-fab-icon">AI</span>
        <span class="agent-fab-text">图书馆助手</span>
    </button>

    <section class="agent-panel" id="agentPanel" aria-hidden="true">
        <header class="agent-head">
            <div>
                <strong>图书馆助手</strong>
                <span class="agent-sub" id="agentSource">可查馆藏 · 借阅 · 规则</span>
            </div>
            <button type="button" class="agent-close" id="agentClose" aria-label="关闭">×</button>
        </header>

        <div class="agent-body" id="agentBody">
            <div class="agent-msg agent-bot">
                你好，我可以帮你查有没有可借的书、看你借的书什么时候到期、解释逾期费和信用分规则。
            </div>
            <div class="agent-chips">
                <button type="button" class="agent-chip" data-q="有没有讲算法的书">有没有讲算法的书</button>
                <button type="button" class="agent-chip" data-q="我借的书什么时候到期">我的书什么时候到期</button>
                <button type="button" class="agent-chip" data-q="逾期怎么罚钱">逾期怎么罚钱</button>
            </div>
        </div>

        <form class="agent-input" id="agentForm" autocomplete="off">
            <input type="text" id="agentText" name="message" maxlength="200" placeholder="想问点什么？"/>
            <button type="submit" id="agentSend">发送</button>
        </form>
    </section>
</div>

<style>
    .agent-root { position: fixed; right: 22px; bottom: 22px; z-index: 9000; font-family: "Microsoft YaHei", "PingFang SC", Arial, sans-serif; }
    .agent-fab {
        display: inline-flex; align-items: center; gap: 8px;
        padding: 12px 18px; border: 0; border-radius: 999px; cursor: pointer;
        background: linear-gradient(135deg, #2563eb, #4f46e5);
        color: #fff; font-size: 14px; font-weight: 600;
        box-shadow: 0 10px 24px rgba(37, 99, 235, .35);
        transition: transform .15s, box-shadow .15s;
    }
    .agent-fab:hover { transform: translateY(-2px); box-shadow: 0 14px 30px rgba(37, 99, 235, .42); }
    .agent-fab-icon {
        display: inline-flex; align-items: center; justify-content: center;
        width: 22px; height: 22px; border-radius: 8px;
        background: rgba(255, 255, 255, .22); font-size: 11px; letter-spacing: .5px;
    }

    .agent-panel {
        position: absolute; right: 0; bottom: 66px;
        text-align: left;
        width: 340px; max-width: calc(100vw - 32px); max-height: 62vh;
        display: none; flex-direction: column;
        background: #fff; border: 1px solid #e3e8f0; border-radius: 16px;
        box-shadow: 0 18px 48px rgba(15, 23, 42, .18);
        overflow: hidden;
    }
    .agent-panel.is-open { display: flex; }
    .agent-head {
        display: flex; align-items: center; justify-content: space-between;
        padding: 12px 14px; border-bottom: 1px solid #eef2f7;
        background: linear-gradient(135deg, #f8faff, #eef4ff);
    }
    .agent-head strong { font-size: 14px; color: #1e293b; }
    .agent-sub { display: block; font-size: 11.5px; color: #64748b; margin-top: 2px; }
    .agent-close {
        border: 0; background: transparent; font-size: 20px; line-height: 1;
        color: #64748b; cursor: pointer; padding: 2px 6px; border-radius: 8px;
    }
    .agent-close:hover { background: #e6edf9; color: #1e293b; }

    .agent-body { padding: 12px 14px; overflow-y: auto; flex: 1 1 auto; background: #fcfdff; }
    .agent-msg {
        max-width: 92%; text-align: left; padding: 9px 12px; border-radius: 12px;
        font-size: 13px; line-height: 1.65; margin-bottom: 10px; white-space: pre-wrap; word-break: break-word;
    }
    .agent-bot { background: #eef4ff; color: #1e293b; border-top-left-radius: 4px; }
    .agent-me { background: linear-gradient(135deg, #2563eb, #4f46e5); color: #fff; margin-left: auto; border-top-right-radius: 4px; }
    .agent-tip { font-size: 11.5px; color: #94a3b8; text-align: center; margin: 6px 0 0; }
    .agent-chips { display: flex; flex-wrap: wrap; gap: 6px; margin-top: 4px; }
    .agent-chip {
        border: 1px solid #d6e2f7; background: #fff; color: #2563eb;
        font-size: 12px; padding: 5px 10px; border-radius: 999px; cursor: pointer;
    }
    .agent-chip:hover { background: #eff5ff; }

    .agent-input { display: flex; gap: 8px; padding: 10px 12px; border-top: 1px solid #eef2f7; background: #fff; }
    .agent-input input {
        flex: 1; min-width: 0; padding: 9px 12px; font-size: 13px;
        border: 1px solid #dfe6f1; border-radius: 10px; outline: none;
    }
    .agent-input input:focus { border-color: #2563eb; box-shadow: 0 0 0 3px rgba(37, 99, 235, .12); }
    .agent-input button {
        padding: 9px 16px; border: 0; border-radius: 10px; cursor: pointer;
        background: linear-gradient(135deg, #2563eb, #4f46e5); color: #fff; font-size: 13px; font-weight: 600;
    }
    .agent-input button:disabled { opacity: .6; cursor: not-allowed; }
    @media (max-width: 480px) {
        .agent-root { right: 12px; bottom: 12px; }
        .agent-panel { width: calc(100vw - 24px); }
        .agent-fab-text { display: none; }
    }
</style>

<script>
(function () {
    var ctx = '${agentCtx}';
    var root = document.getElementById('agentRoot');
    if (!root) { return; }
    var fab = document.getElementById('agentFab');
    var panel = document.getElementById('agentPanel');
    var closeBtn = document.getElementById('agentClose');
    var body = document.getElementById('agentBody');
    var form = document.getElementById('agentForm');
    var text = document.getElementById('agentText');
    var sendBtn = document.getElementById('agentSend');
    var sourceLabel = document.getElementById('agentSource');

    function openPanel() {
        panel.classList.add('is-open');
        panel.setAttribute('aria-hidden', 'false');
        text.focus();
    }
    function closePanel() {
        panel.classList.remove('is-open');
        panel.setAttribute('aria-hidden', 'true');
    }
    function append(text0, who) {
        var div = document.createElement('div');
        div.className = 'agent-msg ' + (who === 'me' ? 'agent-me' : 'agent-bot');
        div.textContent = text0;
        body.appendChild(div);
        body.scrollTop = body.scrollHeight;
        return div;
    }

    fab.addEventListener('click', function () {
        if (panel.classList.contains('is-open')) { closePanel(); } else { openPanel(); }
    });
    closeBtn.addEventListener('click', closePanel);

    Array.prototype.forEach.call(document.querySelectorAll('.agent-chip'), function (chip) {
        chip.addEventListener('click', function () {
            text.value = chip.getAttribute('data-q') || '';
            submit();
        });
    });

    function submit() {
        var q = (text.value || '').replace(/^\s+|\s+$/g, '');
        if (q.length === 0) { return; }
        append(q, 'me');
        text.value = '';
        sendBtn.disabled = true;
        var pending = append('正在查询…', 'bot');

        var xhr = new XMLHttpRequest();
        xhr.open('POST', ctx + '/agent/chat', true);
        xhr.setRequestHeader('Content-Type', 'application/x-www-form-urlencoded;charset=UTF-8');
        xhr.setRequestHeader('Accept', 'application/json');
        xhr.onreadystatechange = function () {
            if (xhr.readyState !== 4) { return; }
            sendBtn.disabled = false;
            var data = null;
            try { data = JSON.parse(xhr.responseText); } catch (e) { data = null; }
            if (!data || !data.ok) {
                pending.textContent = (data && data.message) ? data.message : '助手暂时不可用，请稍后再试。';
                return;
            }
            pending.textContent = data.reply;
            sourceLabel.textContent = data.source === 'ai' ? '智能回答 · 已连 DeepSeek' : '规则回答 · 未配置 Key';
            body.scrollTop = body.scrollHeight;
        };
        xhr.send('message=' + encodeURIComponent(q));
    }

    form.addEventListener('submit', function (e) {
        e.preventDefault();
        submit();
    });
})();
</script>
</c:if>