import com.library.dao.impl.BookDaoImpl;
import com.library.dao.impl.BorrowDaoImpl;
import com.library.entity.Borrow;
import com.library.util.DBUtil;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * A-D3-02 并发扣减自测：50 个线程同时对同一本书执行借书事务。
 * 期望：成功借出数 = 初始可借数；最终库存 = 0 且不为负；借阅记录数 = 成功数。
 */
public class ConcurrencyTest {

    private static final int THREADS = 50;

    public static void main(String[] args) throws Exception {
        BookDaoImpl bookDao = new BookDaoImpl();
        BorrowDaoImpl borrowDao = new BorrowDaoImpl();

        // 准备一本可借 3 册的测试书
        int bookId = 7;
        int stock = bookDao.findById(bookId).getAvailableCount();
        System.out.println("测试图书 book_id = " + bookId + "，初始可借 = " + stock);
        if (stock < 1) {
            System.out.println("该书无库存，改用 book_id = 4");
            bookId = 4;
            stock = bookDao.findById(bookId).getAvailableCount();
            System.out.println("测试图书 book_id = " + bookId + "，初始可借 = " + stock);
        }

        final int targetBook = bookId;
        final int expectSuccess = stock;
        final AtomicInteger success = new AtomicInteger(0);
        final AtomicInteger rejected = new AtomicInteger(0);
        final AtomicInteger error = new AtomicInteger(0);
        final CountDownLatch ready = new CountDownLatch(THREADS);
        final CountDownLatch start = new CountDownLatch(1);
        final CountDownLatch done = new CountDownLatch(THREADS);

        for (int i = 0; i < THREADS; i++) {
            final int index = i;
            Thread t = new Thread(new Runnable() {
                @Override
                public void run() {
                    ready.countDown();
                    try {
                        start.await();
                        try {
                            DBUtil.beginTransaction();
                            int updated = new BookDaoImpl().updateAvailableCount(targetBook, -1);
                            if (updated == 0) {
                                DBUtil.rollback();
                                rejected.incrementAndGet();
                            } else {
                                Borrow borrow = new Borrow();
                                borrow.setReaderId(1 + (index % 5));
                                borrow.setBookId(targetBook);
                                borrow.setBorrowTime(new Timestamp(System.currentTimeMillis()));
                                borrow.setDueTime(new Timestamp(System.currentTimeMillis() + 30L * 24 * 3600 * 1000));
                                borrow.setRenewCount(0);
                                borrow.setStatus(0);
                                borrow.setPenaltyAmount(BigDecimal.ZERO);
                                borrow.setPenaltyPaid(0);
                                new BorrowDaoImpl().insert(borrow);
                                DBUtil.commit();
                                success.incrementAndGet();
                            }
                        } catch (Exception e) {
                            DBUtil.rollback();
                            error.incrementAndGet();
                        } finally {
                            DBUtil.close();
                        }
                    } catch (InterruptedException ignore) {
                        Thread.currentThread().interrupt();
                    } finally {
                        done.countDown();
                    }
                }
            }, "borrow-" + i);
            t.start();
        }

        ready.await();
        long begin = System.currentTimeMillis();
        start.countDown();
        done.await();
        long cost = System.currentTimeMillis() - begin;

        int finalStock = bookDao.findById(targetBook).getAvailableCount();
        int borrowRecords = borrowDao.count(null, null, null);

        System.out.println();
        System.out.println("并发 " + THREADS + " 次借同一本书，耗时 " + cost + " ms");
        System.out.println("初始可借     : " + stock);
        System.out.println("借出成功     : " + success.get());
        System.out.println("库存不足被拒 : " + rejected.get());
        System.out.println("异常         : " + error.get());
        System.out.println("最终可借库存 : " + finalStock);
        System.out.println("借阅记录总数 : " + borrowRecords);
        System.out.println();

        int fail = 0;
        fail += check("成功数 = 初始库存（无超借）", success.get() == expectSuccess);
        fail += check("被拒数 = 50 - 初始库存", rejected.get() == THREADS - expectSuccess);
        fail += check("无异常", error.get() == 0);
        fail += check("最终库存 = 0", finalStock == 0);
        fail += check("最终库存不为负数", finalStock >= 0);
        fail += check("成功数 + 被拒数 = 50", success.get() + rejected.get() == THREADS);

        // 清理本次测试产生的借阅记录并恢复库存，保持基线数据
        java.util.List<Borrow> list = borrowDao.findPage(null, null, null, 1, 200);
        int removed = 0;
        for (Borrow b : list) {
            if (b.getBookId() == targetBook) {
                borrowDao.delete(b.getBorrowId());
                removed++;
            }
        }
        bookDao.updateAvailableCount(targetBook, expectSuccess);
        System.out.println();
        System.out.println("已清理 " + removed + " 条测试借阅记录，库存恢复为 "
                + bookDao.findById(targetBook).getAvailableCount());

        System.out.println();
        System.out.println("==================================");
        System.out.println("并发自测失败 " + fail + " 项");
        System.out.println("==================================");
        if (fail > 0) {
            System.exit(1);
        }
    }

    private static int check(String desc, boolean ok) {
        System.out.println((ok ? "[PASS] " : "[FAIL] ") + desc);
        return ok ? 0 : 1;
    }
}
