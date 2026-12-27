-- =====================================================================
-- 演示数据：为登录页数据可视化与报表准备可见数据
-- 适用：答辩/演示前执行一次，让借阅排行、近 7 日趋势、逾期清单有内容
-- 执行：mysql -uroot -p --default-character-set=utf8mb4 < db/demo_data.sql
-- 说明：可重复执行（先清空业务表再插入，不动 book / reader / admin）
-- 数据口径：以当前日期为基准，最近 7 天分散产生借阅；含在借、已还、逾期三种状态
-- =====================================================================

USE smart_library;

-- 清空业务表（顺序：子表 -> 父表）
DELETE FROM penalty;
DELETE FROM credit_log;
DELETE FROM borrow;
DELETE FROM reservation;
DELETE FROM op_log;

-- ---------------------------------------------------------------------
-- 1. 借阅记录：近 7 天，覆盖 5 位读者、多本书
--    status: 0 借出 / 1 已还 / 2 逾期
-- ---------------------------------------------------------------------
INSERT INTO borrow (reader_id, book_id, borrow_time, due_time, return_time, renew_count,
                    status, penalty_amount, penalty_paid, operator_id, remark)
VALUES
-- 已还（近 1-6 天借出，当天或次日归还）
(1, 1,  DATE_SUB(NOW(), INTERVAL 6 DAY), DATE_ADD(NOW(), INTERVAL 24 DAY), DATE_SUB(NOW(), INTERVAL 5 DAY), 0, 1, 0.00, 0, NULL, '按期归还'),
(1, 10, DATE_SUB(NOW(), INTERVAL 5 DAY), DATE_ADD(NOW(), INTERVAL 25 DAY), DATE_SUB(NOW(), INTERVAL 4 DAY), 0, 1, 0.00, 0, NULL, '按期归还'),
(2, 10, DATE_SUB(NOW(), INTERVAL 5 DAY), DATE_ADD(NOW(), INTERVAL 25 DAY), DATE_SUB(NOW(), INTERVAL 2 DAY), 0, 1, 0.00, 0, NULL, '按期归还'),
(3, 13, DATE_SUB(NOW(), INTERVAL 4 DAY), DATE_ADD(NOW(), INTERVAL 26 DAY), DATE_SUB(NOW(), INTERVAL 1 DAY), 0, 1, 0.00, 0, NULL, '按期归还'),
(4, 12, DATE_SUB(NOW(), INTERVAL 4 DAY), DATE_ADD(NOW(), INTERVAL 26 DAY), DATE_SUB(NOW(), INTERVAL 3 DAY), 0, 1, 0.00, 0, NULL, '按期归还'),
(5, 5,  DATE_SUB(NOW(), INTERVAL 3 DAY), DATE_ADD(NOW(), INTERVAL 27 DAY), DATE_SUB(NOW(), INTERVAL 1 DAY), 0, 1, 0.00, 0, NULL, '按期归还'),
(2, 13, DATE_SUB(NOW(), INTERVAL 2 DAY), DATE_ADD(NOW(), INTERVAL 28 DAY), DATE_SUB(NOW(), INTERVAL 1 DAY), 0, 1, 0.00, 0, NULL, '按期归还'),
-- 在借（未到期）
(1, 13, DATE_SUB(NOW(), INTERVAL 6 DAY), DATE_ADD(NOW(), INTERVAL 24 DAY), NULL, 0, 0, 0.00, 0, 1, '在借'),
(2, 13, DATE_SUB(NOW(), INTERVAL 5 DAY), DATE_ADD(NOW(), INTERVAL 25 DAY), NULL, 0, 0, 0.00, 0, 1, '在借'),
(3, 12, DATE_SUB(NOW(), INTERVAL 4 DAY), DATE_ADD(NOW(), INTERVAL 26 DAY), NULL, 0, 0, 0.00, 0, 1, '在借'),
(4, 12, DATE_SUB(NOW(), INTERVAL 3 DAY), DATE_ADD(NOW(), INTERVAL 27 DAY), NULL, 1, 0, 0.00, 0, 1, '续借一次'),
(5, 1,  DATE_SUB(NOW(), INTERVAL 2 DAY), DATE_ADD(NOW(), INTERVAL 28 DAY), NULL, 0, 0, 0.00, 0, 1, '在借'),
(1, 5,  DATE_SUB(NOW(), INTERVAL 1 DAY), DATE_ADD(NOW(), INTERVAL 29 DAY), NULL, 0, 0, 0.00, 0, 1, '在借'),
(2, 26, DATE_SUB(NOW(), INTERVAL 1 DAY), DATE_ADD(NOW(), INTERVAL 29 DAY), NULL, 0, 0, 0.00, 0, 1, '在借'),
(3, 2,  NOW(),                          DATE_ADD(NOW(), INTERVAL 30 DAY), NULL, 0, 0, 0.00, 0, 1, '今日新借'),
(4, 3,  NOW(),                          DATE_ADD(NOW(), INTERVAL 30 DAY), NULL, 0, 0, 0.00, 0, 1, '今日新借'),
-- 逾期（应还时间已过，未归还）
(3, 5,  DATE_SUB(NOW(), INTERVAL 40 DAY), DATE_SUB(NOW(), INTERVAL 10 DAY), NULL, 0, 2, 0.00, 0, 1, '逾期未还'),
(4, 26, DATE_SUB(NOW(), INTERVAL 35 DAY), DATE_SUB(NOW(), INTERVAL 5 DAY),  NULL, 0, 2, 0.00, 0, 1, '逾期未还'),
(5, 2,  DATE_SUB(NOW(), INTERVAL 32 DAY), DATE_SUB(NOW(), INTERVAL 2 DAY),  NULL, 0, 2, 0.00, 0, 1, '逾期未还');

-- ---------------------------------------------------------------------
-- 2. 罚金：为两条逾期记录生成罚金（阶梯：1-7 天 0.10，8-30 天 0.20，31 天以上 0.50）
-- ---------------------------------------------------------------------
INSERT INTO penalty (reader_id, borrow_id, penalty_type, overdue_days, daily_rate, amount,
                     paid_status, paid_time, remark)
SELECT b.reader_id, b.borrow_id, 1,
       DATEDIFF(NOW(), b.due_time),
       0.10,
       LEAST(50.00, DATEDIFF(NOW(), b.due_time) * 0.10),
       0, NULL, '逾期自动生成'
FROM borrow b
WHERE b.status = 2 AND b.remark = '逾期未还';

-- ---------------------------------------------------------------------
-- 3. 预约：两本书各 1-2 条排队（可借为 0 的书）
-- ---------------------------------------------------------------------
INSERT INTO reservation (reader_id, book_id, reserve_time, expire_time, queue_no, status, remark)
SELECT 1, 9, DATE_SUB(NOW(), INTERVAL 2 DAY), NULL, 1, 0, '排队中'
FROM DUAL
WHERE EXISTS (SELECT 1 FROM book WHERE book_id = 9);

INSERT INTO reservation (reader_id, book_id, reserve_time, expire_time, queue_no, status, remark)
SELECT 2, 9, DATE_SUB(NOW(), INTERVAL 1 DAY), NULL, 2, 0, '排队中'
FROM DUAL
WHERE EXISTS (SELECT 1 FROM book WHERE book_id = 9);

INSERT INTO reservation (reader_id, book_id, reserve_time, expire_time, queue_no, status, remark)
SELECT 3, 11, DATE_SUB(NOW(), INTERVAL 1 DAY), NULL, 1, 0, '排队中'
FROM DUAL
WHERE EXISTS (SELECT 1 FROM book WHERE book_id = 11);

-- ---------------------------------------------------------------------
-- 4. 信用流水：与上面的借阅/罚金对应，保证「信用分页」有数据可看
-- ---------------------------------------------------------------------
INSERT INTO credit_log (reader_id, change_score, before_score, after_score, change_type, reason, ref_id, operator_id)
SELECT b.reader_id, 2, 90, 92, 2, '按时归还，信用分 +2', b.borrow_id, NULL
FROM borrow b WHERE b.status = 1;

INSERT INTO credit_log (reader_id, change_score, before_score, after_score, change_type, reason, ref_id, operator_id)
SELECT b.reader_id, -5, 92, 87, 1, '逾期 2 天归还，信用分 -5', b.borrow_id, NULL
FROM borrow b WHERE b.status = 2 LIMIT 1;

-- ---------------------------------------------------------------------
-- 5. 操作日志：管理员后台有日志可查
-- ---------------------------------------------------------------------
INSERT INTO op_log (admin_id, op_type, op_desc, ip) VALUES
(1, 'BOOK_ADD',    '演示数据：批量导入图书 179 种', '127.0.0.1'),
(1, 'BORROW_AUDIT','演示数据：生成近 7 日借阅流水', '127.0.0.1'),
(1, 'PENALTY_GEN', '演示数据：生成逾期罚金',        '127.0.0.1');

-- ---------------------------------------------------------------------
-- 5.1 校正信用分：让 reader.credit_score 等于其最后一条流水的 after_score
--     （演示数据构造的流水起始分与真实分不同，此处统一对齐，保证不变量成立）
-- ---------------------------------------------------------------------
UPDATE reader r
SET r.credit_score = (
        SELECT c.after_score FROM credit_log c
        WHERE c.reader_id = r.reader_id
        ORDER BY c.log_id DESC LIMIT 1
    )
WHERE EXISTS (SELECT 1 FROM credit_log c2 WHERE c2.reader_id = r.reader_id);

-- ---------------------------------------------------------------------
-- 6. 同步可借册数：可借 = 总量 - 未归还数量（status in 0,2）
-- ---------------------------------------------------------------------
UPDATE book bk
SET bk.available_count = GREATEST(0, bk.total_count - (
        SELECT COUNT(*) FROM borrow b WHERE b.book_id = bk.book_id AND b.status IN (0, 2)
    ));

-- ---------------------------------------------------------------------
-- 7. 校验
-- ---------------------------------------------------------------------
SELECT
    (SELECT COUNT(*) FROM borrow)                                    AS 借阅总数,
    (SELECT COUNT(*) FROM borrow WHERE status = 0)                   AS 在借,
    (SELECT COUNT(*) FROM borrow WHERE status = 1)                   AS 已还,
    (SELECT COUNT(*) FROM borrow WHERE status = 2)                   AS 逾期,
    (SELECT COUNT(*) FROM penalty)                                   AS 罚金笔数,
    (SELECT COUNT(*) FROM reservation)                               AS 预约笔数,
    (SELECT COUNT(*) FROM credit_log)                                AS 信用流水,
    (SELECT SUM(available_count) FROM book)                          AS 可借合计;
