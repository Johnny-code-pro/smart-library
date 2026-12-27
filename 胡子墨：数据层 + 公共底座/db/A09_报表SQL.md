# A09 报表 SQL（四条）

对应代码：`com.library.dao.ReportDao` 与 `com.library.dao.impl.ReportDaoImpl`。
统一返回「列标签 -> 值」的有序 Map，JSP 直接用表达式语言取值即可接图表（E 的 A02 模块）。

---

## 报表一：借阅排行 TOP10 `findTopBorrowedBooks(topN)`

```sql
SELECT bk.book_id         AS bookId,
       bk.title           AS title,
       bk.author          AS author,
       bk.category_name   AS categoryName,
       COUNT(b.borrow_id) AS borrowCount
FROM borrow b
INNER JOIN book bk ON b.book_id = bk.book_id
GROUP BY bk.book_id, bk.title, bk.author, bk.category_name
ORDER BY borrowCount DESC, bk.book_id ASC
LIMIT ?;
```

| 列 | 类型 | 说明 |
|---|---|---|
| bookId | int | 图书ID |
| title | varchar | 书名 |
| author | varchar | 作者 |
| categoryName | varchar | 分类，可用于分组着色 |
| borrowCount | bigint | 累计借阅次数，图表 Y 轴 |

> 只统计 `borrow` 表里出现过的图书；从未借出的书不进榜。

---

## 报表二：逾期未还清单 `findOverdueList()`

```sql
SELECT b.borrow_id                 AS borrowId,
       r.card_no                   AS cardNo,
       r.real_name                 AS readerName,
       r.phone                     AS phone,
       bk.title                    AS title,
       b.borrow_time               AS borrowTime,
       b.due_time                  AS dueTime,
       DATEDIFF(NOW(), b.due_time) AS overdueDays
FROM borrow b
INNER JOIN reader r ON b.reader_id = r.reader_id
INNER JOIN book bk ON b.book_id = bk.book_id
WHERE b.status IN (0, 2) AND b.due_time < NOW()
ORDER BY overdueDays DESC, b.borrow_id ASC;
```

| 列 | 类型 | 说明 |
|---|---|---|
| borrowId | int | 借阅记录ID，用于跳转还书页 |
| cardNo | varchar | 借书证号 |
| readerName | varchar | 读者姓名 |
| phone | varchar | 手机号，催还联系用 |
| title | varchar | 书名 |
| borrowTime / dueTime | datetime | 借出与应还时间 |
| overdueDays | int | 逾期天数，已扣掉自然日 |

> 条件 `status IN (0,2)` 覆盖「还未归还」与「已标记逾期」两种状态，`due_time < NOW()` 保证只出真正过期的。
> 空库返回 0 行，页面需处理空列表（不要直接取 `list.get(0)`）。

---

## 报表三：按日借还量 `findDailyBorrowStats(days)`

```sql
SELECT d.stat_date AS statDate,
       (SELECT COUNT(*) FROM borrow b WHERE DATE(b.borrow_time) = d.stat_date) AS borrowCount,
       (SELECT COUNT(*) FROM borrow b WHERE b.return_time IS NOT NULL
          AND DATE(b.return_time) = d.stat_date) AS returnCount
FROM (
    SELECT DATE_SUB(CURDATE(), INTERVAL seq DAY) AS stat_date
    FROM (
        SELECT 0 AS seq UNION ALL SELECT 1 UNION ALL SELECT 2 UNION ALL SELECT 3
        /* …… 到 60 …… */
    ) AS seqs
) d
WHERE d.stat_date > DATE_SUB(CURDATE(), INTERVAL ? DAY)
ORDER BY d.stat_date ASC;
```

| 列 | 类型 | 说明 |
|---|---|---|
| statDate | date | 日期，折线图 X 轴 |
| borrowCount | bigint | 当日借出量 |
| returnCount | bigint | 当日归还量 |

> 用 seq 派生表生成连续日期，**没有业务数据的日期也返回 0**，折线图不会断点。
> 支持 1–60 天，传 0 或负数按 30 天处理。日期连续性是本报表的关键，别改成直接 `GROUP BY DATE(borrow_time)`，那样空日会缺行。

---

## 报表四：藏量 vs 在借量 `findStockVsBorrowed()`

```sql
SELECT bk.book_id           AS bookId,
       bk.title             AS title,
       bk.category_name     AS categoryName,
       bk.total_count       AS totalCount,
       bk.total_count - bk.available_count AS borrowedCount,
       bk.available_count   AS availableCount,
       ROUND((bk.total_count - bk.available_count) * 100.0 / bk.total_count, 1) AS borrowRate
FROM book bk
WHERE bk.total_count > 0
ORDER BY borrowedCount DESC, bk.book_id ASC;
```

| 列 | 类型 | 说明 |
|---|---|---|
| totalCount | int | 馆藏总册数 |
| borrowedCount | int | 在借册数 = 总量 - 可借 |
| availableCount | int | 可借册数 |
| borrowRate | decimal | 在借率百分比，保留 1 位小数 |

> `WHERE total_count > 0` 防止除零。`borrowedCount` 由总量减可借算出，不额外查 borrow 表，与借还事务保证的一致性口径对齐。

---

## 基线数据实跑结果（2026-12-07）

报表四，取在借最多的 5 条：

| bookId | title | totalCount | borrowedCount | availableCount | borrowRate |
|---|---|---|---|---|---|
| 13 | 三体 | 8 | 7 | 1 | 87.5 |
| 12 | 活着 | 6 | 4 | 2 | 66.7 |
| 5 | MySQL必知必会 | 5 | 3 | 2 | 60.0 |
| 26 | 数据库系统概论（第5版） | 8 | 3 | 5 | 37.5 |
| 1 | 深入理解计算机系统（原书第3版） | 4 | 2 | 2 | 50.0 |

报表三，最近 7 天（初始数据无借阅，全为 0，验证了空日期补 0 逻辑）：

| statDate | borrowCount | returnCount |
|---|---|---|
| 2026-12-01 | 0 | 0 |
| … | 0 | 0 |
| 2026-12-07 | 0 | 0 |

报表一、报表二在初始数据下返回 0 行（borrow 表为空），页面必须处理空列表。
