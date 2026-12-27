package com.library.credit.service;

import com.library.credit.bean.PaymentResult;
import com.library.credit.bean.PenaltyView;
import com.library.credit.bean.ReturnOutcome;
import com.library.util.DBUtil;
import com.library.credit.persistence.PenaltyRepository;
import com.library.service.AppContext;
import com.library.service.BizResult;
import com.library.service.BorrowService;
import com.library.service.JdbcPenaltyGateway;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

public class PaymentIntegrationTest {
    public static void main(String[] args) throws Exception {
        PaymentService paymentService = new PaymentService();
        PenaltyRepository penaltyRepository = new PenaltyRepository();
        int reader01Id = readerId("reader01");
        int reader02Id = readerId("reader02");

        List<PenaltyView> unpaid = penaltyRepository.listByReader(reader01Id, 0);
        check(unpaid.size() == 2, "种子数据应有 2 笔未缴罚单，实际 " + unpaid.size());
        int alipayPenaltyId = unpaid.get(unpaid.size() - 1).getPenaltyId();
        int wechatPenaltyId = unpaid.get(0).getPenaltyId();

        try {
            paymentService.pay(reader02Id, alipayPenaltyId, "ALIPAY");
            throw new AssertionError("其他读者不应能支付该罚单");
        } catch (BusinessException expected) {
            check(expected.getMessage().contains("不属于当前读者"), "越权支付错误提示不正确");
        }

        PaymentResult alipay = paymentService.pay(reader01Id, alipayPenaltyId, "ALIPAY");
        check(alipay.getTransactionNo().startsWith("MOCK-"), "支付宝交易号格式错误");
        checkPaymentState(alipayPenaltyId, reader01Id);

        try {
            paymentService.pay(reader01Id, alipayPenaltyId, "WECHAT");
            throw new AssertionError("重复支付应被拒绝");
        } catch (BusinessException expected) {
            check(expected.getMessage().contains("已支付"), "重复支付错误提示不正确");
        }
        verifySinglePayment(alipayPenaltyId);

        PaymentResult wechat = paymentService.pay(reader01Id, wechatPenaltyId, "WECHAT");
        check("WECHAT".equals(wechat.getPaymentMethod()), "微信支付方式未保存");
        checkPaymentState(wechatPenaltyId, reader01Id);
        verifySinglePayment(wechatPenaltyId);

        verifyReturnServiceIsIdempotent(reader01Id);
        verifyPartialPaymentKeepsBorrowUnpaid(reader01Id);
        verifyConcurrentPaymentIsAppliedOnce(reader01Id);
        verifyGatewayCreatesOverdueBesideDamagePenalty(reader01Id);
        verifyGatewayCreditChangesAreIdempotent(reader01Id);
        verifyScannedPenaltyRefreshesOnFinalReturn(reader01Id);
        verifyPaidPenaltySnapshotSurvivesFinalReturn(reader01Id);
        verifyGatewayRespectsOuterTransactionRollback(reader01Id);
        verifyBorrowServiceKeepsAggregateAmount(reader01Id);
        verifyReservationCreditIsIdempotent(reader01Id);
        verifyCreditBoundariesKeepIdempotentMarkers(reader01Id);
        System.out.println("PaymentIntegrationTest PASS: payment, concurrent guard, partial settlement, "
                + "gateway idempotency, scan refresh, transaction rollback, reservation credit.");
    }

    private static void verifyPartialPaymentKeepsBorrowUnpaid(int readerId) throws Exception {
        int borrowId = createBorrow(readerId, LocalDateTime.now().minusDays(2), 2, "21.50", 0);
        int overduePenaltyId = insertPenalty(readerId, borrowId, 1, 2, "0.75", "1.50", 0);
        int damagePenaltyId = insertPenalty(readerId, borrowId, 2, 0, "0.00", "20.00", 0);

        PaymentService service = new PaymentService();
        service.pay(readerId, overduePenaltyId, "ALIPAY");
        checkMoney(borrowPenaltyAmount(borrowId), "21.50", "部分缴费后借阅汇总金额不应变化");
        check(borrowPenaltyPaid(borrowId) == 0, "仍有污损罚单未缴时，借阅不应标记为已缴清");

        service.pay(readerId, damagePenaltyId, "WECHAT");
        checkMoney(borrowPenaltyAmount(borrowId), "21.50", "全部缴费后借阅汇总金额应保持总额");
        check(borrowPenaltyPaid(borrowId) == 1, "全部罚单缴清后，借阅应标记为已缴清");
    }

    private static void verifyConcurrentPaymentIsAppliedOnce(int readerId) throws Exception {
        int borrowId = createBorrow(readerId, LocalDateTime.now().minusDays(1), 2, "1.00", 0);
        final int penaltyId = insertPenalty(readerId, borrowId, 1, 1, "1.00", "1.00", 0);
        final PaymentService service = new PaymentService();
        final CountDownLatch ready = new CountDownLatch(2);
        final CountDownLatch start = new CountDownLatch(1);
        final AtomicInteger success = new AtomicInteger();
        final AtomicInteger rejected = new AtomicInteger();

        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Future<?> first = pool.submit(new Runnable() {
                @Override
                public void run() {
                    payConcurrently(service, readerId, penaltyId, ready, start, success, rejected);
                }
            });
            Future<?> second = pool.submit(new Runnable() {
                @Override
                public void run() {
                    payConcurrently(service, readerId, penaltyId, ready, start, success, rejected);
                }
            });
            check(ready.await(5, TimeUnit.SECONDS), "并发支付线程未就绪");
            start.countDown();
            first.get(15, TimeUnit.SECONDS);
            second.get(15, TimeUnit.SECONDS);
        } finally {
            pool.shutdownNow();
        }

        check(success.get() == 1, "并发支付同一罚单只能成功一次");
        check(rejected.get() == 1, "并发重复支付应被拒绝一次");
        check(penaltyPaidStatus(penaltyId) == 1, "并发支付后罚单应为已缴");
        check(borrowPenaltyPaid(borrowId) == 1, "并发支付后借阅汇总应为已缴");
    }

    private static void payConcurrently(PaymentService service, int readerId, int penaltyId,
                                        CountDownLatch ready, CountDownLatch start,
                                        AtomicInteger success, AtomicInteger rejected) {
        ready.countDown();
        try {
            start.await();
            service.pay(readerId, penaltyId, "ALIPAY");
            success.incrementAndGet();
        } catch (BusinessException expected) {
            rejected.incrementAndGet();
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private static void verifyGatewayCreatesOverdueBesideDamagePenalty(int readerId) throws Exception {
        int borrowId = createBorrow(readerId, LocalDateTime.now().minusDays(8), 2, "20.00", 0);
        insertPenalty(readerId, borrowId, 2, 0, "0.00", "20.00", 0);
        int beforeScore = creditScore(readerId);

        JdbcPenaltyGateway gateway = new JdbcPenaltyGateway();
        BigDecimal total = gateway.settleOverdue(borrowId, readerId, 8);
        checkMoney(total, "24.50", "网关应返回逾期罚金与同借阅其他罚单的汇总金额");
        checkMoney(penaltyAmount(readerId, borrowId, 1), "4.50", "存在污损罚单时仍应生成逾期罚单");
        checkMoney(borrowPenaltyAmount(borrowId), "24.50", "网关应同步借阅罚金汇总");

        gateway.settleOverdue(borrowId, readerId, 8);
        check(creditScore(readerId) == Math.max(0, beforeScore - 5),
                "重复扫描不应重复扣减信用分");
        check(countCreditChanges(readerId, borrowId, 1) == 1,
                "同一借阅的逾期信用流水应只有一条");
    }

    private static void verifyGatewayCreditChangesAreIdempotent(int readerId) throws Exception {
        int borrowId = createBorrow(readerId, LocalDateTime.now().plusDays(2), 1, "0.00", 0);
        int beforeScore = creditScore(readerId);

        JdbcPenaltyGateway gateway = new JdbcPenaltyGateway();
        gateway.onReturnOnTime(readerId, borrowId);
        gateway.onReturnOnTime(readerId, borrowId);

        check(creditScore(readerId) == Math.min(100, beforeScore + 2),
                "按时归还加分应只执行一次并封顶 100");
        check(countCreditChanges(readerId, borrowId, 2) == 1,
                "同一借阅的按时归还信用流水应只有一条");
    }

    private static void verifyScannedPenaltyRefreshesOnFinalReturn(int readerId) throws Exception {
        LocalDateTime now = LocalDateTime.now();
        int borrowId = createBorrow(readerId, now.minusDays(5), 2, "0.00", 0);

        JdbcPenaltyGateway gateway = new JdbcPenaltyGateway();
        gateway.settleOverdue(borrowId, readerId, 5);
        checkMoney(penaltyAmount(readerId, borrowId, 1), "2.50", "扫描阶段罚金应为 5 天金额");

        ReturnOutcome outcome = new ReturnPenaltyService().returnBook(
                readerId, borrowId, now.plusDays(3));
        check(outcome.getOverdueDays() == 8, "最终还书应按 8 天重新计算逾期");
        checkMoney(penaltyAmount(readerId, borrowId, 1), "4.50", "未缴扫描罚单应刷新为最终金额");
        checkMoney(outcome.getPenaltyAmount(), "4.50", "还书结果应返回刷新后的罚金");
        checkMoney(borrowPenaltyAmount(borrowId), "4.50", "借阅汇总应同步刷新后的罚金");
        check(countCreditChanges(readerId, borrowId, 1) == 1,
                "扫描后最终还书不应重复扣减信用分");
    }

    private static void verifyPaidPenaltySnapshotSurvivesFinalReturn(int readerId) throws Exception {
        LocalDateTime now = LocalDateTime.now();
        int borrowId = createBorrow(readerId, now.minusDays(8), 2, "0.00", 0);

        JdbcPenaltyGateway gateway = new JdbcPenaltyGateway();
        gateway.settleOverdue(borrowId, readerId, 8);
        int penaltyId = penaltyId(readerId, borrowId, 1);
        new PaymentService().pay(readerId, penaltyId, "WECHAT");

        ReturnOutcome outcome = new ReturnPenaltyService().returnBook(
                readerId, borrowId, now.plusDays(10));
        checkMoney(penaltyAmount(readerId, borrowId, 1), "4.50",
                "已缴逾期罚单不能在最终还书时改变金额");
        checkMoney(outcome.getPenaltyAmount(), "4.50", "已缴罚单应返回支付时金额快照");
        checkMoney(borrowPenaltyAmount(borrowId), "4.50", "借阅汇总应保持已缴罚单金额");
        check(borrowPenaltyPaid(borrowId) == 1, "已缴罚单还书后仍应保持已缴状态");
        check(countCreditChanges(readerId, borrowId, 1) == 1,
                "已缴罚单最终还书不应再次扣减信用分");
    }

    private static void verifyGatewayRespectsOuterTransactionRollback(int readerId) throws Exception {
        int borrowId = createBorrow(readerId, LocalDateTime.now().minusDays(8), 2, "0.00", 0);
        JdbcPenaltyGateway gateway = new JdbcPenaltyGateway();

        DBUtil.beginTransaction();
        try {
            gateway.settleOverdue(borrowId, readerId, 8);
        } finally {
            DBUtil.rollback();
            DBUtil.close();
        }

        check(countPenalties(readerId, borrowId, 1) == 0,
                "外层事务回滚后不应残留逾期罚单");
        check(countCreditChanges(readerId, borrowId, 1) == 0,
                "外层事务回滚后不应残留信用流水");
        checkMoney(borrowPenaltyAmount(borrowId), "0.00",
                "外层事务回滚后借阅罚金汇总应恢复");
    }

    private static void verifyBorrowServiceKeepsAggregateAmount(int readerId) throws Exception {
        int borrowId = createBorrow(readerId, LocalDateTime.now().minusDays(8), 0, "20.00", 0);
        insertPenalty(readerId, borrowId, 2, 0, "0.00", "20.00", 0);
        AppContext.setPenaltyGateway(new JdbcPenaltyGateway());

        BizResult result = new BorrowService().returnBook(borrowId, readerId, "READER");
        check(result.isSuccess(), "借阅模块还书应成功: " + result.getMessage());
        checkMoney(penaltyAmount(readerId, borrowId, 1), "4.50", "借阅还书应生成逾期罚单");
        checkMoney(borrowPenaltyAmount(borrowId), "24.50",
                "借阅模块还书后不能覆盖同借阅其他罚单的汇总金额");
        check(countCreditChanges(readerId, borrowId, 1) == 1,
                "借阅模块还书后逾期信用流水应只有一条");
    }

    private static void verifyReservationCreditIsIdempotent(int readerId) throws Exception {
        int reserveId = createReservation(readerId);
        int beforeScore = creditScore(readerId);

        JdbcPenaltyGateway gateway = new JdbcPenaltyGateway();
        gateway.onReservationExpired(readerId, reserveId);
        gateway.onReservationExpired(readerId, reserveId);

        check(creditScore(readerId) == Math.max(0, beforeScore - 5),
                "预约过期应只扣减一次信用分");
        check(countCreditChanges(readerId, reserveId, 4) == 1,
                "同一预约的违约信用流水应只有一条");
    }

    private static void verifyCreditBoundariesKeepIdempotentMarkers(int readerId) throws Exception {
        setCreditScore(readerId, 100);
        LocalDateTime now = LocalDateTime.now();

        int cappedBorrowId = createBorrow(readerId, now.plusDays(2), 0, "0.00", 0);
        ReturnOutcome capped = new ReturnPenaltyService().returnBook(
                readerId, cappedBorrowId, now);
        check(!capped.isCreditChanged(), "信用分 100 时按时归还的实际变动应为 0");
        check(capped.getBeforeScore() == 100 && capped.getAfterScore() == 100,
                "信用分 100 时应保持封顶");
        check(countCreditChanges(readerId, cappedBorrowId, 2) == 1,
                "信用分封顶时仍应保留 0 分幂等流水");
        setCreditScore(readerId, 50);
        new ReturnPenaltyService().returnBook(readerId, cappedBorrowId, now);
        check(creditScore(readerId) == 50, "已处理过的按时归还不能因分数变化再次加分");
        check(countCreditChanges(readerId, cappedBorrowId, 2) == 1,
                "重复处理封顶归还时不能新增流水");

        setCreditScore(readerId, 0);
        int floorBorrowId = createBorrow(readerId, now.minusDays(2), 2, "0.00", 0);
        ReturnOutcome floored = new ReturnPenaltyService().returnBook(
                readerId, floorBorrowId, now);
        check(!floored.isCreditChanged(), "信用分 0 时逾期归还的实际变动应为 0");
        check(floored.getBeforeScore() == 0 && floored.getAfterScore() == 0,
                "信用分 0 时应保持下限");
        check(countCreditChanges(readerId, floorBorrowId, 1) == 1,
                "信用分触底时仍应保留 0 分幂等流水");
        setCreditScore(readerId, 50);
        new ReturnPenaltyService().returnBook(readerId, floorBorrowId, now);
        check(creditScore(readerId) == 50, "已处理过的逾期归还不能因分数变化再次扣分");
        check(countCreditChanges(readerId, floorBorrowId, 1) == 1,
                "重复处理触底归还时不能新增流水");
    }

    private static void verifyReturnServiceIsIdempotent(int readerId) throws Exception {
        int borrowId;
        int bookId;
        try (Connection connection = DBUtil.getConnection()) {
            bookId = scalarInt(connection, "SELECT MIN(book_id) FROM book");
            String sql = "INSERT INTO borrow "
                    + "(reader_id, book_id, borrow_time, due_time, return_time, status, penalty_amount, penalty_paid, remark) "
                    + "VALUES (?, ?, DATE_SUB(NOW(), INTERVAL 10 DAY), DATE_SUB(NOW(), INTERVAL 8 DAY), NULL, 0, 0, 0, 'integration test')";
            try (PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                statement.setInt(1, readerId);
                statement.setInt(2, bookId);
                statement.executeUpdate();
                try (ResultSet keys = statement.getGeneratedKeys()) {
                    keys.next();
                    borrowId = keys.getInt(1);
                }
            }
        }

        ReturnPenaltyService service = new ReturnPenaltyService();
        ReturnOutcome first = service.returnBook(readerId, borrowId, LocalDateTime.now());
        check(first.isPenaltyCreated(), "首次还书应生成罚单");
        check(first.getOverdueDays() == 8, "测试借阅应逾期 8 天");
        check(first.getPenaltyAmount().compareTo(new BigDecimal("4.50")) == 0, "8 天罚金应为 4.50");
        check(first.isCreditChanged(), "首次还书应产生信用流水");

        ReturnOutcome second = service.returnBook(readerId, borrowId, LocalDateTime.now());
        check(!second.isPenaltyCreated(), "重复还书不应再次生成罚单");
        check(!second.isCreditChanged(), "重复还书不应再次改变信用分");

        try (Connection connection = DBUtil.getConnection()) {
            int penaltyCount = scalarInt(connection,
                    "SELECT COUNT(*) FROM penalty WHERE borrow_id = " + borrowId + " AND penalty_type = 1");
            int creditCount = scalarInt(connection,
                    "SELECT COUNT(*) FROM credit_log WHERE ref_id = " + borrowId + " AND change_type IN (1, 2)");
            check(penaltyCount == 1, "重复调用后罚单数量应保持 1");
            check(creditCount == 1, "重复调用后信用流水数量应保持 1");
        }
    }

    private static int createBorrow(int readerId, LocalDateTime dueTime, int status,
                                    String penaltyAmount, int penaltyPaid) throws Exception {
        try (Connection connection = DBUtil.getConnection()) {
            int bookId = scalarInt(connection, "SELECT MIN(book_id) FROM book");
            String sql = "INSERT INTO borrow "
                    + "(reader_id, book_id, borrow_time, due_time, return_time, status, "
                    + "penalty_amount, penalty_paid, remark) "
                    + "VALUES (?, ?, ?, ?, NULL, ?, ?, ?, 'integration audit')";
            try (PreparedStatement statement = connection.prepareStatement(
                    sql, Statement.RETURN_GENERATED_KEYS)) {
                statement.setInt(1, readerId);
                statement.setInt(2, bookId);
                statement.setTimestamp(3, Timestamp.valueOf(dueTime.minusDays(30)));
                statement.setTimestamp(4, Timestamp.valueOf(dueTime));
                statement.setInt(5, status);
                statement.setBigDecimal(6, new BigDecimal(penaltyAmount));
                statement.setInt(7, penaltyPaid);
                statement.executeUpdate();
                try (ResultSet keys = statement.getGeneratedKeys()) {
                    check(keys.next(), "新增借阅记录未返回主键");
                    return keys.getInt(1);
                }
            }
        }
    }

    private static int createReservation(int readerId) throws Exception {
        try (Connection connection = DBUtil.getConnection()) {
            int bookId = scalarInt(connection, "SELECT MAX(book_id) FROM book");
            String sql = "INSERT INTO reservation (reader_id, book_id, reserve_time, status) "
                    + "VALUES (?, ?, NOW(), 4)";
            try (PreparedStatement statement = connection.prepareStatement(
                    sql, Statement.RETURN_GENERATED_KEYS)) {
                statement.setInt(1, readerId);
                statement.setInt(2, bookId);
                statement.executeUpdate();
                try (ResultSet keys = statement.getGeneratedKeys()) {
                    check(keys.next(), "新增预约记录未返回主键");
                    return keys.getInt(1);
                }
            }
        }
    }

    private static int insertPenalty(int readerId, int borrowId, int penaltyType,
                                     int overdueDays, String dailyRate, String amount,
                                     int paidStatus) throws Exception {
        try (Connection connection = DBUtil.getConnection()) {
            String sql = "INSERT INTO penalty "
                    + "(reader_id, borrow_id, penalty_type, overdue_days, daily_rate, amount, "
                    + "paid_status, paid_time, remark, create_time) "
                    + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, 'integration audit', NOW())";
            try (PreparedStatement statement = connection.prepareStatement(
                    sql, Statement.RETURN_GENERATED_KEYS)) {
                statement.setInt(1, readerId);
                statement.setInt(2, borrowId);
                statement.setInt(3, penaltyType);
                statement.setInt(4, overdueDays);
                statement.setBigDecimal(5, new BigDecimal(dailyRate));
                statement.setBigDecimal(6, new BigDecimal(amount));
                statement.setInt(7, paidStatus);
                if (paidStatus == 1) {
                    statement.setTimestamp(8, new Timestamp(System.currentTimeMillis()));
                } else {
                    statement.setNull(8, java.sql.Types.TIMESTAMP);
                }
                statement.executeUpdate();
                try (ResultSet keys = statement.getGeneratedKeys()) {
                    check(keys.next(), "新增罚单未返回主键");
                    return keys.getInt(1);
                }
            }
        }
    }

    private static int penaltyId(int readerId, int borrowId, int penaltyType) throws Exception {
        try (Connection connection = DBUtil.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT penalty_id FROM penalty "
                             + "WHERE reader_id = ? AND borrow_id = ? AND penalty_type = ?")) {
            statement.setInt(1, readerId);
            statement.setInt(2, borrowId);
            statement.setInt(3, penaltyType);
            try (ResultSet resultSet = statement.executeQuery()) {
                check(resultSet.next(), "未找到预期罚单");
                return resultSet.getInt(1);
            }
        }
    }

    private static BigDecimal penaltyAmount(int readerId, int borrowId, int penaltyType)
            throws Exception {
        try (Connection connection = DBUtil.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT amount FROM penalty "
                             + "WHERE reader_id = ? AND borrow_id = ? AND penalty_type = ?")) {
            statement.setInt(1, readerId);
            statement.setInt(2, borrowId);
            statement.setInt(3, penaltyType);
            try (ResultSet resultSet = statement.executeQuery()) {
                check(resultSet.next(), "未找到预期罚单金额");
                return resultSet.getBigDecimal(1);
            }
        }
    }

    private static BigDecimal borrowPenaltyAmount(int borrowId) throws Exception {
        try (Connection connection = DBUtil.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT penalty_amount FROM borrow WHERE borrow_id = ?")) {
            statement.setInt(1, borrowId);
            try (ResultSet resultSet = statement.executeQuery()) {
                check(resultSet.next(), "未找到借阅罚金汇总");
                return resultSet.getBigDecimal(1);
            }
        }
    }

    private static int borrowPenaltyPaid(int borrowId) throws Exception {
        try (Connection connection = DBUtil.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT penalty_paid FROM borrow WHERE borrow_id = ?")) {
            statement.setInt(1, borrowId);
            try (ResultSet resultSet = statement.executeQuery()) {
                check(resultSet.next(), "未找到借阅缴费状态");
                return resultSet.getInt(1);
            }
        }
    }

    private static int penaltyPaidStatus(int penaltyId) throws Exception {
        try (Connection connection = DBUtil.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT paid_status FROM penalty WHERE penalty_id = ?")) {
            statement.setInt(1, penaltyId);
            try (ResultSet resultSet = statement.executeQuery()) {
                check(resultSet.next(), "未找到罚单支付状态");
                return resultSet.getInt(1);
            }
        }
    }

    private static int creditScore(int readerId) throws Exception {
        try (Connection connection = DBUtil.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT credit_score FROM reader WHERE reader_id = ?")) {
            statement.setInt(1, readerId);
            try (ResultSet resultSet = statement.executeQuery()) {
                check(resultSet.next(), "未找到读者信用分");
                return resultSet.getInt(1);
            }
        }
    }

    private static void setCreditScore(int readerId, int score) throws Exception {
        try (Connection connection = DBUtil.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "UPDATE reader SET credit_score = ? WHERE reader_id = ?")) {
            statement.setInt(1, score);
            statement.setInt(2, readerId);
            check(statement.executeUpdate() == 1, "更新读者信用分失败");
        }
    }

    private static int countCreditChanges(int readerId, int refId, int changeType) throws Exception {
        try (Connection connection = DBUtil.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT COUNT(*) FROM credit_log "
                             + "WHERE reader_id = ? AND ref_id = ? AND change_type = ?")) {
            statement.setInt(1, readerId);
            statement.setInt(2, refId);
            statement.setInt(3, changeType);
            try (ResultSet resultSet = statement.executeQuery()) {
                resultSet.next();
                return resultSet.getInt(1);
            }
        }
    }

    private static int countPenalties(int readerId, int borrowId, int penaltyType) throws Exception {
        try (Connection connection = DBUtil.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT COUNT(*) FROM penalty "
                             + "WHERE reader_id = ? AND borrow_id = ? AND penalty_type = ?")) {
            statement.setInt(1, readerId);
            statement.setInt(2, borrowId);
            statement.setInt(3, penaltyType);
            try (ResultSet resultSet = statement.executeQuery()) {
                resultSet.next();
                return resultSet.getInt(1);
            }
        }
    }

    private static void checkMoney(BigDecimal actual, String expected, String message) {
        check(actual != null && actual.compareTo(new BigDecimal(expected)) == 0, message);
    }

    private static void checkPaymentState(int penaltyId, int readerId) throws Exception {
        try (Connection connection = DBUtil.getConnection()) {
            String sql = "SELECT p.paid_status, p.paid_time, b.penalty_paid "
                    + "FROM penalty p JOIN borrow b ON b.borrow_id = p.borrow_id "
                    + "WHERE p.penalty_id = ? AND p.reader_id = ?";
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setInt(1, penaltyId);
                statement.setInt(2, readerId);
                try (ResultSet resultSet = statement.executeQuery()) {
                    check(resultSet.next(), "支付后找不到罚单");
                    check(resultSet.getInt("paid_status") == 1, "罚单未标记为已缴");
                    check(resultSet.getTimestamp("paid_time") != null, "罚单未写入支付时间");
                    check(resultSet.getInt("penalty_paid") == 1, "借阅记录未同步为已缴");
                }
            }
        }
    }

    private static void verifySinglePayment(int penaltyId) throws Exception {
        try (Connection connection = DBUtil.getConnection()) {
            int paidCount = scalarInt(connection,
                    "SELECT COUNT(*) FROM penalty WHERE penalty_id = " + penaltyId + " AND paid_status = 1");
            check(paidCount == 1, "罚单支付状态不唯一");
        }
    }

    private static int readerId(String username) throws Exception {
        try (Connection connection = DBUtil.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT reader_id FROM reader WHERE username = ?")) {
            statement.setString(1, username);
            try (ResultSet resultSet = statement.executeQuery()) {
                check(resultSet.next(), "读者不存在: " + username);
                return resultSet.getInt(1);
            }
        }
    }

    private static int scalarInt(Connection connection, String sql) throws Exception {
        try (Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery(sql)) {
            resultSet.next();
            return resultSet.getInt(1);
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
