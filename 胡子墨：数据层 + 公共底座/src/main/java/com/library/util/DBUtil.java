package com.library.util;

import java.io.InputStream;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;

/**
 * 数据库工具类：ThreadLocal 连接管理 + 事务模板。
 *
 * <p>使用约定（务必遵守，否则会出现连接泄漏或事务失效）：</p>
 * <ol>
 *   <li>DaoImpl 只负责关闭 ResultSet 与 PreparedStatement，<b>绝不关闭 Connection</b>。</li>
 *   <li>Service 的每个业务方法在 finally 中必须调用 {@link #close()}。</li>
 *   <li>需要事务时：beginTransaction() → 多条 DAO 调用 → commit() 或 rollback() → finally 里 close()。</li>
 *   <li>close() 在事务进行中会自动跳过真实关闭，避免 DaoImpl 误关导致事务断裂。</li>
 * </ol>
 *
 * <p>连接来源：{@link ConnectionPool} 手写连接池（池参数在 db.properties 的 pool.* 项）。
 * 本类对上层 API 完全不变，DaoImpl 与 Service 无需任何改动即享受池化复用。</p>
 */
public final class DBUtil {

    /** 配置文件位置：classpath 根目录 */
    private static final String CONFIG_FILE = "db.properties";

    /** 当前线程持有的连接 */
    private static final ThreadLocal<Connection> CONN_HOLDER = new ThreadLocal<Connection>();

    /** 当前线程是否处于事务中 */
    private static final ThreadLocal<Boolean> TX_HOLDER = new ThreadLocal<Boolean>();

    private static String url;
    private static String username;
    private static String password;

    /** 连接池（手写实现，替代每次 DriverManager.getConnection） */
    private static ConnectionPool pool;

    private DBUtil() {
    }

    static {
        InputStream in = null;
        try {
            in = DBUtil.class.getClassLoader().getResourceAsStream(CONFIG_FILE);
            if (in == null) {
                throw new IllegalStateException("classpath 根目录下未找到 " + CONFIG_FILE);
            }
            Properties props = new Properties();
            props.load(in);
            String driver = props.getProperty("jdbc.driver", "com.mysql.cj.jdbc.Driver");
            url = props.getProperty("jdbc.url");
            username = props.getProperty("jdbc.username");
            password = props.getProperty("jdbc.password", "");
            if (url == null || username == null) {
                throw new IllegalStateException(CONFIG_FILE + " 缺少 jdbc.url 或 jdbc.username");
            }
            Class.forName(driver);
            int maxSize = intProperty(props, "pool.max-size", 20);
            int minIdle = intProperty(props, "pool.min-idle", 3);
            long maxWait = intProperty(props, "pool.max-wait-ms", 5000);
            pool = new ConnectionPool(url, username, password, maxSize, minIdle, maxWait);
        } catch (Exception e) {
            throw new ExceptionInInitializerError(e);
        } finally {
            if (in != null) {
                try {
                    in.close();
                } catch (Exception ignore) {
                    // 读取配置文件后的关闭动作，失败无需处理
                }
            }
        }
    }

    /**
     * 获取当前线程的连接。同一线程多次调用返回同一个 Connection。
     *
     * @return 可用连接
     * @throws SQLException 建立连接失败
     */
    public static Connection getConnection() throws SQLException {
        Connection conn = CONN_HOLDER.get();
        if (conn == null || conn.isClosed()) {
            conn = pool.borrow();
            CONN_HOLDER.set(conn);
        }
        return conn;
    }

    /**
     * 开启事务：关闭自动提交并打上事务标记。已在事务中时重复调用不做任何事。
     *
     * @throws SQLException 设置 autoCommit 失败
     */
    public static void beginTransaction() throws SQLException {
        if (isTransactionActive()) {
            return;
        }
        Connection conn = getConnection();
        conn.setAutoCommit(false);
        TX_HOLDER.set(Boolean.TRUE);
    }

    /**
     * 提交事务，并恢复自动提交、清除事务标记。
     * 提交后本线程的连接仍保留，由 finally 中的 {@link #close()} 关闭。
     *
     * @throws SQLException 提交失败
     */
    public static void commit() throws SQLException {
        Connection conn = CONN_HOLDER.get();
        if (conn == null) {
            return;
        }
        if (!isTransactionActive()) {
            return;
        }
        try {
            conn.commit();
        } catch (SQLException failure) {
            try { conn.rollback(); } catch (SQLException secondary) { failure.addSuppressed(secondary); }
            try { conn.setAutoCommit(true); } catch (SQLException secondary) { failure.addSuppressed(secondary); }
            finally {
                closeConnectionQuietly(conn);
                CONN_HOLDER.remove();
                TX_HOLDER.remove();
            }
            throw failure;
        }
        TX_HOLDER.remove();
        try {
            conn.setAutoCommit(true);
        } catch (SQLException failure) {
            closeConnectionQuietly(conn);
            CONN_HOLDER.remove();
            throw failure;
        }
    }

    /**
     * 回滚事务，并恢复自动提交、清除事务标记。回滚异常只打印堆栈，不向外抛出，
     * 以免掩盖业务方法原本抛出的异常。
     */
    public static void rollback() {
        Connection conn = CONN_HOLDER.get();
        if (conn == null) {
            return;
        }
        try {
            conn.rollback();
        } catch (SQLException e) {
            System.err.println("[DBUtil] 事务回滚失败: " + e.getMessage());
            e.printStackTrace();
        } finally {
            try {
                conn.setAutoCommit(true);
            } catch (SQLException ignore) {
                // 连接已失效时无法恢复自动提交，交由 close() 收尾
            }
            TX_HOLDER.set(Boolean.FALSE);
        }
    }

    /**
     * 关闭本线程连接并清理 ThreadLocal。
     *
     * <p><b>安全兜底</b>：若调用时仍处于事务中（说明业务代码漏写了 commit / rollback），
     * 本方法会先自动回滚再关闭连接，并打印告警。这样即使 Service 写错，也不会把
     * 「autoCommit=false 的连接」留在 ThreadLocal 里被后续请求复用，避免出现
     * 「代码没报错但数据没提交」这类隐性数据丢失。</p>
     *
     * <p>DaoImpl 不调用本方法（只调 {@link #closeQuietly(AutoCloseable...)}），
     * 所以不存在「事务进行中被 DAO 误关」的情况。</p>
     */
    public static void close() {
        if (isTransactionActive()) {
            System.err.println("[DBUtil] 警告：事务未提交也未回滚即调用 close()，已自动回滚。"
                    + "请检查业务代码是否漏写 commit / rollback。");
            rollback();
        }
        realClose();
    }

    /**
     * 判断当前线程是否处于事务中。
     *
     * @return true 表示已 beginTransaction 且尚未 commit / rollback
     */
    public static boolean isTransactionActive() {
        return Boolean.TRUE.equals(TX_HOLDER.get());
    }

    /**
     * 强制关闭本线程连接（不论是否在事务中），仅供应用关闭或测试清理使用。
     */
    public static void forceClose() {
        TX_HOLDER.set(Boolean.FALSE);
        realClose();
    }

    /**
     * 静默关闭 ResultSet / Statement 等资源，DaoImpl 专用。
     *
     * @param resources 需要关闭的资源，允许为 null
     */
    public static void closeQuietly(AutoCloseable... resources) {
        if (resources == null) {
            return;
        }
        for (AutoCloseable resource : resources) {
            if (resource != null) {
                try {
                    resource.close();
                } catch (Exception ignore) {
                    // 资源关闭失败不影响业务流程
                }
            }
        }
    }

    private static void realClose() {
        Connection conn = CONN_HOLDER.get();
        if (conn == null) {
            TX_HOLDER.remove();
            return;
        }
        try {
            if (!conn.getAutoCommit()) {
                conn.setAutoCommit(true);
            }
        } catch (SQLException ignore) {
            // 连接已断开时忽略
        }
        // 归还到连接池：连接是池代理，close() 即归还
        closeConnectionQuietly(conn);
        CONN_HOLDER.remove();
        TX_HOLDER.remove();
    }

    /**
     * 归还连接（连接是池代理，close() 语义为归还），异常忽略。
     *
     * @param conn 连接
     */
    private static void closeConnectionQuietly(Connection conn) {
        if (conn == null) {
            return;
        }
        try {
            conn.close();
        } catch (SQLException e) {
            System.err.println("[DBUtil] 连接归还失败: " + e.getMessage());
        }
    }

    /**
     * 读取整型配置，缺失或非法时返回默认值。
     *
     * @param props        配置
     * @param key          键
     * @param defaultValue 默认值
     * @return 配置值
     */
    private static int intProperty(Properties props, String key, int defaultValue) {
        String value = props.getProperty(key);
        if (value == null || value.trim().length() == 0) {
            return defaultValue;
        }
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    /**
     * 连接池监控信息，供自检页与环境巡检使用。
     *
     * @return 形如 idle=3,total=3,borrowed=1,max=20 的文本
     */
    public static String poolStatus() {
        if (pool == null) {
            return "pool=null";
        }
        return "idle=" + pool.idleCount()
                + ",total=" + pool.totalCount()
                + ",borrowed=" + pool.borrowedCount()
                + ",max=" + pool.maxSize()
                + ",borrowTimes=" + pool.borrowTotalCount()
                + ",releaseTimes=" + pool.releaseTotalCount();
    }

    /**
     * 关闭连接池，应用停止时调用。
     */
    public static void shutdownPool() {
        if (pool != null) {
            pool.shutdown();
        }
    }

    /**
     * 批量执行同一条 SQL（批量查询/批量增删改统一入口）。
     *
     * <p>调用者只需准备 SQL 与参数数组列表，连接由本方法从 ThreadLocal 取，
     * 若当前线程已开启事务则自动加入该事务，否则走自动提交。</p>
     *
     * @param sql        带占位符的 SQL
     * @param paramList  每个元素是一条记录对应的参数数组，元素个数必须与占位符一致
     * @return 每条语句的影响行数
     * @throws RuntimeException SQL 执行失败
     */
    public static int[] executeBatch(String sql, List<Object[]> paramList) {
        if (sql == null || paramList == null || paramList.isEmpty()) {
            return new int[0];
        }
        PreparedStatement ps = null;
        try {
            ps = getConnection().prepareStatement(sql);
            for (Object[] params : paramList) {
                bindParameters(ps, params);
                ps.addBatch();
            }
            return ps.executeBatch();
        } catch (SQLException e) {
            throw new RuntimeException("批量执行失败: " + sql, e);
        } finally {
            closeQuietly(ps);
        }
    }

    /**
     * 批量执行“一个主表 + 多个子表”的多条不同 SQL。
     * 所有语句共享同一连接，配合 beginTransaction / commit 保证原子性。
     *
     * @param batchTasks 任务列表，每个元素为 {sql, List<Object[]>}
     * @return 每条 SQL 的批量执行结果
     * @throws RuntimeException 任一 SQL 失败
     */
    public static List<int[]> executeBatchTasks(List<BatchTask> batchTasks) {
        List<int[]> results = new ArrayList<int[]>();
        if (batchTasks == null || batchTasks.isEmpty()) {
            return results;
        }
        for (BatchTask task : batchTasks) {
            results.add(executeBatch(task.getSql(), task.getParamList()));
        }
        return results;
    }

    /**
     * 给 PreparedStatement 按顺序绑定参数，自动识别常用类型，null 走 setNull。
     *
     * @param ps     PreparedStatement
     * @param params 参数数组，允许为 null（表示无参数）
     * @throws SQLException 绑定失败
     */
    public static void bindParameters(PreparedStatement ps, Object[] params) throws SQLException {
        if (params == null) {
            return;
        }
        for (int i = 0; i < params.length; i++) {
            int index = i + 1;
            Object value = params[i];
            if (value == null) {
                ps.setNull(index, Types.VARCHAR);
            } else if (value instanceof String) {
                ps.setString(index, (String) value);
            } else if (value instanceof Integer) {
                ps.setInt(index, (Integer) value);
            } else if (value instanceof Long) {
                ps.setLong(index, (Long) value);
            } else if (value instanceof BigDecimal) {
                ps.setBigDecimal(index, (BigDecimal) value);
            } else if (value instanceof Timestamp) {
                ps.setTimestamp(index, (Timestamp) value);
            } else if (value instanceof java.sql.Date) {
                ps.setDate(index, (java.sql.Date) value);
            } else if (value instanceof Boolean) {
                ps.setBoolean(index, (Boolean) value);
            } else {
                ps.setObject(index, value);
            }
        }
    }

    /**
     * 把 ResultSet 当前位置读成“列名 -> 值”的 Map，供通用报表与调试使用。
     *
     * @param rs 已定位到结果行的 ResultSet
     * @return 有序 Map，key 为列标签
     * @throws SQLException 读取失败
     */
    public static Map<String, Object> readRow(ResultSet rs) throws SQLException {
        Map<String, Object> row = new LinkedHashMap<String, Object>();
        ResultSetMetaData meta = rs.getMetaData();
        int count = meta.getColumnCount();
        for (int i = 1; i <= count; i++) {
            row.put(meta.getColumnLabel(i), rs.getObject(i));
        }
        return row;
    }

    /**
     * 批量任务描述：一条 SQL + 它的多组参数。
     */
    public static class BatchTask {

        private final String sql;
        private final List<Object[]> paramList;

        /**
         * 构造批量任务。
         *
         * @param sql       带占位符的 SQL
         * @param paramList 参数组列表
         */
        public BatchTask(String sql, List<Object[]> paramList) {
            this.sql = sql;
            this.paramList = paramList;
        }

        /** 取 SQL。 */
        public String getSql() {
            return sql;
        }

        /** 取参数组列表。 */
        public List<Object[]> getParamList() {
            return paramList;
        }
    }
}
