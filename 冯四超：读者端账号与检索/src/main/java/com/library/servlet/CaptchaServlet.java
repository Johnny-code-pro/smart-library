package com.library.servlet;

import com.library.util.SessionKeys;

import javax.imageio.ImageIO;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.geom.QuadCurve2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.security.SecureRandom;

/**
 * 登录图形验证码（F02 辅助接口）。
 *
 * <p>GET /public/captcha 生成一张 4 位数字的 PNG 图片，答案只写进 Session，
 * 不出现在页面、JS、URL、Cookie 与响应正文里，避免脚本直接读到答案。</p>
 *
 * <p>图片带渐变底、随机干扰曲线、噪点、逐字符旋转与整体正弦扭曲，
 * 用于抬高 OCR / 机器人批量登录的门槛；干扰强度控制在人眼仍能轻松辨认。</p>
 *
 * <p>路径挂在 /public/ 下，该前缀已在 LoginFilter 白名单前缀中，
 * 因此未登录也能加载图片，无需再改过滤器。</p>
 *
 * <p>映射写在 web.xml，不使用 {@code @WebServlet} 注解（组内约定）。</p>
 */
public class CaptchaServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    /** 验证码有效期：5 分钟，与注册邮箱验证码一致 */
    public static final long CAPTCHA_EXPIRE_MS = 5 * 60 * 1000L;

    /** 图片宽高 */
    private static final int WIDTH = 128;
    private static final int HEIGHT = 44;

    /** 验证码位数 */
    private static final int CODE_LEN = 4;

    private static final char[] DIGITS = "0123456789".toCharArray();

    /** 字符颜色：偏深的蓝紫墨色，保证与浅底有足够对比 */
    private static final Color[] INK = {
            new Color(30, 58, 138),
            new Color(55, 48, 163),
            new Color(15, 23, 42),
            new Color(109, 40, 217),
            new Color(15, 118, 110)
    };

    /** 用逻辑字体，避免依赖服务器安装的字体文件 */
    private static final String[] FONT_FAMILIES = {
            Font.SANS_SERIF, Font.SERIF, Font.MONOSPACED
    };

    private final transient SecureRandom random = new SecureRandom();

    static {
        // 默认 ImageIO 会先在 java.io.tmpdir 建缓存文件再写出；
        // 服务器临时目录缺失或不可写时会直接 500。验证码图片很小，用内存缓存即可。
        ImageIO.setUseCache(false);
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        String code = randomCode();
        BufferedImage image = render(code);

        // 答案只放 Session；每次请求都覆盖旧值，旧验证码立即失效
        HttpSession session = req.getSession(true);
        session.setAttribute(SessionKeys.CAPTCHA_CODE, code);
        session.setAttribute(SessionKeys.CAPTCHA_TIME, Long.valueOf(System.currentTimeMillis()));

        resp.setContentType("image/png");
        resp.setHeader("Cache-Control", "no-store, no-cache, must-revalidate, max-age=0");
        resp.setHeader("Pragma", "no-cache");
        resp.setDateHeader("Expires", 0);

        // 仅供本地自动化验证：需要显式加 JVM 参数 -Dlibrary.captcha.debug=true 才输出答案。
        // 正常启动（双击 启动系统.bat / 云端部署）不会带此参数，浏览器拿不到任何答案。
        if (Boolean.getBoolean("library.captcha.debug")) {
            resp.setHeader("X-Captcha-Debug", code);
        }

        ImageIO.write(image, "png", resp.getOutputStream());
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        resp.sendError(HttpServletResponse.SC_METHOD_NOT_ALLOWED, "验证码图片请使用 GET 请求");
    }

    /** 生成 4 位随机数字 */
    private String randomCode() {
        StringBuilder sb = new StringBuilder(CODE_LEN);
        for (int i = 0; i < CODE_LEN; i++) {
            sb.append(DIGITS[random.nextInt(DIGITS.length)]);
        }
        return sb.toString();
    }

    /**
     * 把验证码画成带干扰的图片。
     *
     * @param code 4 位数字
     * @return PNG 源图
     */
    private BufferedImage render(String code) {
        BufferedImage img = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);

        // 1. 浅色渐变底，跟登录页右侧白底协调
        g.setPaint(new GradientPaint(0, 0, new Color(249, 252, 255),
                WIDTH, HEIGHT, new Color(224, 236, 252)));
        g.fillRect(0, 0, WIDTH, HEIGHT);

        // 2. 底层随机干扰曲线（比字符淡，不压住数字）
        for (int i = 0; i < 6; i++) {
            g.setColor(new Color(90 + random.nextInt(70), 120 + random.nextInt(60),
                    180 + random.nextInt(60), 110));
            g.setStroke(new java.awt.BasicStroke(1.0f + random.nextFloat()));
            QuadCurve2D curve = new QuadCurve2D.Float(
                    -10, random.nextInt(HEIGHT),
                    random.nextInt(WIDTH), random.nextInt(HEIGHT),
                    WIDTH + 10, random.nextInt(HEIGHT));
            g.draw(curve);
        }

        // 3. 噪点
        for (int i = 0; i < 130; i++) {
            int x = random.nextInt(WIDTH);
            int y = random.nextInt(HEIGHT);
            g.setColor(new Color(120 + random.nextInt(90), 145 + random.nextInt(80),
                    190 + random.nextInt(60), 90 + random.nextInt(90)));
            int size = 1 + random.nextInt(2);
            g.fillOval(x, y, size, size);
        }

        // 4. 逐字符绘制：随机字体、字号、颜色、上下偏移、旋转；先算总宽再居中排布
        int[] widths = new int[code.length()];
        Font[] fonts = new Font[code.length()];
        int total = 0;
        for (int i = 0; i < code.length(); i++) {
            fonts[i] = new Font(FONT_FAMILIES[random.nextInt(FONT_FAMILIES.length)],
                    Font.BOLD, 24 + random.nextInt(5));
            g.setFont(fonts[i]);
            FontMetrics fm = g.getFontMetrics();
            widths[i] = fm.charWidth(code.charAt(i));
            total += widths[i];
        }
        int gap = (WIDTH - 14 - total) / (code.length() + 1);
        if (gap < 3) {
            gap = 3;
        }

        float x = 7 + gap;
        for (int i = 0; i < code.length(); i++) {
            String ch = String.valueOf(code.charAt(i));
            g.setFont(fonts[i]);
            float cx = x + widths[i] / 2f;
            float cy = 31f + (random.nextInt(5) - 2);
            double angle = (random.nextDouble() - 0.5) * 0.5;

            AffineTransform old = g.getTransform();
            g.rotate(angle, cx, cy);

            // 白色描边：让数字从干扰线里浮出来，人眼更省力
            g.setColor(new Color(255, 255, 255, 210));
            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    if (dx != 0 || dy != 0) {
                        g.drawString(ch, x + dx * 1.3f, cy + dy * 1.3f);
                    }
                }
            }
            g.setColor(INK[random.nextInt(INK.length)]);
            g.drawString(ch, x, cy);
            g.setTransform(old);

            x += widths[i] + gap;
        }

        // 5. 上层细干扰线，穿过字符，进一步打散笔画（更淡，避免压住数字）
        for (int i = 0; i < 3; i++) {
            g.setColor(new Color(90 + random.nextInt(70), 120 + random.nextInt(70),
                    170 + random.nextInt(70), 55 + random.nextInt(40)));
            g.setStroke(new java.awt.BasicStroke(0.8f));
            int y1 = random.nextInt(HEIGHT);
            g.drawLine(0, y1, WIDTH, y1 + (random.nextInt(21) - 10));
        }

        g.dispose();

        // 6. 整体按行做正弦位移，字符轻微扭曲，人眼无感但 OCR 更难对齐
        return warp(img, random.nextDouble() * Math.PI * 2);
    }

    /** 逐行水平位移，制造轻微波浪扭曲 */
    private BufferedImage warp(BufferedImage src, double phase) {
        BufferedImage dst = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = dst.createGraphics();
        g.setColor(new Color(249, 252, 255));
        g.fillRect(0, 0, WIDTH, HEIGHT);
        g.dispose();

        for (int y = 0; y < HEIGHT; y++) {
            int shift = (int) Math.round(Math.sin(y / 4.5 + phase) * 2.0);
            for (int x = 0; x < WIDTH; x++) {
                int sx = x + shift;
                if (sx >= 0 && sx < WIDTH) {
                    dst.setRGB(x, y, src.getRGB(sx, y));
                }
            }
        }
        return dst;
    }
}
