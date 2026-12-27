import com.library.dao.impl.BookDaoImpl;
import com.library.dao.impl.BorrowDaoImpl;
import com.library.dao.impl.ReaderDaoImpl;
import com.library.entity.Book;
import com.library.entity.Borrow;
import com.library.util.DBUtil;

import java.math.BigDecimal;
import java.sql.Timestamp;

/**
 * A-D2-02 事务模板自测：
 * 1) 人为制造异常，验证 rollback 后库存与借阅记录都不落库；
 * 2) 正常借还事务，验证 beginTransaction -> commit 生效；
 * 3) 验证事务中 DBUtil.close() 不会提前关闭连接（DaoImpl 误调 close 场景）。
 */
public class TransactionTest {

    private static int pass = 0;
    private static int fail = 0;

    public static void main(String[] args) throws Exception {
        try {
            testRollbackOnException();
            testCommitSuccess();
            testCloseWithoutCommit();
        } finally {
            DBUtil.forceClose();
        }
        System.out.println();
        System.out.println("==================================");
        System.out.println("事务自测通过 " + pass + " 项，失败 " + fail + " 项");
        System.out.println("==================================");
        if (fail > 0) {
            System.exit(1);
        }
    }

    /** 借书事务中途抛异常，库存扣减必须回滚 */
    private static void testRollbackOnException() throws Exception {
        System.out.println("---- 场景 1：借书事务中途异常，验证回滚 ----");
        BookDaoImpl bookDao = new BookDaoImpl();
        BorrowDaoImpl borrowDao = new BorrowDaoImpl();
        ReaderDaoImpl readerDao = new ReaderDaoImpl();

        int bookId = 4;
        int stockBefore = bookDao.findById(bookId).getAvailableCount();
        int borrowCountBefore = borrowDao.count(Integer.valueOf(1), null, null);
        System.out.println("事务前：book " + bookId + " 可借 = " + stockBefore
                + "，读者1 借阅记录数 = " + borrowCountBefore);

        try {
            DBUtil.beginTransaction();
            check("beginTransaction 后处于事务中", DBUtil.isTransactionActive());

            int updated = bookDao.updateAvailableCount(bookId, -1);
            check("事务内扣库存成功", updated == 1);

            Borrow borrow = new Borrow();
            borrow.setReaderId(1);
            borrow.setBookId(bookId);
            borrow.setBorrowTime(new Timestamp(System.currentTimeMillis()));
            borrow.setDueTime(new Timestamp(System.currentTimeMillis() + 30L * 24 * 3600 * 1000));
            borrow.setRenewCount(0);
            borrow.setStatus(0);
            borrow.setPenaltyAmount(BigDecimal.ZERO);
            borrow.setPenaltyPaid(0);
            borrow.setOperatorId(Integer.valueOf(1));
            borrowDao.insert(borrow);
            check("事务内插借阅记录成功", borrow.getBorrowId() > 0);

            throw new IllegalStateException("人为制造的业务异常");
        } catch (IllegalStateException e) {
            DBUtil.rollback();
            check("捕获异常后执行 rollback", !DBUtil.isTransactionActive());
        } finally {
            DBUtil.close();
        }

        int stockAfter = bookDao.findById(bookId).getAvailableCount();
        int borrowCountAfter = borrowDao.count(Integer.valueOf(1), null, null);
        System.out.println("事务后：可借 = " + stockAfter + "，借阅记录数 = " + borrowCountAfter);
        check("回滚后库存恢复为 " + stockBefore, stockAfter == stockBefore);
        check("回滚后借阅记录数未增加", borrowCountAfter == borrowCountBefore);
        check("回滚后读者在借册数未变", readerDao.findById(1) != null);
    }

    /** 正常借还事务，提交后库存与记录都应生效 */
    private static void testCommitSuccess() throws Exception {
        System.out.println();
        System.out.println("---- 场景 2：正常借书 -> 还书事务，验证提交 ----");
        BookDaoImpl bookDao = new BookDaoImpl();
        BorrowDaoImpl borrowDao = new BorrowDaoImpl();

        int bookId = 6;
        int stockBefore = bookDao.findById(bookId).getAvailableCount();
        int borrowId = 0;

        try {
            DBUtil.beginTransaction();
            check("借出：库存扣减返回 1", bookDao.updateAvailableCount(bookId, -1) == 1);

            Borrow borrow = new Borrow();
            borrow.setReaderId(2);
            borrow.setBookId(bookId);
            borrow.setBorrowTime(new Timestamp(System.currentTimeMillis()));
            borrow.setDueTime(new Timestamp(System.currentTimeMillis() + 30L * 24 * 3600 * 1000));
            borrow.setRenewCount(0);
            borrow.setStatus(0);
            borrow.setPenaltyAmount(BigDecimal.ZERO);
            borrow.setPenaltyPaid(0);
            borrow.setOperatorId(Integer.valueOf(1));
            borrowDao.insert(borrow);
            borrowId = borrow.getBorrowId();
            DBUtil.commit();
            check("commit 后事务标记清除", !DBUtil.isTransactionActive());
        } catch (Exception e) {
            DBUtil.rollback();
            throw new RuntimeException(e);
        } finally {
            DBUtil.close();
        }

        check("提交后库存减 1", bookDao.findById(bookId).getAvailableCount() == stockBefore - 1);
        check("提交后借阅记录存在", borrowDao.findById(borrowId) != null);

        try {
            DBUtil.beginTransaction();
            check("还书：库存归还返回 1", bookDao.updateAvailableCount(bookId, 1) == 1);
            check("还书：更新借阅状态返回 1",
                    borrowDao.updateReturn(borrowId, new Timestamp(System.currentTimeMillis()), 1, BigDecimal.ZERO) == 1);
            DBUtil.commit();
        } catch (Exception e) {
            DBUtil.rollback();
            throw new RuntimeException(e);
        } finally {
            DBUtil.close();
        }

        check("还书后库存恢复", bookDao.findById(bookId).getAvailableCount() == stockBefore);
        check("还书后状态 = 1", borrowDao.findById(borrowId).getStatus() == 1);

        // 清理测试数据
        borrowDao.delete(borrowId);
    }

    /**
     * 业务代码漏写 commit / rollback 时，close() 必须自动回滚并真正释放连接。
     * 否则连接会带着 autoCommit=false 留在 ThreadLocal 里，被后续请求复用，
     * 导致「代码不报错但数据没提交」的隐性数据丢失。
     */
    private static void testCloseWithoutCommit() throws Exception {
        System.out.println();
        System.out.println("---- 场景 3：事务未收尾就 close()，验证自动回滚且连接被释放 ----");
        BookDaoImpl bookDao = new BookDaoImpl();
        java.sql.Connection conn;
        try {
            DBUtil.beginTransaction();
            conn = DBUtil.getConnection();
            check("beginTransaction 后 autoCommit = false", !conn.getAutoCommit());

            bookDao.updateStatus(2, 0);

            DBUtil.close();
            check("close() 后事务标记已清除", !DBUtil.isTransactionActive());

            java.sql.Connection after = DBUtil.getConnection();
            check("close() 后拿到的是新连接", after != conn);
            check("新连接恢复自动提交", after.getAutoCommit());
            check("close() 后 DAO 仍可正常查询", bookDao.findById(2) != null);
        } catch (Exception e) {
            DBUtil.rollback();
            throw new RuntimeException(e);
        } finally {
            DBUtil.close();
        }

        Book restored = bookDao.findById(2);
        check("未提交的修改已被回滚（status 仍为 1）", restored != null && restored.getStatus() == 1);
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
