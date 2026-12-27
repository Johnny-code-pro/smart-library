package com.library.service;

/**
 * 模块装配点（唯一换绑处）。
 *
 * <p>成员 E（黄子健：管理端全量）在柜台借还时，直接
 * {@code new BorrowService().borrow(readerId, bookId, "ADMIN")} 即可，
 * 方法不依赖 HttpSession；本类只负责给 D 的罚金实现留一个注入口。</p>
 */
public final class AppContext {

    private static volatile PenaltyGateway penaltyGateway = new StubPenaltyGateway();

    private AppContext() {
    }

    public static PenaltyGateway penaltyGateway() {
        return penaltyGateway;
    }

    /** D 的实现交付后，在 ServletContextListener 里调用一次即可完成换绑。 */
    public static void setPenaltyGateway(PenaltyGateway gateway) {
        penaltyGateway = (gateway == null) ? new StubPenaltyGateway() : gateway;
    }
}
