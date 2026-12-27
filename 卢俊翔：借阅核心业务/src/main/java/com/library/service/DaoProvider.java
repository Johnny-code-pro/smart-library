package com.library.service;

import com.library.dao.BookDao;
import com.library.dao.BorrowDao;
import com.library.dao.PenaltyDao;
import com.library.dao.ReaderDao;
import com.library.dao.ReservationDao;
import com.library.service.support.SimpleJdbcDaos;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * DAO 提供者 —— 让借阅业务层与数据层实现解耦。
 *
 * <p>加载顺序：</p>
 * <ol>
 *   <li>优先反射加载组长（胡子墨）已交付的 {@code com.library.dao.impl.XxxDaoImpl}
 *       —— 2026-12-07 已同步远程 9 个 DaoImpl，<b>默认就走这里</b>；</li>
 *   <li>类不存在或实例化失败才回退到 C 自带的精简 JDBC 自测桩
 *       {@link SimpleJdbcDaos}，并在控制台打印原因，避免「静默降级」导致联调困惑；</li>
 *   <li>可用 {@link #forceStub(boolean)} 强制走自测桩，便于对比联调。</li>
 * </ol>
 *
 * <p><b>无需修改任何业务代码</b>：真实实现就绪后反射自动切换。
 * 用 {@link #activeImplementation(Class)} 可随时查看当前实际生效的实现类。
 * 若实现类的包名不同，只改本类的 {@code IMPL_PKG} 常量一处。</p>
 *
 * <p>本类只依赖 com.library.dao 的接口，不 import java.sql.Connection。</p>
 */
public final class DaoProvider {

    /** 组长的 DaoImpl 包名；若不同只改这一行 */
    private static final String IMPL_PKG = "com.library.dao.impl";

    private static final Map<Class<?>, Object> CACHE = new ConcurrentHashMap<Class<?>, Object>();

    /** 每个接口当前实际生效的实现类全名，联调排障用 */
    private static final Map<Class<?>, String> ACTIVE_IMPL = new ConcurrentHashMap<Class<?>, String>();

    private static volatile boolean stubOnly = false;

    private DaoProvider() {
    }

    /** 强制使用自测桩（联调对比用），会清空缓存。 */
    public static void forceStub(boolean value) {
        stubOnly = value;
        CACHE.clear();
        ACTIVE_IMPL.clear();
    }

    /** 是否处于「强制自测桩」模式（不代表实际降级，实际实现看 activeImplementation）。 */
    public static boolean isUsingStub() {
        return stubOnly;
    }

    /** 查看某个 DAO 接口当前实际生效的实现类全名；返回 "未初始化" 表示尚未首次调用。 */
    public static String activeImplementation(Class<?> iface) {
        String name = ACTIVE_IMPL.get(iface);
        return name == null ? "未初始化（首次调用时加载）" : name;
    }

    public static ReaderDao readerDao() {
        return get(ReaderDao.class);
    }

    public static BookDao bookDao() {
        return get(BookDao.class);
    }

    public static BorrowDao borrowDao() {
        return get(BorrowDao.class);
    }

    public static ReservationDao reservationDao() {
        return get(ReservationDao.class);
    }

    public static PenaltyDao penaltyDao() {
        return get(PenaltyDao.class);
    }

    @SuppressWarnings("unchecked")
    private static <T> T get(Class<T> iface) {
        Object cached = CACHE.get(iface);
        if (cached != null) {
            return (T) cached;
        }
        synchronized (CACHE) {
            cached = CACHE.get(iface);
            if (cached != null) {
                return (T) cached;
            }
            Object impl = null;
            if (!stubOnly) {
                // BorrowDao -> com.library.dao.impl.BorrowDaoImpl
                String implClass = IMPL_PKG + "."
                        + iface.getSimpleName().replace("Dao", "") + "DaoImpl";
                try {
                    impl = Class.forName(implClass).getDeclaredConstructor().newInstance();
                } catch (Throwable t) {
                    System.out.println("[DaoProvider] " + implClass + " 不可用，回退自测桩："
                            + t.getClass().getName() + ": " + t.getMessage());
                    impl = null;
                }
            }
            if (impl == null) {
                impl = SimpleJdbcDaos.create(iface);
            }
            if (impl == null) {
                throw new IllegalStateException("数据层实现未就绪：" + iface.getName());
            }
            CACHE.put(iface, impl);
            ACTIVE_IMPL.put(iface, impl.getClass().getName());
            System.out.println("[DaoProvider] " + iface.getSimpleName()
                    + " -> " + impl.getClass().getName());
            return (T) impl;
        }
    }
}
