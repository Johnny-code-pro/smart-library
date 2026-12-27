package com.library.service;

import java.util.List;
import java.util.Map;

/**
 * 管理端统计报表业务接口（模块 D）。
 *
 * <p>四个口径直接复用数据层的 ReportDao，返回 List&lt;Map&gt;，JSP 里用 JSTL 遍历即可：</p>
 * <pre>
 * &lt;c:forEach var="row" items="${topList}"&gt;${row.title} ${row.borrowCount}&lt;/c:forEach&gt;
 * </pre>
 */
public interface ReportService {

    /**
     * 报表一：借阅排行 TOP N。
     *
     * @param topN 取前 N 名，非法值兜底为 10
     * @return 每行含 bookId / title / author / categoryName / borrowCount
     */
    List<Map<String, Object>> topBorrowedBooks(int topN);

    /**
     * 报表二：逾期未还清单。
     *
     * @return 每行含 borrowId / cardNo / readerName / phone / title / borrowTime / dueTime / overdueDays
     */
    List<Map<String, Object>> overdueList();

    /**
     * 报表三：按日借还量（近 N 天，无记录的天补 0）。
     *
     * @param days 统计天数 1-60，非法值兜底为 14
     * @return 每行含 statDate / borrowCount / returnCount
     */
    List<Map<String, Object>> dailyBorrowStats(int days);

    /**
     * 报表四：藏量 vs 在借量。
     *
     * @return 每行含 bookId / title / categoryName / totalCount / borrowedCount / availableCount / borrowRate
     */
    List<Map<String, Object>> stockVsBorrowed();
}
