package com.library.util;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.LinkedList;

/**
 * 手写 JDBC 连接池。
 *
 * <p>课程红线不允许引入 Druid / HikariCP，因此自己实现一个够用的版本，
 * 只依赖 JDK 8 的 {@link DriverManager} 与对象等待唤醒机制。</p>
 *
 * <p>关键设计：<b>借出的是连接代理，不是物理连接</b>。
 * 这样上层代码无论写 {@code conn.close()} 还是 {@code try (Connection c = ...)}，
 * 都会被解释为「归还到池」，而不会真的把物理连接关掉。
 * 否则像 {@code try-with-resources} 这种写法会把池里的连接直接关闭，
 * 池计数与真实连接数就会脱节，最终连接池被耗尽。</p>
 *
 * <p>其余约定：</p>
 * <ol>
 *   <li>池内空闲连接放在 {@link LinkedList} 中，取用从头部拿、归还放回尾部，保证轮换使用。</li>
 *   <li>池满且无空闲连接时，取连接会等待，超时抛出 {@link SQLException}。</li>
 *   <li>归还前校验连接是否可用（{@link Connection#isValid(int)}），坏连接丢弃并允许补建。</li>
 *   <li>归还时重置 autoCommit 与只读标记，避免上一个事务的脏状态带到下一个请求。</li>
 * </ol>
 *
 * <p>参数来自 db.properties：pool.max-size（默认 20）、pool.min-idle（默认 3）、
 * pool.max-wait-ms（默认 5000）。配置缺失时使用默认值。</p>
 */
public final class ConnectionPool {

    private final String url;
    private final String username;
    private final String password;

    /** 池容量上限 */
    private final int maxSize;

    /** 预热连接数 */
    private final int minIdle;

    /** 取连接最长等待时间（毫秒） */
    private final long maxWaitMs;

    /** 空闲的物理连接队列 */
    private final LinkedList<Connection> idle = new LinkedList<Connection>();

    /** 已创建（含借出中）的物理连接总数 */
    private int created;

    /** 借出中的连接数 */
    private int borrowed;

    /** 累计借出次数（诊断用） */
    private long borrowTotal;

    /** 累计归还次数（诊断用） */
    private long releaseTotal;

    /** 池是否已关闭 */
    private boolean closed;

    /**
     * 构造连接池，并按 minIdle 预热。
     *
     * @param url       JDBC 地址
     * @param username  账号
     * @param password  密码
     * @param maxSize   池容量上限
     * @param minIdle   预热连接数
     * @param maxWaitMs 取连接最长等待毫秒
     */
    public ConnectionPool(String url, String username, String password,
                          int maxSize, int minIdle, long maxWaitMs) {
        this.url = url;
        this.username = username;
        this.password = password;
        this.maxSize = maxSize <= 0 ? 20 : maxSize;
        this.minIdle = Math.max(0, Math.min(minIdle, this.maxSize));
        this.maxWaitMs = maxWaitMs <= 0 ? 5000L : maxWaitMs;
        warmUp();
    }

    /** 预热：建连失败只打印告警，不阻断应用启动（数据库晚起也能自愈）。 */
    private void warmUp() {
        for (int i = 0; i < minIdle; i++) {
            try {
                Connection conn = open();
                idle.addLast(conn);
                created++;
            } catch (SQLException e) {
                System.err.println("[ConnectionPool] 预热第 " + (i + 1) + " 个连接失败：" + e.getMessage());
                break;
            }
        }
    }

    /**
     * 借出一个连接代理，池满时等待最多 maxWaitMs。
     *
     * @return 连接代理，其 close() 表示归还到池
     * @throws SQLException 等待超时或建连失败
     */
    public synchronized Connection borrow() throws SQLException {
        if (closed) {
            throw new SQLException("连接池已关闭");
        }
        long deadline = System.currentTimeMillis() + maxWaitMs;
        while (true) {
            Connection physical = idle.pollFirst();
            if (physical != null) {
                if (isHealthy(physical)) {
                    borrowed++;
                    borrowTotal++;
                    return wrap(reset(physical));
                }
                discard(physical);
                continue;
            }
            if (created < maxSize) {
                Connection fresh = open();
                created++;
                borrowed++;
                borrowTotal++;
                return wrap(fresh);
            }
            long remain = deadline - System.currentTimeMillis();
            if (remain <= 0) {
                throw new SQLException("连接池已满（上限 " + maxSize
                        + "），等待 " + maxWaitMs + "ms 仍无空闲连接");
            }
            try {
                wait(remain);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new SQLException("等待连接时线程被中断", e);
            }
            if (closed) {
                throw new SQLException("连接池已关闭");
            }
        }
    }

    /**
     * 归还物理连接。仅由连接代理的 close() 调用。
     *
     * @param conn 物理连接
     */
    synchronized void releasePhysical(Connection conn) {
        if (conn == null) {
            return;
        }
        borrowed = Math.max(0, borrowed - 1);
        releaseTotal++;
        if (closed) {
            closeQuietly(conn);
            created = Math.max(0, created - 1);
            return;
        }
        if (!isHealthy(conn)) {
            discard(conn);
            notifyAll();
            return;
        }
        Connection ready = reset(conn);
        if (ready == null) {
            discard(conn);
            notifyAll();
            return;
        }
        idle.addLast(ready);
        notifyAll();
    }

    /**
     * 关闭池内所有空闲连接，并阻止后续取连接。应用停止时调用。
     */
    public synchronized void shutdown() {
        closed = true;
        for (Connection conn : idle) {
            closeQuietly(conn);
        }
        idle.clear();
        created = 0;
        borrowed = 0;
        notifyAll();
    }

    /**
     * 当前空闲连接数。
     *
     * @return 空闲数
     */
    public synchronized int idleCount() {
        return idle.size();
    }

    /**
     * 已创建的物理连接总数（含借出中）。
     *
     * @return 连接数
     */
    public synchronized int totalCount() {
        return created;
    }

    /**
     * 借出中的连接数。
     *
     * @return 借出数
     */
    public synchronized int borrowedCount() {
        return borrowed;
    }

    /**
     * 累计借出次数（诊断用）。
     *
     * @return 次数
     */
    public synchronized long borrowTotalCount() {
        return borrowTotal;
    }

    /**
     * 累计归还次数（诊断用）。
     *
     * @return 次数
     */
    public synchronized long releaseTotalCount() {
        return releaseTotal;
    }

    /**
     * 池容量上限。
     *
     * @return 上限
     */
    public int maxSize() {
        return maxSize;
    }

    /**
     * 把物理连接包装成代理，使 close() 变成归还。
     *
     * @param physical 物理连接
     * @return 连接代理
     */
    private Connection wrap(Connection physical) {
        PooledHandler handler = new PooledHandler(physical, this);
        return (Connection) Proxy.newProxyInstance(
                ConnectionPool.class.getClassLoader(),
                new Class<?>[]{Connection.class},
                handler);
    }

    /**
     * 建立一条新连接。
     *
     * @return 物理连接
     * @throws SQLException 建连失败
     */
    private Connection open() throws SQLException {
        Connection conn = DriverManager.getConnection(url, username, password);
        try {
            conn.setAutoCommit(true);
        } catch (SQLException e) {
            closeQuietly(conn);
            throw e;
        }
        return conn;
    }

    /**
     * 判断连接是否仍然可用。
     *
     * @param conn 物理连接
     * @return true 表示可用
     */
    private boolean isHealthy(Connection conn) {
        try {
            return conn != null && !conn.isClosed() && conn.isValid(1);
        } catch (SQLException e) {
            return false;
        }
    }

    /**
     * 重置连接状态，避免上一个请求留下的自动提交关闭或只读标记影响下个使用者。
     *
     * @param conn 物理连接
     * @return 重置后的连接，失败返回 null
     */
    private Connection reset(Connection conn) {
        try {
            if (!conn.getAutoCommit()) {
                conn.rollback();
                conn.setAutoCommit(true);
            }
            if (conn.isReadOnly()) {
                conn.setReadOnly(false);
            }
            return conn;
        } catch (SQLException e) {
            return null;
        }
    }

    /**
     * 丢弃一条物理连接并减少计数。
     *
     * @param conn 物理连接
     */
    private void discard(Connection conn) {
        closeQuietly(conn);
        created = Math.max(0, created - 1);
    }

    /**
     * 静默关闭物理连接。
     *
     * @param conn 物理连接
     */
    private void closeQuietly(Connection conn) {
        try {
            if (conn != null) {
                conn.close();
            }
        } catch (SQLException ignore) {
            // 连接已断开时关闭会抛异常，忽略即可
        }
    }

    /**
     * 连接代理的调用处理器：close() 归还到池，isClosed() 返回逻辑关闭状态，
     * 归还后再次使用会抛异常，其余方法直接委托给物理连接。
     */
    private static final class PooledHandler implements InvocationHandler {

        private final Connection physical;
        private final ConnectionPool pool;
        private boolean closed;

        PooledHandler(Connection physical, ConnectionPool pool) {
            this.physical = physical;
            this.pool = pool;
        }

        @Override
        public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
            String name = method.getName();
            if ("close".equals(name)) {
                close();
                return null;
            }
            if ("isClosed".equals(name)) {
                return Boolean.valueOf(closed || physical.isClosed());
            }
            if ("equals".equals(name)) {
                return Boolean.valueOf(proxy == (args == null ? null : args[0]));
            }
            if ("hashCode".equals(name)) {
                return Integer.valueOf(System.identityHashCode(proxy));
            }
            if ("toString".equals(name)) {
                return "PooledConnection[physical=" + physical + ",closed=" + closed + "]";
            }
            if (closed) {
                throw new SQLException("连接已归还到连接池，不能继续使用");
            }
            try {
                return method.invoke(physical, args);
            } catch (InvocationTargetException e) {
                throw e.getTargetException();
            }
        }

        /** 归还到池，重复调用安全。 */
        private void close() {
            if (closed) {
                return;
            }
            closed = true;
            pool.releasePhysical(physical);
        }
    }
}