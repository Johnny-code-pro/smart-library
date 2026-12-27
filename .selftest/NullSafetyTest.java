import com.library.dao.impl.*;
import com.library.entity.*;
import com.library.util.DBUtil;
import com.library.util.FileUploadUtil;

import java.math.BigDecimal;
import java.util.List;

/**
 * A-D4-03 P0 缺陷兜底自测：空指针、非法参数、可选字段为 null 的集中排查。
 */
public class NullSafetyTest {

    private static int pass = 0;
    private static int fail = 0;

    public static void main(String[] args) {
        try {
            testQueryReturnsNull();
            testNullConditions();
            testNullOptionalFields();
            testIllegalPageParams();
            testUploadUtil();
        } catch (Throwable t) {
            t.printStackTrace();
            fail++;
        } finally {
            DBUtil.forceClose();
        }
        System.out.println();
        System.out.println("==================================");
        System.out.println("空指针/边界自测通过 " + pass + " 项，失败 " + fail + " 项");
        System.out.println("==================================");
        if (fail > 0) {
            System.exit(1);
        }
    }

    private static void testQueryReturnsNull() {
        System.out.println("---- 场景 1：查不到时返回 null，不抛异常 ----");
        AdminDaoImpl adminDao = new AdminDaoImpl();
        ReaderDaoImpl readerDao = new ReaderDaoImpl();
        BookDaoImpl bookDao = new BookDaoImpl();
        BorrowDaoImpl borrowDao = new BorrowDaoImpl();
        ReservationDaoImpl reserveDao = new ReservationDaoImpl();
        PenaltyDaoImpl penaltyDao = new PenaltyDaoImpl();
        CreditLogDaoImpl creditDao = new CreditLogDaoImpl();
        OpLogDaoImpl opLogDao = new OpLogDaoImpl();

        check("AdminDao.findById(不存在) = null", adminDao.findById(999999) == null);
        check("ReaderDao.findById(不存在) = null", readerDao.findById(999999) == null);
        check("BookDao.findById(不存在) = null", bookDao.findById(999999) == null);
        check("BorrowDao.findById(不存在) = null", borrowDao.findById(999999) == null);
        check("ReservationDao.findById(不存在) = null", reserveDao.findById(999999) == null);
        check("PenaltyDao.findById(不存在) = null", penaltyDao.findById(999999) == null);
        check("CreditLogDao.findById(不存在) = null", creditDao.findById(999999) == null);
        check("OpLogDao.findById(不存在) = null", opLogDao.findById(999999) == null);
        check("BookDao.findByIsbn(null) 不抛 NPE", bookDao.findByIsbn(null) == null);
        check("ReaderDao.findByUsername(null) 不抛 NPE", readerDao.findByUsername(null) == null);
    }

    private static void testNullConditions() {
        System.out.println();
        System.out.println("---- 场景 2：条件参数全为 null（后台无筛选查询）----");
        AdminDaoImpl adminDao = new AdminDaoImpl();
        ReaderDaoImpl readerDao = new ReaderDaoImpl();
        BookDaoImpl bookDao = new BookDaoImpl();
        BorrowDaoImpl borrowDao = new BorrowDaoImpl();
        ReservationDaoImpl reserveDao = new ReservationDaoImpl();
        PenaltyDaoImpl penaltyDao = new PenaltyDaoImpl();
        CreditLogDaoImpl creditDao = new CreditLogDaoImpl();
        OpLogDaoImpl opLogDao = new OpLogDaoImpl();

        check("AdminDao.findPage(全 null) = 2", adminDao.findPage(null, null, null, 1, 10).size() == 2);
        check("ReaderDao.findPage(全 null) = 5", readerDao.findPage(null, null, 1, 10).size() == 5);
        int bookTotal = bookDao.count(null, null, null);
        check("BookDao.findPage(全 null) 返回全部（" + bookTotal + " 本）",
                bookDao.findPage(null, null, null, 1, bookTotal + 10).size() == bookTotal);
        check("BorrowDao.findPage(全 null) 不抛异常", borrowDao.findPage(null, null, null, 1, 10) != null);
        check("ReservationDao.findPage(全 null) 不抛异常", reserveDao.findPage(null, null, 1, 10) != null);
        check("PenaltyDao.findPage(全 null) 不抛异常", penaltyDao.findPage(null, null, 1, 10) != null);
        check("CreditLogDao.findPage(全 null) 不抛异常", creditDao.findPage(null, null, 1, 10) != null);
        check("OpLogDao.findPage(全 null) 不抛异常", opLogDao.findPage(null, null, 1, 10) != null);
        check("BookDao.count(全 null) > 0", bookDao.count(null, null, null) > 0);
        check("BookDao.findAllCategories 不含空分类", !bookDao.findAllCategories().contains(""));
        check("BookDao.findAvailable(null, 0) 走默认条数", bookDao.findAvailable(null, 0).size() > 0);
    }

    private static void testNullOptionalFields() {
        System.out.println();
        System.out.println("---- 场景 3：可选字段全为 null 时插入不报错 ----");
        BookDaoImpl bookDao = new BookDaoImpl();
        Book book = new Book();
        book.setIsbn("NULL-CHECK-001");
        book.setTitle("null 字段测试");
        book.setPrice(BigDecimal.ZERO);
        book.setTotalCount(1);
        book.setAvailableCount(1);
        book.setStatus(1);
        // author / publisher / publishDate / categoryName / location / coverPath / summary 全部留 null
        int rows = 0;
        try {
            rows = bookDao.insert(book);
            check("Book 可选字段全 null 能插入", rows == 1);
            Book loaded = bookDao.findById(book.getBookId());
            check("seller 为 null 的字段回填为空串", loaded != null && "".equals(loaded.getAuthor()));
            check("publishDate 为 null 时正确读出 null", loaded != null && loaded.getPublishDate() == null);
            check("coverPath 为 null 时落默认值",
                    loaded != null && "/upload/cover/default.jpg".equals(loaded.getCoverPath()));
        } catch (RuntimeException e) {
            check("Book 可选字段全 null 能插入（异常：" + e.getMessage() + "）", false);
        } finally {
            if (book.getBookId() > 0) {
                bookDao.delete(book.getBookId());
            }
        }

        BorrowDaoImpl borrowDao = new BorrowDaoImpl();
        Borrow borrow = new Borrow();
        borrow.setReaderId(1);
        borrow.setBookId(1);
        borrow.setBorrowTime(new java.sql.Timestamp(System.currentTimeMillis()));
        borrow.setDueTime(new java.sql.Timestamp(System.currentTimeMillis() + 86400000L));
        borrow.setStatus(0);
        // penaltyAmount / operatorId / remark / returnTime 为 null
        try {
            borrowDao.insert(borrow);
            Borrow loaded = borrowDao.findById(borrow.getBorrowId());
            check("Borrow 可选字段 null 能插入", borrow.getBorrowId() > 0);
            check("operatorId 为 null 时读出 null", loaded != null && loaded.getOperatorId() == null);
            check("penaltyAmount 为 null 时落 0.00",
                    loaded != null && loaded.getPenaltyAmount().compareTo(BigDecimal.ZERO) == 0);
        } catch (RuntimeException e) {
            check("Borrow 可选字段 null 能插入（异常：" + e.getMessage() + "）", false);
        } finally {
            if (borrow.getBorrowId() > 0) {
                borrowDao.delete(borrow.getBorrowId());
            }
        }

        PenaltyDaoImpl penaltyDao = new PenaltyDaoImpl();
        Penalty penalty = new Penalty();
        penalty.setReaderId(1);
        penalty.setPenaltyType(2);
        penalty.setPaidStatus(0);
        // borrowId / dailyRate / amount / paidTime / remark 为 null
        try {
            penaltyDao.insert(penalty);
            Penalty loaded = penaltyDao.findById(penalty.getPenaltyId());
            check("Penalty 可选字段 null 能插入", penalty.getPenaltyId() > 0);
            check("borrowId 为 null 时读出 null", loaded != null && loaded.getBorrowId() == null);
            check("amount 为 null 时落 0.00",
                    loaded != null && loaded.getAmount().compareTo(BigDecimal.ZERO) == 0);
        } catch (RuntimeException e) {
            check("Penalty 可选字段 null 能插入（异常：" + e.getMessage() + "）", false);
        } finally {
            if (penalty.getPenaltyId() > 0) {
                penaltyDao.delete(penalty.getPenaltyId());
            }
        }

        OpLogDaoImpl opLogDao = new OpLogDaoImpl();
        OpLog opLog = new OpLog();
        opLog.setOpType("NULL_CHECK");
        // adminId / opDesc / ip 为 null
        try {
            opLogDao.insert(opLog);
            OpLog loaded = opLogDao.findById(opLog.getLogId());
            check("OpLog 可选字段 null 能插入", opLog.getLogId() > 0);
            check("adminId 为 null 时读出 null", loaded != null && loaded.getAdminId() == null);
        } catch (RuntimeException e) {
            check("OpLog 可选字段 null 能插入（异常：" + e.getMessage() + "）", false);
        } finally {
            opLogDao.deleteBefore(new java.sql.Timestamp(System.currentTimeMillis() + 86400000L));
        }
    }

    private static void testIllegalPageParams() {
        System.out.println();
        System.out.println("---- 场景 4：非法分页参数（0 / 负数）自动兜底 ----");
        BookDaoImpl bookDao = new BookDaoImpl();
        check("pageNo=0 兜底为第 1 页", bookDao.findPage(null, null, null, 0, 5).size() == 5);
        check("pageNo=-1 兜底为第 1 页", bookDao.findPage(null, null, null, -1, 5).size() == 5);
        check("pageSize=0 兜底为 10", bookDao.findPage(null, null, null, 1, 0).size() == 10);
        check("pageSize=-5 兜底为 10", bookDao.findPage(null, null, null, 1, -5).size() == 10);
        check("pageNo 超出总页数返回空列表", bookDao.findPage(null, null, null, 999, 10).isEmpty());
    }

    private static void testUploadUtil() {
        System.out.println();
        System.out.println("---- 场景 5：上传工具边界（非 multipart 请求）----");
        try {
            FileUploadUtil.saveCover(null, "C:/tmp");
            check("null 请求抛 UploadException 而非 NPE", false);
        } catch (FileUploadUtil.UploadException e) {
            check("null 请求抛 UploadException 而非 NPE", true);
        } catch (Throwable t) {
            check("null 请求应抛 UploadException，实际抛 " + t.getClass().getSimpleName(), false);
        }
        check("MAX_SIZE 常量为 2MB", FileUploadUtil.MAX_SIZE == 2L * 1024 * 1024);
        check("封面目录常量为 upload/cover", "upload/cover".equals(FileUploadUtil.COVER_SUB_DIR));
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
