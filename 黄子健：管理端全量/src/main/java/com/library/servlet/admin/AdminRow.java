package com.library.servlet.admin;

import com.library.entity.Admin;

/**
 * 管理员列表页的一行展示数据（模块 D）。
 *
 * <p>把管理员实体与几个已格式化的时间字段打包给 JSP，避免页面依赖
 * {@code <fmt:formatDate>}（本仓库的 JSTL 实现该标签不生效）。</p>
 */
public class AdminRow {

    private final Admin admin;
    private final String createTimeText;
    private final String lastLoginText;

    /**
     * @param admin 管理员实体
     */
    public AdminRow(Admin admin) {
        this.admin = admin;
        this.createTimeText = admin == null ? "" : TimeText.dateTime(admin.getCreateTime());
        this.lastLoginText = admin == null ? "" : TimeText.dateTime(admin.getLastLoginTime());
    }

    /**
     * @return 管理员实体
     */
    public Admin getAdmin() {
        return admin;
    }

    /**
     * @return 创建时间文本，形如 2026-12-07 11:30
     */
    public String getCreateTimeText() {
        return createTimeText;
    }

    /**
     * @return 最后登录时间文本，未登录过返回空串
     */
    public String getLastLoginText() {
        return lastLoginText;
    }
}
