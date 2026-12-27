<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fn" uri="http://java.sun.com/jsp/jstl/functions" %>
<%--
    读者个人资料页（V4 头像功能）
    左侧：大头像 + 姓名 + 借书证号 + 标签
    右侧：基本信息 + 头像修改区（6 款内置头像、上传自定义图片）
    头像字段可空：注册时没选，由 ReaderService 按性别补默认值
--%>
<c:if test="${empty sessionScope.loginReader}">
    <c:redirect url="/login"/>
</c:if>
<c:set var="pageTitle" value="个人资料"/>
<c:set var="me" value="${sessionScope.loginReader}"/>
<c:set var="myAvatar" value="${empty me.avatar ? (me.gender eq 0 ? '/static/img/avatar-female.png' : '/static/img/avatar-male.png') : me.avatar}"/>
<c:set var="isUpload" value="${fn:startsWith(myAvatar, '/upload/avatar/')}"/>
<%@ include file="/reader/common/header.jsp" %>

<div class="page-title">个人资料</div>
<p class="page-desc">这里可以查看账号信息，并随时更换头像。头像只用于站内展示。</p>

<c:if test="${not empty param.msg}">
    <div class="alert alert-success profile-tip"><c:out value="${param.msg}"/></div>
</c:if>
<c:if test="${not empty errorMessage}">
    <div class="alert alert-error profile-tip"><c:out value="${errorMessage}"/></div>
</c:if>

<div class="profile-grid">
    <!-- 左：身份卡片 -->
    <div class="card profile-card">
        <img class="profile-avatar" src="${ctx}${myAvatar}" alt="我的头像">
        <div class="profile-name"><c:out value="${me.realName}"/></div>
        <div class="profile-card-no"><c:out value="${me.cardNo}"/></div>
        <div class="profile-badges">
            <span class="profile-badge">${me.gender eq 0 ? '女' : '男'}</span>
            <span class="profile-badge">
                <c:choose>
                    <c:when test="${me.readerType eq 2}">教师</c:when>
                    <c:when test="${me.readerType eq 3}">校外读者</c:when>
                    <c:otherwise>学生</c:otherwise>
                </c:choose>
            </span>
            <span class="profile-badge is-credit">信用分 ${me.creditScore}</span>
        </div>
    </div>

    <!-- 右：资料 + 头像修改 -->
    <div class="card profile-info">
        <div class="card-title">账号信息</div>
        <div class="info-list">
            <div class="info-item">
                <div class="info-label">借书证号</div>
                <div class="info-value"><c:out value="${me.cardNo}"/></div>
            </div>
            <div class="info-item">
                <div class="info-label">真实姓名</div>
                <div class="info-value"><c:out value="${me.realName}"/></div>
            </div>
            <div class="info-item">
                <div class="info-label">学院 / 单位</div>
                <div class="info-value">
                    <c:choose>
                        <c:when test="${empty me.college}"><span class="text-muted">未填写</span></c:when>
                        <c:otherwise><c:out value="${me.college}"/></c:otherwise>
                    </c:choose>
                </div>
            </div>
            <div class="info-item">
                <div class="info-label">手机号</div>
                <div class="info-value">
                    <c:choose>
                        <c:when test="${empty me.phone}"><span class="text-muted">未填写</span></c:when>
                        <c:otherwise><c:out value="${me.phone}"/></c:otherwise>
                    </c:choose>
                </div>
            </div>
            <div class="info-item">
                <div class="info-label">邮箱</div>
                <div class="info-value">
                    <c:choose>
                        <c:when test="${empty me.email}"><span class="text-muted">未填写</span></c:when>
                        <c:otherwise><c:out value="${me.email}"/></c:otherwise>
                    </c:choose>
                </div>
            </div>
            <div class="info-item">
                <div class="info-label">可借册数</div>
                <div class="info-value">${me.maxBorrow} 册</div>
            </div>
        </div>

        <div class="avatar-editor">
            <div class="editor-title">更换头像</div>
            <div class="editor-sub">系统内置 6 款圆形动漫头像，挑一个就行；也可以上传自己的照片（JPG / PNG，2MB 以内）</div>

            <form method="post" action="${ctx}/reader/profile" enctype="multipart/form-data" id="avatarForm">
                <div class="avatar-picker" id="avatarPicker">
                    <label class="avatar-option is-default">
                        <input type="radio" name="choice" value="/static/img/avatar-male.png"
                               ${myAvatar eq '/static/img/avatar-male.png' ? 'checked' : ''}>
                        <img src="${ctx}/static/img/avatar-male.png" alt="男生默认头像">
                        <span class="avatar-tip">男生默认</span>
                    </label>
                    <label class="avatar-option is-default">
                        <input type="radio" name="choice" value="/static/img/avatar-female.png"
                               ${myAvatar eq '/static/img/avatar-female.png' ? 'checked' : ''}>
                        <img src="${ctx}/static/img/avatar-female.png" alt="女生默认头像">
                        <span class="avatar-tip">女生默认</span>
                    </label>
                    <label class="avatar-option">
                        <input type="radio" name="choice" value="/static/img/avatar-1.png"
                               ${myAvatar eq '/static/img/avatar-1.png' ? 'checked' : ''}>
                        <img src="${ctx}/static/img/avatar-1.png" alt="群像头像">
                        <span class="avatar-tip">晴日群像</span>
                    </label>
                    <label class="avatar-option">
                        <input type="radio" name="choice" value="/static/img/avatar-2.png"
                               ${myAvatar eq '/static/img/avatar-2.png' ? 'checked' : ''}>
                        <img src="${ctx}/static/img/avatar-2.png" alt="银发侧脸头像">
                        <span class="avatar-tip">银发侧脸</span>
                    </label>
                    <label class="avatar-option">
                        <input type="radio" name="choice" value="/static/img/avatar-3.png"
                               ${myAvatar eq '/static/img/avatar-3.png' ? 'checked' : ''}>
                        <img src="${ctx}/static/img/avatar-3.png" alt="绿眼少女头像">
                        <span class="avatar-tip">绿眼少女</span>
                    </label>
                    <label class="avatar-option">
                        <input type="radio" name="choice" value="/static/img/avatar-4.png"
                               ${myAvatar eq '/static/img/avatar-4.png' ? 'checked' : ''}>
                        <img src="${ctx}/static/img/avatar-4.png" alt="黑白少年头像">
                        <span class="avatar-tip">黑白少年</span>
                    </label>
                    <label class="avatar-option is-upload" id="optUpload">
                        <input type="radio" name="choice" value="upload" id="choiceUpload" ${isUpload ? 'checked' : ''}>
                        <span class="upload-face">
                            <c:choose>
                                <c:when test="${isUpload}">
                                    <img src="${ctx}${myAvatar}" alt="当前头像"
                                         style="width:72px;height:72px;border-radius:50%;object-fit:cover;display:block;">
                                </c:when>
                                <c:otherwise>
                                    <span class="plus">＋</span>
                                    <span>上传图片</span>
                                </c:otherwise>
                            </c:choose>
                        </span>
                        <span class="avatar-tip" id="uploadTip">${isUpload ? '当前为自定义头像' : '上传自己的照片'}</span>
                    </label>
                </div>

                <input type="file" name="avatarFile" id="avatarFile" accept="image/jpeg,image/png"
                       style="display:none;">
                <div class="upload-file-name" id="uploadFileName"></div>

                <div class="avatar-actions">
                    <button type="submit" class="btn btn-primary">保存头像</button>
                    <span class="hint">选中一个内置头像后点保存；点「上传自己的照片」可直接选图</span>
                </div>
            </form>
        </div>
    </div>
</div>

<script>
    (function () {
        var picker = document.getElementById('avatarPicker');
        var options = picker.querySelectorAll('.avatar-option');
        var fileInput = document.getElementById('avatarFile');
        var uploadRadio = document.getElementById('choiceUpload');
        var nameBox = document.getElementById('uploadFileName');

        function sync() {
            for (var i = 0; i < options.length; i++) {
                var radio = options[i].querySelector('input[type="radio"]');
                if (radio.checked) {
                    options[i].classList.add('is-checked');
                } else {
                    options[i].classList.remove('is-checked');
                }
            }
        }

        picker.addEventListener('change', sync);
        sync();

        // 「上传自己的照片」本身就是一个选择器：点它直接弹文件框
        var uploadOption = document.getElementById('optUpload');
        uploadOption.addEventListener('click', function (e) {
            e.preventDefault();
            uploadRadio.checked = true;
            sync();
            fileInput.click();
        });
        uploadOption.addEventListener('keydown', function (e) {
            if (e.key === 'Enter' || e.key === ' ') {
                e.preventDefault();
                uploadOption.click();
            }
        });

        fileInput.addEventListener('change', function () {
            if (!fileInput.files || !fileInput.files.length) {
                return;
            }
            var file = fileInput.files[0];
            uploadRadio.checked = true;
            sync();

            var face = document.querySelector('#optUpload .upload-face');
            face.innerHTML = '';
            var img = document.createElement('img');
            img.src = URL.createObjectURL(file);
            img.alt = '预览';
            img.style.cssText = 'width:72px;height:72px;border-radius:50%;object-fit:cover;display:block;';
            face.appendChild(img);

            var tip = document.getElementById('uploadTip');
            if (tip) {
                tip.textContent = '已选好新照片';
            }
            nameBox.textContent = '已选择：' + file.name + '（保存后生效）';
        });

        document.getElementById('avatarForm').addEventListener('submit', function () {
            var size = fileInput.files && fileInput.files.length ? fileInput.files[0].size : 0;
            if (size > 2 * 1024 * 1024) {
                alert('图片超过 2MB，请压缩后再上传');
                return false;
            }
            return true;
        });
    })();
</script>

<%@ include file="/reader/common/footer.jsp" %>
