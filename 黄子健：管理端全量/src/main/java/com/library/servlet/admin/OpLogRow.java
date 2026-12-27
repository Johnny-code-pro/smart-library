package com.library.servlet.admin;

import com.library.entity.OpLog;

/**
 * 操作日志列表页的一行展示数据（模块 D）。
 *
 * <p>日志实体的 createTime 在页面要以 yyyy-MM-dd HH:mm:ss 显示，
 * 这里预先格式化好，JSP 只负责输出字符串。</p>
 */
public class OpLogRow {

    /** 日志时间展示精度到秒 */
    private static final String PATTERN = "yyyy-MM-dd HH:mm:ss";

    private final OpLog log;
    private final String createTimeText;

    /**
     * @param log 操作日志实体
     */
    public OpLogRow(OpLog log) {
        this.log = log;
        this.createTimeText = log == null ? "" : TimeText.format(log.getCreateTime(), PATTERN);
    }

    /**
     * @return 操作日志实体
     */
    public OpLog getLog() {
        return log;
    }

    /**
     * @return 操作时间文本，形如 2026-12-07 11:30:05
     */
    public String getCreateTimeText() {
        return createTimeText;
    }
}
