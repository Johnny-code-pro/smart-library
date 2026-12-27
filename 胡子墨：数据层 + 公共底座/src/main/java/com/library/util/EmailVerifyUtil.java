package com.library.util;

import javax.mail.Authenticator;
import javax.mail.Message;
import javax.mail.PasswordAuthentication;
import javax.mail.Session;
import javax.mail.Transport;
import javax.mail.internet.InternetAddress;
import javax.mail.internet.MimeMessage;
import javax.servlet.http.HttpSession;
import java.io.InputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Properties;
import java.security.SecureRandom;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 邮箱验证码工具（注册辅助功能）。
 *
 * <p>验证码存在 Session 里，不建表、不落库，避免改表结构导致全组返工。
 * 生命周期：生成后 <b>5 分钟</b>内有效，同一 Session <b>60 秒</b>内不能重复发送，
 * 校验成功后立即清除，防止重放。</p>
 *
 * <p>仅允许真实 SMTP 发信。没有有效邮件账号配置或发送失败时拒绝发码；
 * 验证码永不写入响应、日志或页面。</p>
 *
 * <p>Session 中使用的键见 {@link #KEY_CODE} 等常量，不要手写字符串。</p>
 */
public final class EmailVerifyUtil {

    /** Session 键：验证码 */
    public static final String KEY_CODE = "emailVerifyCode";
    /** Session 键：验证码对应的邮箱 */
    public static final String KEY_EMAIL = "emailVerifyEmail";
    /** Session 键：失效时间戳（毫秒） */
    public static final String KEY_EXPIRE = "emailVerifyExpire";

    /** 验证码位数 */
    public static final int CODE_LENGTH = 6;
    /** 有效期 5 分钟 */
    public static final long TTL_MILLIS = 5L * 60 * 1000;
    /** 重发间隔 60 秒 */
    public static final long RESEND_INTERVAL_MILLIS = 60L * 1000;

    /** 邮件配置文件位置：classpath 根目录 */
    private static final String CONFIG_FILE = "mail.properties";

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final ConcurrentHashMap<String, Long> SENDS = new ConcurrentHashMap<String, Long>();
    private static final String KEY_ATTEMPTS = "emailVerifyAttempts";
    private static final String DIGITS = "0123456789";

    /** 邮件配置，null 表示真实邮件服务未配置（此时拒绝发码） */
    private static Properties mailConfig;

    static {
        InputStream in = null;
        try {
            in = EmailVerifyUtil.class.getClassLoader().getResourceAsStream(CONFIG_FILE);
            if (in != null) {
                Properties props = new Properties();
                // 注意：Properties.load(InputStream) 按 ISO-8859-1 解析，
                // 中文值（如 mail.fromName）会变成乱码，必须显式用 UTF-8 读取
                props.load(new java.io.InputStreamReader(in, "UTF-8"));
                String host = props.getProperty("mail.smtp.host");
                String username = props.getProperty("mail.username");
                boolean hostReady = host != null && host.trim().length() > 0;
                // 账号必须是合法邮箱；模板占位文字视为未配置，拒绝发码。
                boolean accountReady = username != null && isValidEmail(username.trim());
                if (hostReady && accountReady) {
                    mailConfig = props;
                    System.out.println("[EmailVerifyUtil] 已启用真实发信模式，发件账号 " + maskEmail(username.trim()));
                } else {
                    System.err.println("[EmailVerifyUtil] mail.properties 缺少有效的完整发件邮箱，邮箱验证暂不可用");
                }
            }
        } catch (Exception e) {
            System.err.println("[EmailVerifyUtil] 读取 " + CONFIG_FILE + " 失败，邮箱验证不可用: " + e.getMessage());
            mailConfig = null;
        } finally {
            if (in != null) {
                try {
                    in.close();
                } catch (Exception ignore) {
                    // 仅读配置，关闭失败可忽略
                }
            }
        }
    }

    private EmailVerifyUtil() {
    }

    /**
     * 发放验证码：限流检查 → 生成 → 存 Session → 尝试真实发信。
     *
     * @param session 当前会话
     * @param email   收件邮箱
     * @return 结果对象，{@code ok = false} 时 message 为可直接展示给用户的中文提示
     */
    public static IssueResult issue(HttpSession session, String email) {
        if (session == null) {
            return IssueResult.fail("会话异常，请刷新页面后重试");
        }
        if (email == null || !isValidEmail(email.trim())) {
            return IssueResult.fail("请先填写正确的邮箱地址");
        }
        if (mailConfig == null) {
            return IssueResult.fail("真实邮箱验证尚未配置完整发件邮箱，请联系管理员");
        }
        String target = email.trim();

        synchronized (SENDS) {
            long nowMillis = System.currentTimeMillis();
            for (java.util.Map.Entry<String, Long> entry : SENDS.entrySet()) {
                if (nowMillis - entry.getValue() >= RESEND_INTERVAL_MILLIS) {
                    SENDS.remove(entry.getKey(), entry.getValue());
                }
            }
            String key = target.toLowerCase(java.util.Locale.ROOT);
            if (SENDS.containsKey(key) || SENDS.size() >= 10000) {
                return IssueResult.fail("发送过于频繁，请稍后重试");
            }
            SENDS.put(key, Long.valueOf(nowMillis));
        }
        session.setAttribute(KEY_ATTEMPTS, Integer.valueOf(0));
        String code = generateCode();
        long now = System.currentTimeMillis();
        session.setAttribute(KEY_CODE, code);
        session.setAttribute(KEY_EMAIL, target);
        session.setAttribute(KEY_EXPIRE, Long.valueOf(now + TTL_MILLIS));

        boolean sent;
        try {
            sent = send(target, code);
        } catch (RuntimeException e) {
            System.err.println("[EmailVerifyUtil] 邮件发送异常: " + e.getMessage());
            sent = false;
        }

        if (sent) {
            return IssueResult.success("验证码已发送至 " + maskEmail(target) + "，5 分钟内有效");
        }
        clear(session);
        synchronized (SENDS) {
            SENDS.remove(target.toLowerCase(java.util.Locale.ROOT));
        }
        return IssueResult.fail("邮件发送失败，请检查 SMTP 发件地址、授权码与服务设置");
    }

    /**
     * 校验验证码。校验前先核对邮箱是否与发码时一致，通过后立刻清除，防止重放。
     *
     * @param session 当前会话
     * @param email   用户本次填写的邮箱
     * @param input   用户输入的验证码
     * @return null 表示通过；非 null 为可直接展示给用户的中文错误提示
     */
    public static String verify(HttpSession session, String email, String input) {
        if (session == null) {
            return "会话已失效，请刷新页面后重新获取验证码";
        }
        String code = (String) session.getAttribute(KEY_CODE);
        String boundEmail = (String) session.getAttribute(KEY_EMAIL);
        Long expire = (Long) session.getAttribute(KEY_EXPIRE);

        if (code == null || boundEmail == null || expire == null) {
            return "请先获取邮箱验证码";
        }
        if (email == null || !boundEmail.equalsIgnoreCase(email.trim())) {
            clear(session);
            return "邮箱已变更，请重新获取验证码";
        }
        if (System.currentTimeMillis() > expire.longValue()) {
            clear(session);
            return "验证码已过期（有效期 5 分钟），请重新获取";
        }
        if (input == null || input.trim().length() == 0) {
            return "请输入邮箱验证码";
        }
        synchronized (session) {
            if (!code.equals(session.getAttribute(KEY_CODE))) {
                return "验证码已使用，请重新获取";
            }
            Integer count = (Integer) session.getAttribute(KEY_ATTEMPTS);
            int attempts = count == null ? 0 : count.intValue();
            if (!code.equals(input.trim())) {
                session.setAttribute(KEY_ATTEMPTS, Integer.valueOf(attempts + 1));
                if (attempts >= 4) {
                    clear(session);
                    return "错误次数已达 5 次，请重新获取验证码";
                }
                return "验证码不正确";
            }
            clear(session);
        }
        return null;
    }

    /**
     * 清除本会话的验证码相关数据。
     *
     * @param session 当前会话
     */
    public static void clear(HttpSession session) {
        if (session == null) {
            return;
        }
        session.removeAttribute(KEY_CODE);
        session.removeAttribute(KEY_EMAIL);
        session.removeAttribute(KEY_EXPIRE);
        session.removeAttribute(KEY_ATTEMPTS);
    }

    /**
     * 发送验证码邮件；邮件服务未配置时返回 false，不发送。
     *
     * @param to   收件邮箱
     * @param code 验证码
     * @return true 表示已成功投递到 SMTP 服务器
     */
    public static boolean send(String to, String code) {
        if (mailConfig == null) {
            return false;
        }

        final String username = mailConfig.getProperty("mail.username");
        final String password = mailConfig.getProperty("mail.password", "");
        String from = mailConfig.getProperty("mail.from", username);
        String fromName = mailConfig.getProperty("mail.fromName", "Smart Library");
        if (fromName == null || fromName.trim().length() == 0 || isMojibake(fromName)) {
            fromName = "Smart Library";
        }

        Properties props = new Properties();
        props.put("mail.smtp.host", mailConfig.getProperty("mail.smtp.host"));
        props.put("mail.smtp.port", mailConfig.getProperty("mail.smtp.port", "465"));
        props.put("mail.smtp.auth", "true");
        props.put("mail.smtp.timeout", "8000");
        props.put("mail.smtp.connectiontimeout", "8000");
        if ("true".equalsIgnoreCase(mailConfig.getProperty("mail.smtp.ssl", "true"))) {
            props.put("mail.smtp.socketFactory.class", "javax.net.ssl.SSLSocketFactory");
            props.put("mail.smtp.socketFactory.port", props.getProperty("mail.smtp.port"));
        }

        Session mailSession = Session.getInstance(props, new Authenticator() {
            @Override
            protected PasswordAuthentication getPasswordAuthentication() {
                return new PasswordAuthentication(username, password);
            }
        });

        try {
            MimeMessage message = new MimeMessage(mailSession);
            message.setFrom(new InternetAddress(from, fromName, "UTF-8"));
            message.setRecipients(Message.RecipientType.TO, InternetAddress.parse(to));
            message.setSubject("【智慧图书借阅系统】注册验证码", "UTF-8");
            message.setSentDate(new Date());
            message.setContent(buildHtml(code), "text/html;charset=UTF-8");
            Transport.send(message);
            return true;
        } catch (Exception e) {
            System.err.println("[EmailVerifyUtil] 发送失败: " + e.getClass().getSimpleName() + " - " + e.getMessage());
            return false;
        }
    }

    /**
     * 粗判字符串是否为「UTF-8 被当 Latin-1 解码」产生的乱码。
     * 特征：出现 Â/Ã/æ/å/ä/ç/è/é 等拉丁扩展字符，且无中日韩字符。
     *
     * @param text 待检测文本
     * @return true 表示疑似乱码
     */
    private static boolean isMojibake(String text) {
        if (text == null) {
            return false;
        }
        boolean hasCjk = false;
        boolean hasLatinExt = false;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c >= 0x4E00 && c <= 0x9FFF) {
                hasCjk = true;
            } else if (c >= 0x00C0 && c <= 0x00FF) {
                hasLatinExt = true;
            }
        }
        return hasLatinExt && !hasCjk;
    }

    /**
     * 生成指定位数的纯数字验证码。
     *
     * @return 验证码字符串
     */
    public static String generateCode() {
        StringBuilder sb = new StringBuilder(CODE_LENGTH);
        for (int i = 0; i < CODE_LENGTH; i++) {
            sb.append(DIGITS.charAt(RANDOM.nextInt(DIGITS.length())));
        }
        return sb.toString();
    }

    /**
     * 判断邮箱格式是否基本合法。
     *
     * @param email 邮箱
     * @return true 表示格式合法
     */
    public static boolean isValidEmail(String email) {
        if (email == null) {
            return false;
        }
        String value = email.trim();
        return value.matches("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");
    }

    /**
     * 邮箱脱敏，例如 reader01@lib.edu.cn → re****@lib.edu.cn。
     *
     * @param email 原始邮箱
     * @return 脱敏后的邮箱
     */
    public static String maskEmail(String email) {
        if (email == null) {
            return "";
        }
        int at = email.indexOf('@');
        if (at <= 2) {
            return email;
        }
        return email.substring(0, 2) + "****" + email.substring(at);
    }

    /**
     * 邮件正文 HTML。
     *
     * @param code 验证码
     * @return HTML 字符串
     */
    private static String buildHtml(String code) {
        String time = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date());
        return "<div style='font-family:Microsoft YaHei,Arial,sans-serif;font-size:14px;color:#0f172a;line-height:1.9'>"
                + "<p>您好，欢迎注册智慧图书借阅与信用管理系统。</p>"
                + "<p>您的邮箱验证码为：</p>"
                + "<p style='font-size:28px;font-weight:700;letter-spacing:6px;color:#2563eb'>" + code + "</p>"
                + "<p>该验证码 5 分钟内有效，请勿泄露给他人。</p>"
                + "<p style='color:#94a3b8;font-size:12px'>发送时间：" + time + "</p>"
                + "</div>";
    }

    /**
     * 发放验证码的结果。
     */
    public static class IssueResult {

        private final boolean ok;
        private final String message;
        private IssueResult(boolean ok, String message) {
            this.ok = ok;
            this.message = message;
        }

        /**
         * 构造成功结果。
         *
         * @param message 提示文案
         * @return 结果对象
         */
        public static IssueResult success(String message) {
            return new IssueResult(true, message);
        }

        /**
         * 构造失败结果。
         *
         * @param message 提示文案
         * @return 结果对象
         */
        public static IssueResult fail(String message) {
            return new IssueResult(false, message);
        }

        /** 是否成功。 */
        public boolean isOk() {
            return ok;
        }

        /** 提示文案。 */
        public String getMessage() {
            return message;
        }

    }
}
