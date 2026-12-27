package com.library.service;

import com.library.dao.ReaderDao;
import com.library.dao.impl.ReaderDaoImpl;
import com.library.entity.Reader;
import com.library.util.DBUtil;
import com.library.util.MD5Util;

import java.util.List;

/**
 * 读者账号业务：注册、登录、唯一性校验。
 *
 * <p>业务规则来源：任务书 B-D2-01 / B-D2-02</p>
 * <ul>
 *   <li>登录凭据为「借书证号 + 密码」，不是用户名。</li>
 *   <li>密码 6-16 位，必须同时含字母和数字。</li>
 *   <li>借书证号、手机号均唯一，重复时必须给出明确中文提示。</li>
 *   <li>注册成功后信用分默认 100、可借上限 5 册、状态正常（1）。</li>
 * </ul>
 *
 * <p>所有方法遵循公共底座约定：DaoImpl 不关连接，本层在每个方法的 finally 中调用
 * {@link DBUtil#close()}。</p>
 */
public class ReaderService {

    /** 密码最小长度 */
    private static final int PWD_MIN = 6;
    /** 密码最大长度 */
    private static final int PWD_MAX = 16;
    /** 借书证号最小长度 */
    private static final int CARD_MIN = 4;
    /** 借书证号最大长度，与表字段 VARCHAR(20) 对齐 */
    private static final int CARD_MAX = 20;

    /** 默认头像：男 */
    public static final String AVATAR_MALE = "/static/img/avatar-male.png";
    /** 默认头像：女 */
    public static final String AVATAR_FEMALE = "/static/img/avatar-female.png";
    /** 自定义上传头像的目录前缀，改头像时只接受这两个前缀下的路径 */
    private static final String UPLOAD_AVATAR_PREFIX = "/upload/avatar/";
    private static final String DEFAULT_AVATAR_PREFIX = "/static/img/avatar-";

    private final ReaderDao readerDao = new ReaderDaoImpl();

    /**
     * 读者登录校验。
     *
     * @param cardNo   借书证号
     * @param password 明文密码
     * @return 登录成功的读者对象（含 readerId、cardNo、realName 等）
     * @throws ServiceException 账号不存在、密码错误或账号被冻结
     */
    public Reader login(String cardNo, String password) {
        try {
            if (isBlank(cardNo)) {
                throw new ServiceException("请输入借书证号");
            }
            if (isBlank(password)) {
                throw new ServiceException("请输入密码");
            }
            Reader reader = readerDao.findByCardNo(cardNo.trim());
            // 账号不存在与密码错误返回同一句提示，避免被试探出哪些卡号存在
            if (reader == null) {
                throw new ServiceException("借书证号或密码错误");
            }
            if (!MD5Util.matches(password, reader.getPassword())) {
                throw new ServiceException("借书证号或密码错误");
            }
            if (reader.getStatus() != 1) {
                throw new ServiceException("该账号已被冻结，请联系管理员");
            }
            return reader;
        } finally {
            DBUtil.close();
        }
    }

    /**
     * 读者注册。
     *
     * @param form            表单组装的读者对象，cardNo / realName / gender / phone / email / readerType 由 Servlet 填入
     * @param rawPassword     明文密码
     * @param confirmPassword 确认密码
     * @return 注册成功并已回填 readerId 的读者对象
     * @throws ServiceException 任一校验不通过
     */
    public Reader register(Reader form, String rawPassword, String confirmPassword) {
        try {
            if (form == null) {
                throw new ServiceException("注册信息为空，请重新填写");
            }
            // 借书证号由系统自动分配，用户不再自定义（避免重号与不合规编号）
            String cardNo = trim(form.getCardNo());
            if (cardNo.length() == 0) {
                cardNo = generateCardNo();
            }
            String realName = trim(form.getRealName());
            String phone = trim(form.getPhone());
            String email = trim(form.getEmail());

            checkCardNo(cardNo);
            checkPassword(rawPassword, confirmPassword);
            checkRealName(realName);
            checkPhone(phone);
            checkEmail(email);

            if (readerDao.findByCardNo(cardNo) != null) {
                throw new ServiceException("该借书证号已被注册，请更换或直接登录");
            }
            if (isPhoneUsed(phone)) {
                throw new ServiceException("该手机号已被注册，请更换手机号");
            }

            form.setCardNo(cardNo);
            // 借书证号同时作为登录名写入 username，表里 username 是唯一非空字段
            form.setUsername(cardNo);
            form.setRealName(realName);
            form.setPhone(phone);
            form.setEmail(email);
            // 头像选填：没选时按性别给默认头像，保证任何账号都有头像可显示
            if (isBlank(form.getAvatar())) {
                form.setAvatar(defaultAvatar(form.getGender()));
            }
            form.setPassword(MD5Util.encrypt(rawPassword));
            form.setCreditScore(100);
            form.setMaxBorrow(5);
            form.setStatus(1);
            // register_time 交给 DaoImpl 填当前时间
            form.setRegisterTime(null);

            // 并发注册时可能撞号：捕获唯一键冲突，重新分配后重试，最多 5 次
            int attempts = 0;
            while (true) {
                try {
                    readerDao.insert(form);
                    return form;
                } catch (RuntimeException e) {
                    if (!isDuplicateKey(e) || attempts >= 5) {
                        throw e;
                    }
                    attempts++;
                    String retry = generateCardNo();
                    form.setCardNo(retry);
                    form.setUsername(retry);
                }
            }
        } finally {
            DBUtil.close();
        }
    }

    /**
     * 按借书证号查读者，供页面显示或后续扩展使用。
     *
     * @param cardNo 借书证号
     * @return 读者对象，查不到返回 null
     */
    public Reader findByCardNo(String cardNo) {
        try {
            if (isBlank(cardNo)) {
                return null;
            }
            return readerDao.findByCardNo(cardNo.trim());
        } finally {
            DBUtil.close();
        }
    }

    /**
     * 按性别返回默认头像路径。
     *
     * @param gender 1-男 0-女（其他值按男处理，保证一定有头像）
     * @return 默认头像的相对路径
     */
    public String defaultAvatar(int gender) {
        return gender == 0 ? AVATAR_FEMALE : AVATAR_MALE;
    }

    /**
     * 修改读者头像。
     *
     * <p>为避免前端传入任意地址（外链、路径穿越），只接受两类值：
     * 内置默认头像 {@code /static/img/avatar-*.png}，以及本系统上传目录 {@code /upload/avatar/...}。</p>
     *
     * @param readerId   读者ID
     * @param avatarPath 头像相对路径
     * @return 更新后的读者对象（用于刷新 Session）
     * @throws ServiceException 路径非法、未登录或保存失败
     */
    public Reader updateAvatar(int readerId, String avatarPath) {
        try {
            if (readerId <= 0) {
                throw new ServiceException("登录状态已失效，请重新登录");
            }
            String path = normalizeAvatar(avatarPath);
            if (path == null) {
                throw new ServiceException("头像地址不合法，请重新选择头像");
            }
            int rows = readerDao.updateAvatar(readerId, path);
            if (rows <= 0) {
                throw new ServiceException("头像保存失败，请稍后重试");
            }
            return readerDao.findById(readerId);
        } finally {
            DBUtil.close();
        }
    }

    /**
     * 校验并规范化头像路径，非法返回 null。
     *
     * @param raw 原始路径
     * @return 合法的相对路径，或 null
     */
    private String normalizeAvatar(String raw) {
        if (isBlank(raw)) {
            return null;
        }
        String path = raw.trim();
        if (path.length() > 255 || path.indexOf("..") >= 0 || path.indexOf('\\') >= 0) {
            return null;
        }
        boolean allowed = path.startsWith(DEFAULT_AVATAR_PREFIX) || path.startsWith(UPLOAD_AVATAR_PREFIX);
        if (!allowed) {
            return null;
        }
        for (int i = 0; i < path.length(); i++) {
            char c = path.charAt(i);
            boolean ok = (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9')
                    || c == '/' || c == '.' || c == '_' || c == '-';
            if (!ok) {
                return null;
            }
        }
        return path;
    }

    /**
     * 判断手机号是否已被其他读者占用。
     *
     * <p>ReaderDao 的模糊查询只覆盖 card_no / username / real_name，不含 phone，
     * 因此这里取全部读者逐个比对。读者表数据量在课设规模内（几十条），
     * 若后续数据量增大，应由 DAO 增加 findByPhone 方法。</p>
     *
     * @param phone 待校验手机号
     * @return true 表示已存在
     */
    private boolean isPhoneUsed(String phone) {
        List<Reader> all = readerDao.findPage(null, null, 1, 1000);
        for (int i = 0; i < all.size(); i++) {
            Reader item = all.get(i);
            if (item.getPhone() != null && phone.equals(item.getPhone())) {
                return true;
            }
        }
        return false;
    }

    /** 校验借书证号：4-20 位，只允许字母和数字。 */
    /**
     * 生成唯一的借书证号：R + yyyyMM + 4 位序号，例如 R2026120001。
     * 从 0001 递增，跳过已被占用的号；超过 9999 则抛业务异常。
     *
     * @return 未被使用的借书证号
     * @throws ServiceException 号段用尽
     */
    /**
     * 判断异常链中是否包含唯一键冲突（SQLIntegrityConstraintViolationException）。
     *
     * @param e 捕获到的异常
     * @return true 表示唯一键冲突
     */
    private boolean isDuplicateKey(Throwable e) {
        Throwable cur = e;
        while (cur != null) {
            if (cur instanceof java.sql.SQLIntegrityConstraintViolationException) {
                return true;
            }
            String msg = cur.getMessage();
            if (msg != null && (msg.indexOf("Duplicate entry") >= 0 || msg.indexOf("unique") >= 0)) {
                return true;
            }
            cur = cur.getCause();
        }
        return false;
    }

    private String generateCardNo() {
        String prefix = "R" + new java.text.SimpleDateFormat("yyyyMM").format(new java.util.Date());
        for (int i = 1; i <= 9999; i++) {
            String candidate = prefix + String.format("%04d", Integer.valueOf(i));
            if (readerDao.findByCardNo(candidate) == null) {
                return candidate;
            }
        }
        throw new ServiceException("本月借书证号已用尽，请联系管理员");
    }

    private void checkCardNo(String cardNo) {
        if (isBlank(cardNo)) {
            throw new ServiceException("请输入借书证号");
        }
        if (cardNo.length() < CARD_MIN || cardNo.length() > CARD_MAX) {
            throw new ServiceException("借书证号长度需为 " + CARD_MIN + "-" + CARD_MAX + " 位");
        }
        for (int i = 0; i < cardNo.length(); i++) {
            char c = cardNo.charAt(i);
            boolean ok = (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9');
            if (!ok) {
                throw new ServiceException("借书证号只能由字母和数字组成");
            }
        }
    }

    /** 校验密码：6-16 位，必须同时包含字母和数字，且两次输入一致。 */
    private void checkPassword(String password, String confirmPassword) {
        if (isBlank(password)) {
            throw new ServiceException("请输入密码");
        }
        if (password.length() < PWD_MIN || password.length() > PWD_MAX) {
            throw new ServiceException("密码长度需为 " + PWD_MIN + "-" + PWD_MAX + " 位");
        }
        boolean hasLetter = false;
        boolean hasDigit = false;
        for (int i = 0; i < password.length(); i++) {
            char c = password.charAt(i);
            if ((c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z')) {
                hasLetter = true;
            }
            if (c >= '0' && c <= '9') {
                hasDigit = true;
            }
        }
        if (!hasLetter || !hasDigit) {
            throw new ServiceException("密码必须同时包含字母和数字");
        }
        if (confirmPassword == null || !password.equals(confirmPassword)) {
            throw new ServiceException("两次输入的密码不一致");
        }
    }

    /** 校验真实姓名：2-20 位。 */
    private void checkRealName(String realName) {
        if (isBlank(realName)) {
            throw new ServiceException("请输入真实姓名");
        }
        if (realName.length() < 2 || realName.length() > 20) {
            throw new ServiceException("真实姓名长度需为 2-20 位");
        }
    }

    /** 校验手机号：必填，11 位数字且以 1 开头。 */
    private void checkPhone(String phone) {
        if (isBlank(phone)) {
            throw new ServiceException("请输入手机号");
        }
        if (phone.length() != 11 || phone.charAt(0) != '1') {
            throw new ServiceException("手机号格式不正确，应为 11 位数字");
        }
        for (int i = 0; i < phone.length(); i++) {
            char c = phone.charAt(i);
            if (c < '0' || c > '9') {
                throw new ServiceException("手机号只能包含数字");
            }
        }
    }

    /** 校验邮箱：选填，填了就必须像一个邮箱（含 @ 且 @ 后有点号）。 */
    private void checkEmail(String email) {
        if (isBlank(email)) {
            return;
        }
        int at = email.indexOf('@');
        if (at <= 0 || at == email.length() - 1 || email.indexOf('.', at) <= at + 1) {
            throw new ServiceException("邮箱格式不正确");
        }
    }

    /** 判断字符串是否为空白（null、空串或全空格）。 */
    private boolean isBlank(String text) {
        return text == null || text.trim().length() == 0;
    }

    /** 去空格并处理 null，返回空串而不是 null，避免后端反复判空。 */
    private String trim(String text) {
        return text == null ? "" : text.trim();
    }
}
