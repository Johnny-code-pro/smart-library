package com.library.web;

import com.library.service.AppContext;
import com.library.service.JdbcPenaltyGateway;
import com.library.util.DBUtil;

import javax.servlet.ServletContextEvent;
import javax.servlet.ServletContextListener;

/**
 * 应用启动钩子：把借阅模块的罚金网关从「联调桩」换成真实实现。
 *
 * <p>借阅模块（成员C）设计时预留了 {@code AppContext.setPenaltyGateway}，
 * 本监听器在应用启动时调用一次，使还书结算与逾期扫描真正写入
 * penalty 与 credit_log 表。声明在 web.xml，不使用注解。</p>
 */
public class AppBootstrapListener implements ServletContextListener {

    @Override
    public void contextInitialized(ServletContextEvent sce) {
        AppContext.setPenaltyGateway(new JdbcPenaltyGateway());
        sce.getServletContext().log("[AppBootstrap] 罚金网关已切换为 JdbcPenaltyGateway");
        sce.getServletContext().log("[AppBootstrap] 连接池状态 " + DBUtil.poolStatus());
    }

    @Override
    public void contextDestroyed(ServletContextEvent sce) {
        // 停止应用时关闭连接池，避免 MySQL 侧残留空闲连接
        DBUtil.shutdownPool();
        sce.getServletContext().log("[AppBootstrap] 连接池已关闭");
    }
}
