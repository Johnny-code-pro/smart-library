package com.library.util;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.Properties;

/**
 * 智能体配置读取器。
 *
 * <p>从 classpath 读取 agent.properties（部署后位于 WEB-INF/classes）。
 * 文件缺失或读取失败时使用内置默认值，保证系统照常启动。</p>
 *
 * <p>允许用 JVM 参数 -Dagent.api-key=xxx 覆盖文件配置，
 * 便于服务器上不改文件直接注入密钥。</p>
 */
public final class AgentConfig {

    /** 配置文件在 classpath 中的位置 */
    private static final String FILE = "agent.properties";

    /** 文件缺失时的兜底配置 */
    private static final Properties PROPS = load();

    private AgentConfig() {
    }

    private static Properties load() {
        Properties props = new Properties();
        InputStream in = null;
        try {
            in = AgentConfig.class.getClassLoader().getResourceAsStream(FILE);
            if (in != null) {
                // 用 UTF-8 读，避免中文提示乱码
                props.load(new InputStreamReader(in, "UTF-8"));
            }
        } catch (IOException e) {
            // 配置读不到不阻断启动，走规则应答
        } finally {
            if (in != null) {
                try {
                    in.close();
                } catch (IOException ignored) {
                    // 关闭失败无需处理
                }
            }
        }
        return props;
    }

    /**
     * 取配置字符串，优先 JVM 参数。
     *
     * @param key          配置名
     * @param defaultValue 默认值
     * @return 配置值，空白视为默认值
     */
    public static String get(String key, String defaultValue) {
        String value = System.getProperty(key);
        if (value == null || value.trim().length() == 0) {
            value = PROPS.getProperty(key);
        }
        if (value == null || value.trim().length() == 0) {
            return defaultValue;
        }
        return value.trim();
    }

    /**
     * 取配置整数。
     *
     * @param key          配置名
     * @param defaultValue 默认值
     * @return 整数配置
     */
    public static int getInt(String key, int defaultValue) {
        String value = get(key, null);
        if (value == null) {
            return defaultValue;
        }
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    /**
     * 取配置小数。
     *
     * @param key          配置名
     * @param defaultValue 默认值
     * @return 小数值
     */
    public static double getDouble(String key, double defaultValue) {
        String value = get(key, null);
        if (value == null) {
            return defaultValue;
        }
        try {
            return Double.parseDouble(value);
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    /**
     * 是否启用真实大模型：开关为 true 且 Key 非空。
     *
     * @return true 表示调用接口，false 表示本地规则应答
     */
    public static boolean isAiEnabled() {
        return "true".equalsIgnoreCase(get("agent.enabled", "false"))
                && get("agent.api-key", "").length() > 0;
    }

    /**
     * 接口地址。
     *
     * @return 完整 URL
     */
    public static String baseUrl() {
        return get("agent.base-url", "https://api.deepseek.com/v1/chat/completions");
    }

    /**
     * 模型名。
     *
     * @return 模型标识
     */
    public static String model() {
        return get("agent.model", "deepseek-chat");
    }

    /**
     * API Key。
     *
     * @return 密钥
     */
    public static String apiKey() {
        return get("agent.api-key", "");
    }

    /**
     * 连接超时（毫秒）。
     *
     * @return 毫秒数
     */
    public static int connectTimeout() {
        return getInt("agent.connect-timeout-ms", 8000);
    }

    /**
     * 读取超时（毫秒）。
     *
     * @return 毫秒数
     */
    public static int readTimeout() {
        return getInt("agent.read-timeout-ms", 30000);
    }

    /**
     * 单次回答最大 token 数。
     *
     * @return token 上限
     */
    public static int maxTokens() {
        return getInt("agent.max-tokens", 600);
    }

    /**
     * 生成温度，越低越稳定。
     *
     * @return 温度值
     */
    public static double temperature() {
        return getDouble("agent.temperature", 0.3D);
    }

    /**
     * 单次注入馆藏条数上限。
     *
     * @return 条数
     */
    public static int maxBooks() {
        return getInt("agent.max-books", 6);
    }
}