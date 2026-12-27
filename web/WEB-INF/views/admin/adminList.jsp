<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<!DOCTYPE html>
<html lang="zh-CN">
<head>
    <meta charset="UTF-8">
    <title>管理员管理 - 智慧图书借阅系统</title>
    <link rel="stylesheet" href="${ctx}/static/css/admin.css">
    <script>
        function askNewPassword(form, username) {
            var pwd = prompt('为账号「' + username + '」设置新密码（至少 6 位）');
            if (pwd === null) {
                return false;
            }
            if (pwd.length < 6) {
                alert('密码至少 6 位');
                return false;
            }
            form.newPassword.value = pwd;
            return true;
        }
    </script>
</head>
<body>
<jsp:include page="/WEB-INF/views/admin/nav.jsp">
    <jsp:param name="active" value="admin"/>
</jsp:include>

<div class="wrap">
    <c:if test="${not empty param.msg}">
        <div class="flash ok">${param.msg}</div>
    </c:if>
    <c:if test="${not empty param.err}">
        <div class="flash err">${param.err}</div>
    </c:if>

    <div class="card">
        <form class="toolbar" method="get" action="${ctx}/admin/admin/list">
            <input type="text" name="keyword" value="${keyword}" placeholder="账号 / 姓名 / 电话（回车检索）"
                   onkeydown="if(event.keyCode==13){this.form.submit();return false;}">
            <select name="role" onchange="this.form.submit()">
                <option value="">全部角色</option>
                <option value="0" ${role == '0' ? 'selected' : ''}>超级管理员</option>
                <option value="1" ${role == '1' ? 'selected' : ''}>普通管理员</option>
            </select>
            <select name="status" onchange="this.form.submit()">
                <option value="">全部状态</option>
                <option value="1" ${status == '1' ? 'selected' : ''}>启用</option>
                <option value="0" ${status == '0' ? 'selected' : ''}>停用</option>
            </select>
            <a class="btn" href="${ctx}/admin/admin/list">重置</a>
        </form>
    </div>

    <details class="panel">
        <summary>新增管理员</summary>
        <div class="panel-body">
            <form method="post" action="${ctx}/admin/admin/save">
                <div class="grid">
                    <div class="field">
                        <label>账号 <b>*</b></label>
                        <input type="text" name="username" maxlength="20" required
                               placeholder="字母、数字、下划线，3-20 位">
                    </div>
                    <div class="field">
                        <label>姓名 <b>*</b></label>
                        <input type="text" name="realName" maxlength="30" required>
                    </div>
                    <div class="field">
                        <label>电话</label>
                        <input type="text" name="phone" maxlength="20">
                    </div>
                    <div class="field">
                        <label>角色 <b>*</b></label>
                        <select name="role">
                            <option value="1">普通管理员</option>
                            <option value="0">超级管理员</option>
                        </select>
                    </div>
                    <div class="field">
                        <label>初始密码 <b>*</b></label>
                        <input type="password" name="password" minlength="6" maxlength="32" required
                               placeholder="至少 6 位，入库前自动 MD5">
                    </div>
                </div>
                <div class="actions">
                    <button class="btn primary" type="submit">保存</button>
                </div>
            </form>
        </div>
    </details>

    <div class="card">
        <table>
            <thead>
            <tr>
                <th>账号</th>
                <th>姓名</th>
                <th>电话</th>
                <th>角色</th>
                <th>状态</th>
                <th>创建时间</th>
                <th>最后登录</th>
                <th style="width:300px">操作</th>
            </tr>
            </thead>
            <tbody>
            <c:forEach var="row" items="${adminRows}">
                <c:set var="a" value="${row.admin}"/>
                <tr>
                    <td>
                        <div>${a.username}</div>
                        <c:if test="${a.adminId == currentAdminId}"><span class="muted">（当前登录）</span></c:if>
                    </td>
                    <td>${a.realName}</td>
                    <td class="muted">${empty a.phone ? '—' : a.phone}</td>
                    <td>
                        <c:choose>
                            <c:when test="${a.role == 0}"><span class="tag super">超级管理员</span></c:when>
                            <c:otherwise>普通管理员</c:otherwise>
                        </c:choose>
                    </td>
                    <td>
                        <c:choose>
                            <c:when test="${a.status == 1}"><span class="tag on">启用</span></c:when>
                            <c:otherwise><span class="tag off">停用</span></c:otherwise>
                        </c:choose>
                    </td>
                    <td class="muted">${row.createTimeText}</td>
                    <td class="muted">${empty row.lastLoginText ? '—' : row.lastLoginText}</td>
                    <td>
                        <form class="inline" method="post" action="${ctx}/admin/admin/status">
                            <input type="hidden" name="adminId" value="${a.adminId}">
                            <input type="hidden" name="status" value="${a.status == 1 ? 0 : 1}">
                            <button class="btn mini" type="submit"
                                    ${a.adminId == currentAdminId ? 'disabled title="不能停用自己"' : ''}>
                                ${a.status == 1 ? '停用' : '启用'}
                            </button>
                        </form>

                        <form class="inline" method="post" action="${ctx}/admin/admin/resetpwd"
                              onsubmit="return askNewPassword(this, '${a.username}');">
                            <input type="hidden" name="adminId" value="${a.adminId}">
                            <input type="hidden" name="newPassword" value="">
                            <button class="btn mini" type="submit">重置密码</button>
                        </form>

                        <form class="inline" method="post" action="${ctx}/admin/admin/delete"
                              onsubmit="return confirm('确认删除账号「${a.username}」？删除后其操作日志仍保留。');">
                            <input type="hidden" name="adminId" value="${a.adminId}">
                            <button class="btn mini danger" type="submit"
                                    ${a.adminId == currentAdminId ? 'disabled title="不能删除自己"' : ''}>删除</button>
                        </form>

                        <details style="margin-top:6px">
                            <summary class="btn mini">编辑资料</summary>
                            <form method="post" action="${ctx}/admin/admin/save" style="margin-top:8px">
                                <input type="hidden" name="adminId" value="${a.adminId}">
                                <div class="field" style="margin-bottom:6px">
                                    <label>账号</label>
                                    <input type="text" name="username" value="${a.username}" maxlength="20"
                                           style="width:100%;height:28px" required>
                                </div>
                                <div class="field" style="margin-bottom:6px">
                                    <label>姓名</label>
                                    <input type="text" name="realName" value="${a.realName}" maxlength="30"
                                           style="width:100%;height:28px" required>
                                </div>
                                <div class="field" style="margin-bottom:6px">
                                    <label>电话</label>
                                    <input type="text" name="phone" value="${a.phone}" maxlength="20"
                                           style="width:100%;height:28px">
                                </div>
                                <div class="field" style="margin-bottom:6px">
                                    <label>角色</label>
                                    <select name="role" style="width:100%;height:28px">
                                        <option value="1" ${a.role == 1 ? 'selected' : ''}>普通管理员</option>
                                        <option value="0" ${a.role == 0 ? 'selected' : ''}>超级管理员</option>
                                    </select>
                                </div>
                                <button class="btn mini primary" type="submit">保存资料</button>
                            </form>
                        </details>
                    </td>
                </tr>
            </c:forEach>
            <c:if test="${empty adminRows}">
                <tr><td colspan="8" class="empty">没有符合条件的管理员</td></tr>
            </c:if>
            </tbody>
        </table>

        <div class="pager">
            <c:if test="${pageNo > 1}">
                <a href="${ctx}/admin/admin/list?page=${pageNo - 1}&keyword=${keyword}&role=${role}&status=${status}">上一页</a>
            </c:if>
            <span class="cur">${pageNo}</span>
            <c:if test="${pageNo < totalPages}">
                <a href="${ctx}/admin/admin/list?page=${pageNo + 1}&keyword=${keyword}&role=${role}&status=${status}">下一页</a>
            </c:if>
            <span class="info">共 ${total} 条，${totalPages} 页</span>
        </div>
    </div>
</div>
</body>
</html>
