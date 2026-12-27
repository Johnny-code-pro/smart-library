<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%--
    邮箱验证码片段（F01 辅助功能，运行时包含进注册页）
    技术约定：只用 EL + JSTL，不写 scriptlet
--%>
<div class="form-row">
    <label for="verifyCode">邮箱验证</label>
    <div class="control">
        <div class="verify-line" style="display:flex;gap:8px;align-items:center;">
            <input class="input" type="text" id="verifyCode" name="verifyCode" maxlength="6"
                   placeholder="6 位数字验证码" autocomplete="off" style="flex:1;">
            <button type="button" id="btnSendCode" class="btn btn-ghost" onclick="sendVerifyCode();"
                    style="white-space:nowrap;padding:0 14px;">获取验证码</button>
        </div>
        <span class="hint" id="codeTip">验证码仅发送到邮箱，不会在页面显示；5 分钟内有效</span>
    </div>
</div>
<script type="text/javascript">
    var codeCountdown = 0;
    var codeTimer = null;
    var sendCodeUrl = "${pageContext.request.contextPath}/register/send-code";

    function sendVerifyCode() {
        var form = document.forms["registerForm"];
        if (!form) {
            return;
        }
        var email = form.email.value.replace(/^\s+|\s+$/g, "");
        if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) {
            setTip("请先填写正确的邮箱地址", true);
            form.email.focus();
            return;
        }
        var btn = document.getElementById("btnSendCode");
        btn.disabled = true;
        setTip("正在发送...", false);

        var xhr = new XMLHttpRequest();
        xhr.open("POST", sendCodeUrl, true);
        xhr.setRequestHeader("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8");
        xhr.setRequestHeader("X-Requested-With", "XMLHttpRequest");
        xhr.onreadystatechange = function () {
            if (xhr.readyState !== 4) {
                return;
            }
            btn.disabled = false;
            if (xhr.status !== 200) {
                setTip("发送失败，请稍后重试", true);
                return;
            }
            var data;
            try {
                data = JSON.parse(xhr.responseText);
            } catch (e) {
                setTip("返回数据异常", true);
                return;
            }
            setTip(data.message, !data.ok);
            if (data.ok) {
                startCountdown(60);
            }
        };
        xhr.send("email=" + encodeURIComponent(email));
    }

    function setTip(text, isError) {
        var tip = document.getElementById("codeTip");
        tip.textContent = text;
        tip.style.color = isError ? "#b91c1c" : "#0f766e";
    }

    function startCountdown(seconds) {
        codeCountdown = seconds;
        var btn = document.getElementById("btnSendCode");
        if (codeTimer) {
            clearInterval(codeTimer);
        }
        btn.disabled = true;
        btn.textContent = codeCountdown + " 秒后重发";
        codeTimer = setInterval(function () {
            codeCountdown = codeCountdown - 1;
            if (codeCountdown <= 0) {
                clearInterval(codeTimer);
                codeTimer = null;
                btn.disabled = false;
                btn.textContent = "获取验证码";
            } else {
                btn.textContent = codeCountdown + " 秒后重发";
            }
        }, 1000);
    }

    function checkVerifyCode() {
        var code = document.getElementById("verifyCode").value.replace(/^\s+|\s+$/g, "");
        if (!/^\d{6}$/.test(code)) {
            setTip("请输入 6 位数字验证码", true);
            document.getElementById("verifyCode").focus();
            return false;
        }
        return true;
    }
</script>
