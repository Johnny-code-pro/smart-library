package com.library.servlet.admin;

import java.text.SimpleDateFormat;
import java.util.Date;

/**
 * 管理端展示用的时间格式化工具（模块 D）。
 *
 * <p>为什么不直接在 JSP 里用 {@code <fmt:formatDate>}：本仓库下发的
 * {@code lib/jstl-1.2.jar} 在本机（Tomcat 9 + JDK 8）实测该标签不生效，
 * 会把 Timestamp 的 toString 原样输出（"2026-10-28 11:33:46.0"）。
 * 为了页面显示稳定，统一在 Servlet 侧格式化成字符串再交给 JSP。</p>
 */
public final class TimeText {

    /** 日期+时间，列表页用 */
    private static final String PATTERN_DATE_TIME = "yyyy-MM-dd HH:mm";

    /** 仅日期，用于按日趋势的明细表 */
    private static final String PATTERN_DATE = "yyyy-MM-dd";

    /** 月-日，用于柱状图 X 轴 */
    private static final String PATTERN_MONTH_DAY = "MM-dd";

    private TimeText() {
    }

    /**
     * 格式化为 yyyy-MM-dd HH:mm。
     *
     * @param time 时间，可为 null
     * @return 格式化结果，null 入参返回空串
     */
    public static String dateTime(Date time) {
        return format(time, PATTERN_DATE_TIME);
    }

    /**
     * 格式化为 yyyy-MM-dd。
     *
     * @param time 时间，可为 null
     * @return 格式化结果，null 入参返回空串
     */
    public static String date(Date time) {
        return format(time, PATTERN_DATE);
    }

    /**
     * 格式化为 MM-dd。
     *
     * @param time 时间，可为 null
     * @return 格式化结果，null 入参返回空串
     */
    public static String monthDay(Date time) {
        return format(time, PATTERN_MONTH_DAY);
    }

    /**
     * 通用格式化。
     *
     * @param time    时间对象（Timestamp / Date / java.sql.Date），可为 null
     * @param pattern SimpleDateFormat 模式
     * @return 格式化结果，null 返回空串
     */
    public static String format(Date time, String pattern) {
        if (time == null) {
            return "";
        }
        return new SimpleDateFormat(pattern).format(time);
    }
}
