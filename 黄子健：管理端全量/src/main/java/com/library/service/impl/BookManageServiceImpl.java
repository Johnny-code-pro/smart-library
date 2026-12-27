package com.library.service.impl;

import com.library.dao.BookDao;
import com.library.dao.OpLogDao;
import com.library.dao.impl.BookDaoImpl;
import com.library.dao.impl.OpLogDaoImpl;
import com.library.entity.Book;
import com.library.entity.OpLog;
import com.library.exception.BizException;
import com.library.service.BookManageService;
import com.library.util.DBUtil;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.List;

/**
 * 管理端图书管理业务实现（模块 D）。
 *
 * <p>写操作统一走 DBUtil 事务：beginTransaction → 业务动作 + 操作日志 → commit，
 * 任一环节异常 rollback 后抛 BizException，最后在 finally 里 close 归还连接。</p>
 */
public class BookManageServiceImpl implements BookManageService {

    /** 单页默认条数上限，防止前端传入超大 pageSize 拖垮查询 */
    private static final int MAX_PAGE_SIZE = 100;

    /** op_log.op_desc 列宽 */
    private static final int MAX_DESC_LENGTH = 500;

    /** 单次增藏/报损的册数上限，防止手滑输入过大值 */
    private static final int MAX_STOCK_AMOUNT = 999;

    /** 馆藏总册数上限，与 int 展示和页面排版相匹配 */
    private static final int MAX_TOTAL_COUNT = 9999;

    private final BookDao bookDao = new BookDaoImpl();
    private final OpLogDao opLogDao = new OpLogDaoImpl();

    @Override
    public List<Book> findPage(String keyword, String category, Integer status, int pageNo, int pageSize) {
        int safePageNo = pageNo < 1 ? 1 : pageNo;
        int safePageSize = pageSize < 1 ? 10 : (pageSize > MAX_PAGE_SIZE ? MAX_PAGE_SIZE : pageSize);
        return bookDao.findPage(trimToNull(keyword), trimToNull(category), status, safePageNo, safePageSize);
    }

    @Override
    public int count(String keyword, String category, Integer status) {
        return bookDao.count(trimToNull(keyword), trimToNull(category), status);
    }

    @Override
    public List<Book> findDeletedPage(String keyword, String category, Integer status, int pageNo, int pageSize) {
        int safePageNo = pageNo < 1 ? 1 : pageNo;
        int safePageSize = pageSize < 1 ? 10 : (pageSize > MAX_PAGE_SIZE ? MAX_PAGE_SIZE : pageSize);
        return bookDao.findDeletedPage(trimToNull(keyword), trimToNull(category), status, safePageNo, safePageSize);
    }

    @Override
    public int countDeleted(String keyword, String category, Integer status) {
        return bookDao.findDeletedCount(trimToNull(keyword), trimToNull(category), status);
    }

    @Override
    public Book getById(int bookId) {
        if (bookId <= 0) {
            return null;
        }
        return bookDao.findById(bookId);
    }

    @Override
    public List<String> categories() {
        return bookDao.findAllCategories();
    }

    @Override
    public int save(Book book, Integer operatorId, String ip) {
        if (book == null) {
            throw new BizException("图书信息为空，无法保存");
        }
        validate(book);

        boolean isNew = book.getBookId() <= 0;
        try {
            DBUtil.beginTransaction();

            Book sameIsbn = bookDao.findByIsbn(book.getIsbn().trim());
            if (sameIsbn != null && (isNew || sameIsbn.getBookId() != book.getBookId())) {
                throw new BizException("ISBN 已存在，不能重复录入：" + book.getIsbn());
            }

            int bookId;
            if (isNew) {
                book.setAvailableCount(book.getTotalCount());
                book.setCreateTime(new Timestamp(System.currentTimeMillis()));
                book.setUpdateTime(book.getCreateTime());
                bookDao.insert(book);
                bookId = book.getBookId();
                writeLog(operatorId, "BOOK_ADD", "新增图书《" + book.getTitle() + "》，ISBN=" + book.getIsbn(), ip);
            } else {
                Book old = bookDao.findById(book.getBookId());
                if (old == null) {
                    throw new BizException("图书不存在或已被删除，ID=" + book.getBookId());
                }
                // 总册数不能小于已借出册数，否则等于把借出去的书抹掉
                int borrowed = old.getTotalCount() - old.getAvailableCount();
                if (book.getTotalCount() < borrowed) {
                    throw new BizException("总册数不能小于当前已借出册数 " + borrowed + " 本");
                }
                // 可借数由 BookDao.update 按总册数差额联动调整（并把结果夹在 [0, total]），
                // 这里只把展示值算好，不再额外调 updateAvailableCount，避免重复扣减
                book.setAvailableCount(book.getTotalCount() - borrowed);
                book.setCreateTime(old.getCreateTime());
                book.setUpdateTime(new Timestamp(System.currentTimeMillis()));
                if (book.getCoverPath() == null || book.getCoverPath().trim().length() == 0) {
                    book.setCoverPath(old.getCoverPath());
                }
                bookDao.update(book);
                bookId = book.getBookId();
                writeLog(operatorId, "BOOK_UPDATE", "修改图书《" + book.getTitle() + "》，ID=" + bookId, ip);
            }

            DBUtil.commit();
            return bookId;
        } catch (BizException e) {
            DBUtil.rollback();
            throw e;
        } catch (SQLException e) {
            DBUtil.rollback();
            throw new BizException("保存图书失败：" + e.getMessage(), e);
        } catch (RuntimeException e) {
            DBUtil.rollback();
            throw e;
        } finally {
            DBUtil.close();
        }
    }

    @Override
    public void delete(int bookId, Integer operatorId, String ip) {
        if (bookId <= 0) {
            throw new BizException("图书ID不合法");
        }
        try {
            DBUtil.beginTransaction();
            Book old = bookDao.findById(bookId);
            if (old == null) {
                throw new BizException("图书不存在，ID=" + bookId);
            }
            if (old.getDeleted() == 1) {
                throw new BizException("该图书已在回收站中，无需重复删除");
            }
            bookDao.delete(bookId);
            writeLog(operatorId, "BOOK_DELETE", "删除（移入回收站）图书《" + old.getTitle() + "》，ID=" + bookId, ip);
            DBUtil.commit();
        } catch (BizException e) {
            DBUtil.rollback();
            throw e;
        } catch (SQLException e) {
            DBUtil.rollback();
            throw new BizException("删除图书失败：" + e.getMessage(), e);
        } catch (RuntimeException e) {
            DBUtil.rollback();
            throw e;
        } finally {
            DBUtil.close();
        }
    }

    @Override
    public void restore(int bookId, Integer operatorId, String ip) {
        if (bookId <= 0) {
            throw new BizException("图书ID不合法");
        }
        try {
            DBUtil.beginTransaction();
            Book old = bookDao.findById(bookId);
            if (old == null) {
                throw new BizException("图书不存在，ID=" + bookId);
            }
            if (old.getDeleted() != 1) {
                throw new BizException("该图书未被删除，无需恢复");
            }
            bookDao.restore(bookId);
            writeLog(operatorId, "BOOK_RESTORE", "撤销删除（恢复）图书《" + old.getTitle() + "》，ID=" + bookId, ip);
            DBUtil.commit();
        } catch (BizException e) {
            DBUtil.rollback();
            throw e;
        } catch (SQLException e) {
            DBUtil.rollback();
            throw new BizException("撤销删除失败：" + e.getMessage(), e);
        } catch (RuntimeException e) {
            DBUtil.rollback();
            throw e;
        } finally {
            DBUtil.close();
        }
    }

    @Override
    public void changeStatus(int bookId, int status, Integer operatorId, String ip) {
        if (status != 0 && status != 1) {
            throw new BizException("上架状态只能是 0 或 1");
        }
        try {
            DBUtil.beginTransaction();
            Book old = bookDao.findById(bookId);
            if (old == null) {
                throw new BizException("图书不存在或已被删除，ID=" + bookId);
            }
            // 状态没变就不落库、不写日志，避免重复点击刷出一堆无意义的 op_log
            if (old.getStatus() == status) {
                throw new BizException("该图书当前已是" + (status == 1 ? "上架" : "下架") + "状态，无需重复操作");
            }
            bookDao.updateStatus(bookId, status);
            writeLog(operatorId, status == 1 ? "BOOK_ON" : "BOOK_OFF",
                    (status == 1 ? "上架图书《" : "下架图书《") + old.getTitle() + "》，ID=" + bookId, ip);
            DBUtil.commit();
        } catch (BizException e) {
            DBUtil.rollback();
            throw e;
        } catch (SQLException e) {
            DBUtil.rollback();
            throw new BizException("修改上架状态失败：" + e.getMessage(), e);
        } catch (RuntimeException e) {
            DBUtil.rollback();
            throw e;
        } finally {
            DBUtil.close();
        }
    }

    @Override
    public void updateCover(int bookId, String coverPath, Integer operatorId, String ip) {
        if (bookId <= 0) {
            throw new BizException("图书ID不合法");
        }
        if (coverPath == null || coverPath.trim().length() == 0) {
            throw new BizException("封面路径为空，未保存");
        }
        try {
            DBUtil.beginTransaction();
            Book old = bookDao.findById(bookId);
            if (old == null) {
                throw new BizException("图书不存在或已被删除，ID=" + bookId);
            }
            Book update = new Book();
            update.setBookId(bookId);
            update.setIsbn(old.getIsbn());
            update.setTitle(old.getTitle());
            update.setAuthor(old.getAuthor());
            update.setPublisher(old.getPublisher());
            update.setPublishDate(old.getPublishDate());
            update.setCategoryName(old.getCategoryName());
            update.setPrice(old.getPrice());
            update.setLocation(old.getLocation());
            update.setTotalCount(old.getTotalCount());
            update.setAvailableCount(old.getAvailableCount());
            update.setCoverPath(coverPath.trim());
            update.setSummary(old.getSummary());
            update.setStatus(old.getStatus());
            update.setCreateTime(old.getCreateTime());
            update.setUpdateTime(new Timestamp(System.currentTimeMillis()));
            bookDao.update(update);
            writeLog(operatorId, "BOOK_COVER", "更新图书《" + old.getTitle() + "》封面，ID=" + bookId, ip);
            DBUtil.commit();
        } catch (BizException e) {
            DBUtil.rollback();
            throw e;
        } catch (SQLException e) {
            DBUtil.rollback();
            throw new BizException("更新封面失败：" + e.getMessage(), e);
        } catch (RuntimeException e) {
            DBUtil.rollback();
            throw e;
        } finally {
            DBUtil.close();
        }
    }

    @Override
    public void increaseStock(int bookId, int amount, String remark, Integer operatorId, String ip) {
        adjustTotal(bookId, amount, 1, "BOOK_STOCK_ADD", "增加藏量", remark, operatorId, ip);
    }

    @Override
    public void registerLost(int bookId, int amount, String reason, Integer operatorId, String ip) {
        adjustTotal(bookId, amount, -1, "BOOK_LOST", "遗失登记", reason, operatorId, ip);
    }

    @Override
    public void reportDamage(int bookId, int amount, String reason, Integer operatorId, String ip) {
        adjustTotal(bookId, amount, -1, "BOOK_DAMAGED", "损坏报损", reason, operatorId, ip);
    }

    /**
     * 馆藏总量调整的统一实现。
     *
     * <p>可借册数不在这里手工计算，交给 {@code BookDaoImpl.update} 按总册数差额联动：
     * {@code available_count = GREATEST(0, LEAST(available_count + 差额, 新总数))}。
     * 业务层再校验一次"报损不超过可借册数"，让可借数量从业务和 SQL 两层都不会为负。</p>
     *
     * @param bookId     图书ID
     * @param amount     册数，必须为正整数
     * @param direction  1 增加、-1 减少；用方向而不是允许传负数，
     *                   否则 registerLost(amount=-5) 会翻转成"增加 5 册"
     * @param opType     操作日志类型，写入 op_log.op_type（VARCHAR(30)）
     * @param action     动作中文名，用于提示文案
     * @param reason     备注 / 原因，可为空
     * @param operatorId 操作管理员ID，可为 null
     * @param ip         操作来源IP
     */
    private void adjustTotal(int bookId, int amount, int direction, String opType, String action,
                             String reason, Integer operatorId, String ip) {
        if (bookId <= 0) {
            throw new BizException("图书ID不合法");
        }
        if (amount <= 0) {
            throw new BizException(action + "的册数必须大于 0，当前填了 " + amount + " 册");
        }
        if (amount > MAX_STOCK_AMOUNT) {
            throw new BizException("单次" + action + "不能超过 " + MAX_STOCK_AMOUNT + " 册，当前填了 " + amount + " 册");
        }
        int delta = amount * direction;
        try {
            DBUtil.beginTransaction();
            Book old = bookDao.findById(bookId);
            if (old == null) {
                throw new BizException("图书不存在或已被删除，ID=" + bookId);
            }

            int oldTotal = old.getTotalCount();
            int oldAvailable = old.getAvailableCount();
            // 在借册数 = 总册数 - 可借册数，报损时不能动这部分（书在读者手上）
            int borrowed = oldTotal - oldAvailable;
            int newTotal = oldTotal + delta;

            if (delta > 0) {
                if (newTotal > MAX_TOTAL_COUNT) {
                    throw new BizException("总册数不能超过 " + MAX_TOTAL_COUNT + " 册：当前 " + oldTotal
                            + " 册，再增 " + amount + " 册将超出上限");
                }
            } else {
                // 核心约束：只允许报损"可借中"的册，从而保证 available_count 不会为负
                if (amount > oldAvailable) {
                    throw new BizException("当前可借 " + oldAvailable + " 册、在借 " + borrowed + " 册，最多只能"
                            + action + " " + oldAvailable + " 册；在借的图书请先办理归还");
                }
                if (newTotal < 1) {
                    throw new BizException("这是该书的最后一册，" + action + "后馆藏将变为 0；"
                            + "如不再收藏请直接「删除图书」");
                }
            }

            Book update = new Book();
            update.setBookId(bookId);
            update.setIsbn(old.getIsbn());
            update.setTitle(old.getTitle());
            update.setAuthor(old.getAuthor());
            update.setPublisher(old.getPublisher());
            update.setPublishDate(old.getPublishDate());
            update.setCategoryName(old.getCategoryName());
            update.setPrice(old.getPrice());
            update.setLocation(old.getLocation());
            update.setTotalCount(newTotal);
            update.setAvailableCount(oldAvailable + delta);
            update.setCoverPath(old.getCoverPath());
            update.setSummary(old.getSummary());
            update.setStatus(old.getStatus());
            update.setCreateTime(old.getCreateTime());
            update.setUpdateTime(new Timestamp(System.currentTimeMillis()));
            bookDao.update(update);

            StringBuilder desc = new StringBuilder();
            desc.append(action).append("《").append(old.getTitle()).append("》").append(amount)
                    .append(" 册，ID=").append(bookId)
                    .append("；总册数 ").append(oldTotal).append(" → ").append(newTotal)
                    .append("，可借 ").append(oldAvailable).append(" → ").append(Math.max(0, oldAvailable + delta))
                    .append("，在借 ").append(borrowed);
            if (!isBlank(reason)) {
                desc.append("；").append(delta > 0 ? "备注：" : "原因：").append(reason.trim());
            }
            writeLog(operatorId, opType, desc.toString(), ip);
            DBUtil.commit();
        } catch (BizException e) {
            DBUtil.rollback();
            throw e;
        } catch (SQLException e) {
            DBUtil.rollback();
            throw new BizException(action + "失败：" + e.getMessage(), e);
        } catch (RuntimeException e) {
            DBUtil.rollback();
            throw e;
        } finally {
            DBUtil.close();
        }
    }

    /**
     * 图书字段校验，任一不通过抛 BizException 并指明具体字段。
     *
     * @param book 待校验图书
     */
    private void validate(Book book) {
        if (isBlank(book.getTitle())) {
            throw new BizException("书名不能为空");
        }
        if (isBlank(book.getIsbn())) {
            throw new BizException("ISBN 不能为空");
        }
        if (book.getIsbn().trim().length() > 20) {
            throw new BizException("ISBN 长度不能超过 20 个字符");
        }
        // 正常录入的是 13 位（ISBN-13）或 10 位（ISBN-10，末位可能是 X）；允许带连字符输入
        String isbn = normalizeIsbn(book.getIsbn());
        if (isbn.length() != 10 && isbn.length() != 13) {
            throw new BizException("ISBN 应为 10 位或 13 位（可带连字符），当前：" + book.getIsbn().trim());
        }
        if (!isNumeric(isbn)) {
            throw new BizException("ISBN 只能由数字组成（ISBN-10 末位可为 X），当前：" + book.getIsbn().trim());
        }
        if (isBlank(book.getAuthor())) {
            throw new BizException("作者不能为空");
        }
        if (isBlank(book.getCategoryName())) {
            throw new BizException("分类不能为空");
        }
        // 馆藏册数必须为正：0 册的图书记录没有业务意义，且会让"可借/在借"统计失真
        if (book.getTotalCount() <= 0) {
            throw new BizException("总册数必须大于 0");
        }
        if (book.getPrice() != null && book.getPrice().compareTo(BigDecimal.ZERO) < 0) {
            throw new BizException("定价不能为负数");
        }
        if (book.getStatus() != 0 && book.getStatus() != 1) {
            throw new BizException("上架状态只能是 0（下架）或 1（上架）");
        }
        book.setTitle(book.getTitle().trim());
        book.setIsbn(book.getIsbn().trim());
        book.setAuthor(book.getAuthor().trim());
        book.setCategoryName(book.getCategoryName().trim());
        if (book.getPublisher() != null) {
            book.setPublisher(book.getPublisher().trim());
        }
        if (book.getLocation() != null) {
            book.setLocation(book.getLocation().trim());
        }
    }

    /**
     * 写一条操作日志。adminId 为空（无法判定操作人）时仍然记录，便于审计。
     */
    private void writeLog(Integer operatorId, String opType, String opDesc, String ip) {
        OpLog log = new OpLog();
        log.setAdminId(operatorId);
        log.setOpType(opType);
        // op_log.op_desc 是 VARCHAR(500)，书名等拼接内容一长就会超，保险起见截断
        log.setOpDesc(truncate(opDesc, MAX_DESC_LENGTH));
        log.setIp(ip);
        log.setCreateTime(new Timestamp(System.currentTimeMillis()));
        opLogDao.insert(log);
    }

    /**
     * 按数据库列宽截断字符串。
     *
     * @param text 原文本，可为 null
     * @param max  最大长度
     * @return 截断后的文本，null 入参返回空串
     */
    private static String truncate(String text, int max) {
        if (text == null) {
            return "";
        }
        return text.length() <= max ? text : text.substring(0, max);
    }

    private static boolean isBlank(String text) {
        return text == null || text.trim().length() == 0;
    }

    /**
     * 规范化 ISBN：去掉空格与连字符（含全角连字符），统一大写。
     *
     * @param isbn 原始输入
     * @return 只含数字（及可能的末位 X）的字符串
     */
    private static String normalizeIsbn(String isbn) {
        if (isbn == null) {
            return "";
        }
        String text = isbn.trim().toUpperCase();
        StringBuilder sb = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            if (ch != '-' && ch != ' ' && ch != '\uFF0D' && ch != '\u2014' && ch != '\u2013') {
                sb.append(ch);
            }
        }
        return sb.toString();
    }

    /**
     * 判断规范化后的 ISBN 是否合法：前若干位必须全是数字，ISBN-10 的末位允许为 X。
     *
     * @param isbn 已去掉连字符的 ISBN
     * @return 合法返回 true
     */
    private static boolean isNumeric(String isbn) {
        if (isbn.length() == 0) {
            return false;
        }
        int lastIndex = isbn.length() - 1;
        for (int i = 0; i < isbn.length(); i++) {
            char ch = isbn.charAt(i);
            if (ch >= '0' && ch <= '9') {
                continue;
            }
            boolean isCheckDigitX = (isbn.length() == 10 && i == lastIndex && (ch == 'X' || ch == 'x'));
            if (!isCheckDigitX) {
                return false;
            }
        }
        return true;
    }

    private static String trimToNull(String text) {
        if (text == null) {
            return null;
        }
        String trimmed = text.trim();
        return trimmed.length() == 0 ? null : trimmed;
    }
}