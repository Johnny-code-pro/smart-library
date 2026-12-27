package com.library.service.agent;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 助手接口的调用守卫：限流、长度限制、话题拦截、日志。
 *
 * <p>存在的意义：{@code /agent/chat} 背后是要花钱的大模型接口。
 * 如果不设防，任何人拿到一个登录态就能把它当免费 ChatGPT 用，
 * 甚至有人把自己的站反向代理到我们的接口上，让我们的 Key 替他干活。</p>
 *
 * <p>四道限制：</p>
 * <ol>
 *   <li><b>单会话</b>：每分钟 10 次、每天 200 次——防止脚本刷；</li>
 *   <li><b>单 IP</b>：每分钟 30 次——防止一个人开一堆账号轮询；</li>
 *   <li><b>长度</b>：单次问题不超过 200 字，防止有人塞长文让我们替他总结；</li>
 *   <li><b>话题</b>：明显与图书馆无关的问题直接拒答，不消耗模型调用。</li>
 * </ol>
 *
 * <p>计数放在单机内存里（{@link ConcurrentHashMap}），够课程与单机部署用；
 * 多节点部署时应换成 Redis 之类的共享计数，代码位置集中在
 * {@link #allow(String, String)} 一处，替换成本很低。</p>
 */
public final class AgentGuard {

    /** 单会话每分钟上限 */
    private static final int SESSION_PER_MINUTE = 10;

    /** 单会话每天上限 */
    private static final int SESSION_PER_DAY = 200;

    /** 单 IP 每分钟上限 */
    private static final int IP_PER_MINUTE = 30;

    /** 单次问题最大字符数 */
    public static final int MAX_QUESTION_LENGTH = 200;

    /** 会话计数：key = 会话号 */
    private static final Map<String, Window> SESSION_WINDOWS = new ConcurrentHashMap<String, Window>();

    /** IP 计数：key = IP */
    private static final Map<String, Window> IP_WINDOWS = new ConcurrentHashMap<String, Window>();

    /** 每天累计：key = 会话号，value = 日期 + 次数 */
    private static final Map<String, DayCount> SESSION_DAYS = new ConcurrentHashMap<String, DayCount>();

    /** 明显与图书馆无关的提问特征，命中即拒，不消耗模型调用 */
    private static final String[] OFF_TOPIC = {
            "写代码", "帮我写", "作文", "翻译", "写文案", "写诗", "讲笑话", "笑话",
            "天气", "股票", "基金", "彩票", "算命", "游戏攻略", "电影推荐",
            "python", "javascript", "vue", "sql 注入怎么写", "帮我做题", "考试答案"
    };

    /** 图书馆业务域关键词：命中则一定放行 */
    private static final String[] DOMAIN = {
            "书", "借", "还", "续借", "预约", "罚", "信用", "逾期", "馆藏", "库存",
            "到期", "应还", "isbn", "作者", "出版", "分类", "规则", "额度", "证", "读者", "管理员"
    };

    private AgentGuard() {
    }

    /**
     * 判断本次调用是否放行。
     *
     * @param sessionKey 会话标识（没有会话时传 null）
     * @param ip         客户端 IP
     * @return 放行返回 null；拦截返回给用户看的原因
     */
    public static String allow(String sessionKey, String ip) {
        long now = System.currentTimeMillis();

        Window ipWindow = window(IP_WINDOWS, ip == null ? "unknown" : ip, now);
        if (!ipWindow.tryAcquire(now, IP_PER_MINUTE)) {
            return "提问太频繁了，请一分钟后再试。";
        }

        if (sessionKey != null) {
            Window sessionWindow = window(SESSION_WINDOWS, sessionKey, now);
            if (!sessionWindow.tryAcquire(now, SESSION_PER_MINUTE)) {
                return "提问太频繁了，请一分钟后再试。";
            }
            DayCount day = dayCount(sessionKey, now);
            if (!day.tryAcquire(SESSION_PER_DAY)) {
                return "今天的提问次数已用完，明天再来吧。";
            }
        }
        return null;
    }

    /**
     * 话题与长度检查：与图书馆无关的问题不送去模型，省调用也省费用。
     *
     * @param question 用户问题
     * @return 需要拒答时返回原因，否则返回 null
     */
    public static String rejectReason(String question) {
        if (question == null || question.trim().length() == 0) {
            return "请输入问题内容。";
        }
        if (question.length() > MAX_QUESTION_LENGTH) {
            return "问题太长了，请控制在 " + MAX_QUESTION_LENGTH + " 字以内。";
        }
        String lower = question.toLowerCase();
        for (String word : DOMAIN) {
            if (lower.contains(word)) {
                return null;
            }
        }
        for (String word : OFF_TOPIC) {
            if (lower.contains(word)) {
                return "我只回答图书馆相关的问题，比如某本书能不能借、逾期怎么算、我的罚金是多少。";
            }
        }
        // 既没有业务词也没有明显越界词，放行交给模型判断
        return null;
    }

    /**
     * 记录一次调用，便于事后发现异常刷量。
     *
     * @param readerName 读者姓名或「管理员」
     * @param ip         客户端 IP
     * @param question   问题（截断到 40 字）
     * @param source     ai / rule
     * @param elapsedMs  耗时毫秒
     */
    public static void log(String readerName, String ip, String question, String source, long elapsedMs) {
        String time = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date());
        String q = question == null ? "" : question.replaceAll("\\s+", " ");
        if (q.length() > 40) {
            q = q.substring(0, 40) + "…";
        }
        System.out.println("[AgentChat] " + time + " | " + readerName + " | " + ip
                + " | " + source + " | " + elapsedMs + "ms | " + q);
    }

    private static Window window(Map<String, Window> map, String key, long now) {
        Window w = map.get(key);
        if (w == null) {
            w = new Window(now);
            Window existing = map.putIfAbsent(key, w);
            if (existing != null) {
                w = existing;
            }
        }
        return w;
    }

    private static DayCount dayCount(String key, long now) {
        DayCount d = SESSION_DAYS.get(key);
        if (d == null) {
            d = new DayCount(now);
            DayCount existing = SESSION_DAYS.putIfAbsent(key, d);
            if (existing != null) {
                d = existing;
            }
        }
        return d;
    }

    /** 一分钟滑动窗口。 */
    private static final class Window {

        private long start;
        private final AtomicInteger count = new AtomicInteger();

        Window(long now) {
            this.start = now;
        }

        synchronized boolean tryAcquire(long now, int limit) {
            if (now - start > 60_000L) {
                start = now;
                count.set(0);
            }
            return count.incrementAndGet() <= limit;
        }
    }

    /** 按自然日的累计计数。 */
    private static final class DayCount {

        private final String day;
        private final AtomicInteger count = new AtomicInteger();

        DayCount(long now) {
            this.day = new SimpleDateFormat("yyyyMMdd").format(new Date(now));
        }

        synchronized boolean tryAcquire(int limit) {
            String today = new SimpleDateFormat("yyyyMMdd").format(new Date());
            if (!today.equals(day)) {
                return true;      // 跨天，交给新的 DayCount 处理
            }
            return count.incrementAndGet() <= limit;
        }
    }
}