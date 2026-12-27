<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%--
    读者注册页  F01 / UI-01
    字段：借书证号、姓名、性别、手机、邮箱、读者类型、密码、确认密码
    邮箱验证码片段由 _emailVerify.jsp 提供（运行时包含，属于后续迭代新增的功能）
    技术约定：只用 EL + JSTL，不写 scriptlet；回填值一律 c:out 转义
--%>
<c:set var="pageTitle" value="读者注册"/>
<c:set var="vGender" value="${empty form ? 1 : form.gender}"/>
<c:set var="vType" value="${empty form ? 1 : form.readerType}"/>
<%@ include file="/reader/common/header.jsp" %>

<div class="auth-card is-wide">
    <h2 class="auth-title">读者注册</h2>
    <p class="auth-sub">注册成功后信用分默认为 100，可借 5 册</p>

    <c:if test="${not empty errorMessage}">
        <div class="alert alert-error"><c:out value="${errorMessage}"/></div>
    </c:if>

    <form name="registerForm" method="post" action="${ctx}/register"
          onsubmit="return checkRegister() && checkVerifyCode();">
        <div class="form-row">
            <label>借书证号</label>
            <div class="control">
                <div class="auto-card">由系统自动分配</div>
                <span class="hint">格式 R + 年月 + 4 位序号（如 R2026120001），注册成功后会在登录页显示</span>
            </div>
        </div>
        <div class="form-row">
            <label for="realName">真实姓名</label>
            <div class="control">
                <input class="input" type="text" id="realName" name="realName" maxlength="20"
                       value="<c:out value='${form.realName}'/>" placeholder="2-20 个字符" autocomplete="off">
            </div>
        </div>
        <div class="form-row">
            <label>性别</label>
            <div class="control">
                <div class="radio-group">
                    <label><input type="radio" name="gender" value="1" ${vGender eq 1 ? 'checked' : ''}> 男</label>
                    <label><input type="radio" name="gender" value="0" ${vGender eq 0 ? 'checked' : ''}> 女</label>
                </div>
            </div>
        </div>
        <div class="form-row">
            <label>头像</label>
            <div class="control">
                <div class="avatar-picker is-compact" id="avatarPicker">
                    <label class="avatar-option">
                        <input type="radio" name="avatar" value="/static/img/avatar-male.png">
                        <img src="${ctx}/static/img/avatar-male.png" alt="男生头像">
                        <span class="avatar-tip">男生头像</span>
                    </label>
                    <label class="avatar-option">
                        <input type="radio" name="avatar" value="/static/img/avatar-female.png">
                        <img src="${ctx}/static/img/avatar-female.png" alt="女生头像">
                        <span class="avatar-tip">女生头像</span>
                    </label>
                    <label class="avatar-option">
                        <input type="radio" name="avatar" value="/static/img/avatar-1.png">
                        <img src="${ctx}/static/img/avatar-1.png" alt="头像 1">
                        <span class="avatar-tip">头像 1</span>
                    </label>
                    <label class="avatar-option">
                        <input type="radio" name="avatar" value="/static/img/avatar-2.png">
                        <img src="${ctx}/static/img/avatar-2.png" alt="头像 2">
                        <span class="avatar-tip">头像 2</span>
                    </label>
                    <label class="avatar-option">
                        <input type="radio" name="avatar" value="/static/img/avatar-3.png">
                        <img src="${ctx}/static/img/avatar-3.png" alt="头像 3">
                        <span class="avatar-tip">头像 3</span>
                    </label>
                    <label class="avatar-option">
                        <input type="radio" name="avatar" value="/static/img/avatar-4.png">
                        <img src="${ctx}/static/img/avatar-4.png" alt="头像 4">
                        <span class="avatar-tip">头像 4</span>
                    </label>
                </div>
                <span class="hint">可不选：不选则按性别使用默认头像（<span id="avatarDefaultName">${vGender eq 0 ? '女生' : '男生'}</span>默认），注册后可在「个人资料」更换</span>
            </div>
        </div>
        <div class="form-row">
            <label for="phone">手机号</label>
            <div class="control">
                <input class="input" type="text" id="phone" name="phone" maxlength="11"
                       value="<c:out value='${form.phone}'/>" placeholder="11 位手机号，用于找回账号" autocomplete="off">
            </div>
        </div>
        <div class="form-row">
            <label for="email">邮箱</label>
            <div class="control">
                <input class="input" type="text" id="email" name="email" maxlength="100"
                       value="<c:out value='${form.email}'/>" placeholder="选填，例如 reader@example.com" autocomplete="off">
            </div>
        </div>
        <jsp:include page="/reader/_emailVerify.jsp"/>
        <div class="form-row">
            <label for="readerType">读者类型</label>
            <div class="control">
                <select class="input" id="readerType" name="readerType">
                    <option value="1" ${vType eq 1 ? 'selected' : ''}>学生</option>
                    <option value="2" ${vType eq 2 ? 'selected' : ''}>教师</option>
                    <option value="3" ${vType eq 3 ? 'selected' : ''}>校外读者</option>
                </select>
            </div>
        </div>
        <div class="form-row">
            <label for="password">密码</label>
            <div class="control">
                <input class="input" type="password" id="password" name="password" maxlength="16"
                       placeholder="6-16 位，需含字母和数字" autocomplete="off">
                <span class="hint">密码长度为 6-16 位，必须同时包含字母和数字</span>
            </div>
        </div>
        <div class="form-row">
            <label for="confirmPassword">确认密码</label>
            <div class="control">
                <input class="input" type="password" id="confirmPassword" name="confirmPassword" maxlength="16"
                       placeholder="请再输入一次密码" autocomplete="off">
            </div>
        </div>
        <div class="form-actions">
            <button type="submit" class="btn btn-primary btn-block">提交注册</button>
        </div>
    </form>

    <div class="auth-links">
        已有借书证号？<a href="${ctx}/login">返回登录</a>
    </div>
</div>

<script>
    function checkRegister() {
        var form = document.registerForm;
        var realName = form.realName.value.replace(/^\s+|\s+$/g, "");
        var phone = form.phone.value.replace(/\s/g, "");
        var email = form.email.value.replace(/^\s+|\s+$/g, "");
        var password = form.password.value;
        var confirmPassword = form.confirmPassword.value;
        if (realName.length < 2 || realName.length > 20) {
            alert("真实姓名长度需为 2-20 个字符");
            form.realName.focus();
            return false;
        }
        if (!/^1\d{10}$/.test(phone)) {
            alert("请输入 11 位手机号");
            form.phone.focus();
            return false;
        }
        if (email.length > 0 && !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) {
            alert("邮箱格式不正确");
            form.email.focus();
            return false;
        }
        if (password.length < 6 || password.length > 16) {
            alert("密码长度需为 6-16 位");
            form.password.focus();
            return false;
        }
        if (!/[A-Za-z]/.test(password) || !/\d/.test(password)) {
            alert("密码必须同时包含字母和数字");
            form.password.focus();
            return false;
        }
        if (password !== confirmPassword) {
            alert("两次输入的密码不一致");
            form.confirmPassword.focus();
            return false;
        }
        return true;
    }

    /* 头像可选：点选 6 张内置头像之一高亮，不选则提交空值，由 Service 按性别给默认头像；
       性别切换只更新提示里的「默认是男/女」，不清掉用户已选的头像 */
    (function () {
        var picker = document.getElementById("avatarPicker");
        if (!picker) {
            return;
        }
        var radios = picker.querySelectorAll("input[name='avatar']");
        var defaultName = document.getElementById("avatarDefaultName");
        var genderRadios = document.querySelectorAll("input[name='gender']");

        function syncChecked() {
            for (var i = 0; i < radios.length; i++) {
                var label = radios[i].parentNode;
                label.className = radios[i].checked ? "avatar-option is-checked" : "avatar-option";
            }
        }

        function syncDefaultName() {
            var picked = document.querySelector("input[name='gender']:checked");
            var female = picked && picked.value === "0";
            if (defaultName) {
                defaultName.textContent = female ? "女生" : "男生";
            }
        }

        for (var i = 0; i < radios.length; i++) {
            radios[i].addEventListener("change", syncChecked);
        }
        for (var j = 0; j < genderRadios.length; j++) {
            genderRadios[j].addEventListener("change", syncDefaultName);
        }
        syncChecked();
        syncDefaultName();
    })();
</script>

<%@ include file="/reader/common/footer.jsp" %>
