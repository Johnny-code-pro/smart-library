package com.library.util;

/**
 * Session / Request 属性名常量。
 *
 * <p>全组必须统一使用本类常量，禁止各处手写字符串，
 * 否则 Filter 认不出登录态、页面取不到当前用户。</p>
 */
public final class SessionKeys {

    /** Session 中读者登录对象，类型 com.library.entity.Reader */
    public static final String LOGIN_READER = "loginReader";

    /** Session 中管理员登录对象，类型 com.library.entity.Admin */
    public static final String LOGIN_ADMIN = "loginAdmin";

    /** Request 中当前管理员对象，由 AdminAuthFilter 写入 */
    public static final String CURRENT_ADMIN = "currentAdmin";

    /** Request 中错误提示文本 */
    public static final String ERROR_MESSAGE = "errorMessage";

    /** Session 中登录图形验证码答案（4 位数字），校验后立即清除 */
    public static final String CAPTCHA_CODE = "captchaCode";

    /** Session 中登录图形验证码生成时间（Long，毫秒），用于 5 分钟过期判断 */
    public static final String CAPTCHA_TIME = "captchaTime";

    private SessionKeys() {
    }
}
