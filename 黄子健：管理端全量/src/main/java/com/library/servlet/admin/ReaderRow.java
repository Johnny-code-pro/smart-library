package com.library.servlet.admin;

import com.library.entity.Reader;

import java.math.BigDecimal;

/**
 * 读者列表页的一行展示数据（模块 D）。
 *
 * <p>把「读者实体 + 当前在借册数 + 未缴罚金」聚在一起传给 JSP，
 * 避免在页面里用 Map 按 id 取值（EL 的 Map 键类型是 Long，和 Integer 键对不上），
 * 也避免 JSP 里查库。实体字段本身仍由 Reader 提供，没有复制列。</p>
 */
public class ReaderRow {

    private final Reader reader;
    private final int borrowingCount;
    private final BigDecimal unpaidAmount;

    /**
     * @param reader         读者实体
     * @param borrowingCount 当前在借册数
     * @param unpaidAmount   未缴罚金合计，null 视为 0.00
     */
    public ReaderRow(Reader reader, Integer borrowingCount, BigDecimal unpaidAmount) {
        this.reader = reader;
        this.borrowingCount = borrowingCount == null ? 0 : borrowingCount.intValue();
        this.unpaidAmount = unpaidAmount == null ? BigDecimal.ZERO : unpaidAmount;
    }

    /**
     * @return 读者实体
     */
    public Reader getReader() {
        return reader;
    }

    /**
     * @return 当前在借册数
     */
    public int getBorrowingCount() {
        return borrowingCount;
    }

    /**
     * @return 未缴罚金合计
     */
    public BigDecimal getUnpaidAmount() {
        return unpaidAmount;
    }

    /**
     * @return 未缴罚金文本，固定两位小数，形如 5.00
     */
    public String getUnpaidText() {
        return unpaidAmount.setScale(2, BigDecimal.ROUND_HALF_UP).toPlainString();
    }

    /**
     * @return 是否存在未缴罚金
     */
    public boolean isHasUnpaid() {
        return unpaidAmount.compareTo(BigDecimal.ZERO) > 0;
    }
}
