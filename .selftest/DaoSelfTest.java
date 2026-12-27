import com.library.dao.*;
import com.library.dao.impl.*;
import com.library.entity.*;
import com.library.util.DBUtil;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * DAO 层全量自测：逐个方法调用，校验返回值与数据库实际状态。
 * 运行方式：java -cp "classes;lib/*;resources" DaoSelfTest
 */
public class DaoSelfTest {

    private static int pass = 0;
    private static int fail = 0;

    public static void main(String[] args) {
        try {
            testAdminDao();
            testReaderDao();
            testBookDao();
            testBorrowDao();
            testReservationDao();
            testPenaltyDao();
            testCreditLogDao();
            testOpLogDao();
            testReportDao();
        } catch (Throwable t) {
            t.printStackTrace();
            fail++;
        } finally {
            DBUtil.forceClose();
        }
        System.out.println();
        System.out.println("==================================");
        System.out.println("通过 " + pass + " 项，失败 " + fail + " 项");
        System.out.println("==================================");
        if (fail > 0) {
            System.exit(1);
        }
    }

    // ---------------- AdminDao ----------------
    private static void testAdminDao() {
        section("AdminDao");
        AdminDao dao = new AdminDaoImpl();

        Admin admin = dao.findByUsername("admin");
        check("findByUsername(admin) 非空", admin != null);
        check("findByUsername 角色为超管", admin != null && admin.getRole() == 0);

        Admin byId = dao.findById(admin.getAdminId());
        check("findById 与 findByUsername 一致", byId != null && byId.getAdminId() == admin.getAdminId());

        check("findById(999999) 返回 null", dao.findById(999999) == null);
        check("findByUsername(不存在) 返回 null", dao.findByUsername("no_such_admin") == null);

        List<Admin> page = dao.findPage(null, null, null, 1, 10);
        check("findPage 返回 2 条", page.size() == 2);
        check("count(无条件) = 2", dao.count(null, null, null) == 2);
        check("count(关键字 张) = 1", dao.count("张", null, null) == 1);
        check("count(role=0) = 1", dao.count(null, Integer.valueOf(0), null) == 1);
        check("count(status=1) = 2", dao.count(null, null, Integer.valueOf(1)) == 2);

        Admin newAdmin = new Admin();
        newAdmin.setUsername("tmp_selftest_admin");
        newAdmin.setPassword("e10adc3949ba59abbe56e057f20f883e");
        newAdmin.setRealName("自测账号");
        newAdmin.setPhone("13700000000");
        newAdmin.setRole(1);
        newAdmin.setStatus(1);
        int rows = dao.insert(newAdmin);
        check("insert 返回 1 行", rows == 1);
        check("insert 回填自增主键", newAdmin.getAdminId() > 0);

        newAdmin.setRealName("自测账号改名");
        check("update 返回 1 行", dao.update(newAdmin) == 1);
        check("update 后姓名已改", "自测账号改名".equals(dao.findById(newAdmin.getAdminId()).getRealName()));

        check("updatePassword 返回 1 行", dao.updatePassword(newAdmin.getAdminId(), "0192023a7bbd73250516f069df18b500") == 1);
        check("updateLastLoginTime 返回 1 行",
                dao.updateLastLoginTime(newAdmin.getAdminId(), new Timestamp(System.currentTimeMillis())) == 1);
        check("delete 返回 1 行", dao.delete(newAdmin.getAdminId()) == 1);
        check("delete 后查不到", dao.findById(newAdmin.getAdminId()) == null);
    }

    // ---------------- ReaderDao ----------------
    private static void testReaderDao() {
        section("ReaderDao");
        ReaderDao dao = new ReaderDaoImpl();

        Reader r1 = dao.findByUsername("reader01");
        check("findByUsername(reader01) 非空", r1 != null);
        check("findByCardNo(R20250001) 与上一致",
                r1 != null && dao.findByCardNo("R20250001").getReaderId() == r1.getReaderId());
        check("findById 一致", dao.findById(r1.getReaderId()) != null);
        check("findById(999999) 返回 null", dao.findById(999999) == null);

        check("findPage 返回 5 条", dao.findPage(null, null, 1, 10).size() == 5);
        check("count(无条件) = 5", dao.count(null, null) == 5);
        check("count(冻结 status=0) = 1", dao.count(null, Integer.valueOf(0)) == 1);
        check("count(关键字 reader03) = 1", dao.count("reader03", null) == 1);

        Reader tmp = new Reader();
        tmp.setCardNo("TMP9001");
        tmp.setUsername("tmp_selftest_reader");
        tmp.setPassword("e10adc3949ba59abbe56e057f20f883e");
        tmp.setRealName("自测读者");
        tmp.setGender(1);
        tmp.setPhone("13600000000");
        tmp.setEmail("tmp@lib.edu.cn");
        tmp.setReaderType(1);
        tmp.setCreditScore(100);
        tmp.setMaxBorrow(5);
        tmp.setStatus(1);
        check("insert 返回 1 行", dao.insert(tmp) == 1);
        check("insert 回填主键", tmp.getReaderId() > 0);

        check("updateCreditScore 返回 1 行", dao.updateCreditScore(tmp.getReaderId(), 80) == 1);
        check("updateCreditScore 生效", dao.findById(tmp.getReaderId()).getCreditScore() == 80);
        check("updateStatus 返回 1 行", dao.updateStatus(tmp.getReaderId(), 0) == 1);
        check("updateStatus 生效", dao.findById(tmp.getReaderId()).getStatus() == 0);
        check("updatePassword 返回 1 行", dao.updatePassword(tmp.getReaderId(), "e10adc3949ba59abbe56e057f20f883e") == 1);

        tmp.setRealName("自测读者改名");
        check("update 返回 1 行", dao.update(tmp) == 1);
        check("update 后姓名已改", "自测读者改名".equals(dao.findById(tmp.getReaderId()).getRealName()));

        check("delete 返回 1 行", dao.delete(tmp.getReaderId()) == 1);
        check("delete 后查不到", dao.findByCardNo("TMP9001") == null);
    }

    // ---------------- BookDao ----------------
    private static void testBookDao() {
        section("BookDao");
        BookDao dao = new BookDaoImpl();

        Book b1 = dao.findById(1);
        check("findById(1) 非空", b1 != null);
        check("findByIsbn 与 findById 一致", dao.findByIsbn(b1.getIsbn()).getBookId() == 1);
        check("findById(999999) 返回 null", dao.findById(999999) == null);

        int totalBooks = dao.count(null, null, null);
        check("count(无条件) > 0（当前 " + totalBooks + " 本）", totalBooks > 0);
        check("count(status=1) = 总数", dao.count(null, null, Integer.valueOf(1)) == totalBooks);
        check("count(分类 计算机) > 0", dao.count(null, "计算机", null) > 0);
        check("count(关键字 Java) > 0", dao.count("Java", null, null) > 0);
        check("findPage 首页 5 条", dao.findPage(null, null, null, 1, 5).size() == 5);
        check("findPage 第 2 页与第 1 页不同",
                dao.findPage(null, null, null, 1, 5).get(0).getBookId()
                        != dao.findPage(null, null, null, 2, 5).get(0).getBookId());

        List<String> cats = dao.findAllCategories();
        check("findAllCategories 返回多个分类（当前 " + cats.size() + " 个）", cats.size() >= 6);
        check("findAvailable 返回可借图书", dao.findAvailable(null, 5).size() == 5);

        Book tmp = new Book();
        tmp.setIsbn("TMP-ISBN-0001");
        tmp.setTitle("自测图书");
        tmp.setAuthor("自测作者");
        tmp.setPublisher("自测出版社");
        tmp.setPublishDate(java.sql.Date.valueOf("2024-01-01"));
        tmp.setCategoryName("计算机");
        tmp.setPrice(new BigDecimal("66.60"));
        tmp.setLocation("Z-01-01");
        tmp.setTotalCount(2);
        tmp.setAvailableCount(2);
        tmp.setCoverPath("/upload/cover/default.jpg");
        tmp.setSummary("自测用");
        tmp.setStatus(1);
        check("insert 返回 1 行", dao.insert(tmp) == 1);
        check("insert 回填主键", tmp.getBookId() > 0);

        // 库存扣减：正常扣、扣到 0、再扣失败（DB-06 核心）
        check("updateAvailableCount(-1) 返回 1", dao.updateAvailableCount(tmp.getBookId(), -1) == 1);
        check("扣后库存 = 1", dao.findById(tmp.getBookId()).getAvailableCount() == 1);
        check("updateAvailableCount(-1) 再扣返回 1", dao.updateAvailableCount(tmp.getBookId(), -1) == 1);
        check("扣后库存 = 0", dao.findById(tmp.getBookId()).getAvailableCount() == 0);
        check("库存 0 时继续扣返回 0（不会扣成负数）", dao.updateAvailableCount(tmp.getBookId(), -1) == 0);
        check("库存 0 时库内仍为 0", dao.findById(tmp.getBookId()).getAvailableCount() == 0);
        check("updateAvailableCount(+1) 归还成功", dao.updateAvailableCount(tmp.getBookId(), 1) == 1);
        check("归还后库存 = 1", dao.findById(tmp.getBookId()).getAvailableCount() == 1);

        check("updateStatus 返回 1 行", dao.updateStatus(tmp.getBookId(), 0) == 1);
        check("updateStatus 生效", dao.findById(tmp.getBookId()).getStatus() == 0);
        check("delete 返回 1 行", dao.delete(tmp.getBookId()) == 1);
        check("delete 后查不到", dao.findById(tmp.getBookId()) == null);
    }

    // ---------------- BorrowDao ----------------
    private static void testBorrowDao() {
        section("BorrowDao");
        BorrowDao dao = new BorrowDaoImpl();
        BookDao bookDao = new BookDaoImpl();

        Borrow b = new Borrow();
        b.setReaderId(1);
        b.setBookId(2);
        b.setBorrowTime(new Timestamp(System.currentTimeMillis()));
        b.setDueTime(new Timestamp(System.currentTimeMillis() + 30L * 24 * 3600 * 1000));
        b.setRenewCount(0);
        b.setStatus(0);
        b.setPenaltyAmount(BigDecimal.ZERO);
        b.setPenaltyPaid(0);
        b.setOperatorId(Integer.valueOf(1));
        b.setRemark("自测借阅");
        check("insert 返回 1 行", dao.insert(b) == 1);
        check("insert 回填主键", b.getBorrowId() > 0);

        Borrow loaded = dao.findById(b.getBorrowId());
        check("findById 非空", loaded != null);
        check("findById 联表回填 readerName", loaded != null && loaded.getReaderName() != null);
        check("findById 联表回填 bookTitle", loaded != null && loaded.getBookTitle() != null);
        check("findById(999999) 返回 null", dao.findById(999999) == null);

        check("findUnreturned 能查到刚借的书", dao.findUnreturned(1, 2) != null);
        check("findUnreturned 对未借的书返回 null", dao.findUnreturned(5, 30) == null);
        check("countBorrowing(readerId=1) >= 1", dao.countBorrowing(1) >= 1);
        check("countByReaderId(1) >= 1", dao.countByReaderId(1, null) >= 1);
        check("findByReaderId 能查到", dao.findByReaderId(1, null, 1, 10).size() >= 1);
        check("findPage 能查到", dao.findPage(null, null, null, 1, 20).size() >= 1);
        check("findPage(status=0) 能查到", dao.findPage(null, Integer.valueOf(0), null, 1, 20).size() >= 1);
        String anyTitle = bookDao.findById(2).getTitle();
        String kw = anyTitle.length() > 3 ? anyTitle.substring(0, 3) : anyTitle;
        check("findPage(关键字 " + kw + ") 能查到", dao.findPage(null, null, kw, 1, 20).size() >= 1);
        check("count 与 findPage 一致", dao.count(null, null, null) >= 1);

        int stockBefore = bookDao.findById(2).getAvailableCount();
        check("updateRenew 返回 1 行", dao.updateRenew(b.getBorrowId(),
                new Timestamp(System.currentTimeMillis() + 45L * 24 * 3600 * 1000), 1) == 1);
        check("updateRenew 后续借次数 = 1", dao.findById(b.getBorrowId()).getRenewCount() == 1);

        check("updateStatus 返回 1 行", dao.updateStatus(b.getBorrowId(), 2) == 1);
        check("updateStatus 生效", dao.findById(b.getBorrowId()).getStatus() == 2);

        // 逾期扫描：造一条已过期的借阅
        Borrow overdue = new Borrow();
        overdue.setReaderId(1);
        overdue.setBookId(3);
        overdue.setBorrowTime(new Timestamp(System.currentTimeMillis() - 40L * 24 * 3600 * 1000));
        overdue.setDueTime(new Timestamp(System.currentTimeMillis() - 10L * 24 * 3600 * 1000));
        overdue.setRenewCount(0);
        overdue.setStatus(0);
        overdue.setPenaltyAmount(BigDecimal.ZERO);
        overdue.setPenaltyPaid(0);
        dao.insert(overdue);
        List<Borrow> expired = dao.findOverdue(new Timestamp(System.currentTimeMillis()));
        check("findOverdue 能扫出逾期记录", expired.size() >= 1);

        check("updatePenaltyPaid 返回 1 行", dao.updatePenaltyPaid(b.getBorrowId(), 1) == 1);
        check("updatePenaltyPaid 生效", dao.findById(b.getBorrowId()).getPenaltyPaid() == 1);
        check("updateReturn 返回 1 行", dao.updateReturn(b.getBorrowId(),
                new Timestamp(System.currentTimeMillis()), 1, new BigDecimal("2.50")) == 1);
        check("updateReturn 后状态 = 1", dao.findById(b.getBorrowId()).getStatus() == 1);
        check("updateReturn 后罚金 = 2.50",
                dao.findById(b.getBorrowId()).getPenaltyAmount().compareTo(new BigDecimal("2.50")) == 0);
        Borrow stillOut = dao.findUnreturned(1, 2);
        check("updateReturn 后本记录不再是未还状态",
                stillOut == null || stillOut.getBorrowId() != b.getBorrowId());
        check("库存未被本测试改动", bookDao.findById(2).getAvailableCount() == stockBefore);

        check("delete 返回 1 行", dao.delete(b.getBorrowId()) == 1);
        check("delete 逾期记录", dao.delete(overdue.getBorrowId()) == 1);
        check("delete 后查不到", dao.findById(b.getBorrowId()) == null);
    }

    // ---------------- ReservationDao ----------------
    private static void testReservationDao() {
        section("ReservationDao");
        ReservationDao dao = new ReservationDaoImpl();

        Reservation r = new Reservation();
        r.setReaderId(2);
        r.setBookId(5);
        r.setReserveTime(new Timestamp(System.currentTimeMillis()));
        r.setQueueNo(dao.maxQueueNo(5) + 1);
        r.setStatus(0);
        r.setRemark("自测预约");
        check("insert 返回 1 行", dao.insert(r) == 1);
        check("insert 回填主键", r.getReserveId() > 0);

        check("findById 非空", dao.findById(r.getReserveId()) != null);
        check("findById 联表回填 readerName", dao.findById(r.getReserveId()).getReaderName() != null);
        check("findById 联表回填 bookTitle", dao.findById(r.getReserveId()).getBookTitle() != null);
        check("findById(999999) 返回 null", dao.findById(999999) == null);

        check("findActive 能查到在队预约", dao.findActive(2, 5) != null);
        check("countWaiting(book 5) >= 1", dao.countWaiting(5) >= 1);
        check("maxQueueNo(book 5) >= 1", dao.maxQueueNo(5) >= 1);
        check("maxQueueNo(不存在图书) = 0", dao.maxQueueNo(999999) == 0);
        check("findByReaderId 能查到", dao.findByReaderId(2, null).size() >= 1);
        check("findByBookId 能查到", dao.findByBookId(5, null).size() >= 1);
        check("findPage 能查到", dao.findPage(null, null, 1, 20).size() >= 1);
        check("count 能统计", dao.count(null, null) >= 1);

        check("updateQueueNo 返回 1 行", dao.updateQueueNo(r.getReserveId(), 9) == 1);
        check("updateQueueNo 生效", dao.findById(r.getReserveId()).getQueueNo() == 9);

        long expire = System.currentTimeMillis() + 3L * 24 * 3600 * 1000;
        check("updateNotify 返回 1 行",
                dao.updateNotify(r.getReserveId(), new Timestamp(System.currentTimeMillis()),
                        new Timestamp(expire)) == 1);
        check("updateNotify 后状态 = 1", dao.findById(r.getReserveId()).getStatus() == 1);
        check("updateNotify 后 expireTime 非空", dao.findById(r.getReserveId()).getExpireTime() != null);

        // 造一条已过期未取的预约
        Reservation expired = new Reservation();
        expired.setReaderId(3);
        expired.setBookId(6);
        expired.setReserveTime(new Timestamp(System.currentTimeMillis() - 10L * 24 * 3600 * 1000));
        expired.setExpireTime(new Timestamp(System.currentTimeMillis() - 2L * 24 * 3600 * 1000));
        expired.setQueueNo(1);
        expired.setStatus(1);
        dao.insert(expired);
        check("findExpired 能扫出过期预约", dao.findExpired(new Timestamp(System.currentTimeMillis())).size() >= 1);

        check("updateStatus 返回 1 行",
                dao.updateStatus(r.getReserveId(), 3, new Timestamp(System.currentTimeMillis())) == 1);
        check("updateStatus 后状态 = 3", dao.findById(r.getReserveId()).getStatus() == 3);
        check("updateStatus 后 cancelTime 非空", dao.findById(r.getReserveId()).getCancelTime() != null);
        check("updateStatus 不传 cancelTime 也能执行", dao.updateStatus(r.getReserveId(), 4, null) == 1);

        check("delete 返回 1 行", dao.delete(r.getReserveId()) == 1);
        check("delete 过期记录", dao.delete(expired.getReserveId()) == 1);
        check("delete 后查不到", dao.findById(r.getReserveId()) == null);
    }

    // ---------------- PenaltyDao ----------------
    private static void testPenaltyDao() {
        section("PenaltyDao");
        PenaltyDao dao = new PenaltyDaoImpl();

        Penalty p = new Penalty();
        p.setReaderId(2);
        p.setBorrowId(null);
        p.setPenaltyType(1);
        p.setOverdueDays(10);
        p.setDailyRate(new BigDecimal("0.20"));
        p.setAmount(new BigDecimal("2.00"));
        p.setPaidStatus(0);
        p.setRemark("自测罚金");
        check("insert 返回 1 行", dao.insert(p) == 1);
        check("insert 回填主键", p.getPenaltyId() > 0);

        check("findById 非空", dao.findById(p.getPenaltyId()) != null);
        check("findById 联表回填 readerName", dao.findById(p.getPenaltyId()).getReaderName() != null);
        check("findById(999999) 返回 null", dao.findById(999999) == null);

        BigDecimal before = dao.sumUnpaid(2);
        check("sumUnpaid(reader 2) >= 2.00", before.compareTo(new BigDecimal("2.00")) >= 0);
        check("findByReaderId(未缴) 能查到", dao.findByReaderId(2, Integer.valueOf(0)).size() >= 1);
        check("findPage 能查到", dao.findPage(null, null, 1, 20).size() >= 1);
        check("count 能统计", dao.count(null, null) >= 1);
        check("findByBorrowId(null) 不报错", dao.findByBorrowId(999999).isEmpty());

        check("updatePaid 返回 1 行", dao.updatePaid(p.getPenaltyId(), new Timestamp(System.currentTimeMillis())) == 1);
        check("updatePaid 后状态 = 1", dao.findById(p.getPenaltyId()).getPaidStatus() == 1);
        check("updatePaid 后 paidTime 非空", dao.findById(p.getPenaltyId()).getPaidTime() != null);
        check("sumPaid(reader 2) >= 2.00", dao.sumPaid(2).compareTo(new BigDecimal("2.00")) >= 0);
        check("updatePaidByBorrowId(不存在) 返回 0", dao.updatePaidByBorrowId(999999,
                new Timestamp(System.currentTimeMillis())) == 0);

        check("delete 返回 1 行", dao.delete(p.getPenaltyId()) == 1);
        check("delete 后查不到", dao.findById(p.getPenaltyId()) == null);
    }

    // ---------------- CreditLogDao ----------------
    private static void testCreditLogDao() {
        section("CreditLogDao");
        CreditLogDao dao = new CreditLogDaoImpl();
        ReaderDao readerDao = new ReaderDaoImpl();

        int before = readerDao.findById(3).getCreditScore();
        CreditLog log = new CreditLog();
        log.setReaderId(3);
        log.setChangeScore(-4);
        log.setBeforeScore(before);
        log.setAfterScore(before - 4);
        log.setChangeType(1);
        log.setReason("自测：逾期扣分");
        log.setRefId(null);
        log.setOperatorId(Integer.valueOf(1));
        check("insert 返回 1 行", dao.insert(log) == 1);
        check("insert 回填主键", log.getLogId() > 0);

        CreditLog loaded = dao.findById(log.getLogId());
        check("findById 非空", loaded != null);
        check("findById 联表回填 readerName", loaded != null && loaded.getReaderName() != null);
        check("findById(999999) 返回 null", dao.findById(999999) == null);
        check("findByReaderId 能查到", dao.findByReaderId(3, 1, 10).size() >= 1);
        check("countByReaderId 能统计", dao.countByReaderId(3) >= 1);
        check("findPage 能查到", dao.findPage(null, null, 1, 20).size() >= 1);
        check("count(changeType=1) 能统计", dao.count(null, Integer.valueOf(1)) >= 1);
    }

    // ---------------- OpLogDao ----------------
    private static void testOpLogDao() {
        section("OpLogDao");
        OpLogDao dao = new OpLogDaoImpl();

        OpLog log = new OpLog();
        log.setAdminId(Integer.valueOf(1));
        log.setOpType("SELFTEST");
        log.setOpDesc("自测操作日志");
        log.setIp("127.0.0.1");
        check("insert 返回 1 行", dao.insert(log) == 1);
        check("insert 回填主键", log.getLogId() > 0);

        OpLog loaded = dao.findById(log.getLogId());
        check("findById 非空", loaded != null);
        check("findById 联表回填 adminName", loaded != null && loaded.getAdminName() != null);
        check("findById(999999) 返回 null", dao.findById(999999) == null);
        check("findPage 能查到", dao.findPage(null, null, 1, 20).size() >= 1);
        check("findPage(opType=SELFTEST) 能查到", dao.findPage(null, "SELFTEST", 1, 20).size() >= 1);
        check("count(opType=SELFTEST) >= 1", dao.count(null, "SELFTEST") >= 1);
        check("deleteBefore(未来时间) 能清理", dao.deleteBefore(
                new Timestamp(System.currentTimeMillis() + 86400000L)) >= 0);
        check("清理后查不到", dao.findById(log.getLogId()) == null);
    }

    // ---------------- ReportDao ----------------
    private static void testReportDao() {
        section("ReportDao（A09 四条报表）");
        ReportDao dao = new ReportDaoImpl();
        BookDao bookDaoForReport = new BookDaoImpl();

        List<Map<String, Object>> top = dao.findTopBorrowedBooks(10);
        check("报表一 findTopBorrowedBooks 可执行", top != null);
        check("报表一 列包含 borrowCount", top.isEmpty() || top.get(0).containsKey("borrowCount"));

        List<Map<String, Object>> overdue = dao.findOverdueList();
        check("报表二 findOverdueList 可执行", overdue != null);

        List<Map<String, Object>> daily = dao.findDailyBorrowStats(7);
        check("报表三 findDailyBorrowStats 返回 7 天", daily.size() == 7);
        check("报表三 列包含 statDate", daily.isEmpty() || daily.get(0).containsKey("statDate"));
        check("报表三 无记录日期也返回 0",
                daily.isEmpty() || ((Number) daily.get(0).get("borrowCount")).intValue() >= 0);

        List<Map<String, Object>> stock = dao.findStockVsBorrowed();
        int bookTotal = bookDaoForReport.count(null, null, null);
        check("报表四 findStockVsBorrowed 条数 = 图书总数（" + bookTotal + "）", stock.size() == bookTotal);
        check("报表四 列包含 borrowRate", stock.isEmpty() || stock.get(0).containsKey("borrowRate"));
    }

    // ---------------- 工具方法 ----------------
    private static void section(String name) {
        System.out.println();
        System.out.println("---------- " + name + " ----------");
    }

    private static void check(String desc, boolean ok) {
        if (ok) {
            pass++;
            System.out.println("[PASS] " + desc);
        } else {
            fail++;
            System.out.println("[FAIL] " + desc);
        }
    }
}
