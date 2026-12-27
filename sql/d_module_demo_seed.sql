-- =====================================================================
-- D 模块演示数据（在 smart_library.sql 之后执行）
-- 读者：reader01
-- 包含：2 笔未缴罚单（普通阶梯 + 100 元封顶）、1 笔已缴罚单、
--       按时/应还当日归还记录，以及可追溯的信用流水。
-- 本脚本可重复执行，会先清理 reader01 的罚单、信用流水和借阅记录。
-- =====================================================================

USE smart_library;
SET NAMES utf8mb4;

SET @reader01_id = (SELECT reader_id FROM reader WHERE username = 'reader01');
SET @book_system = (SELECT book_id FROM book WHERE isbn = '9787115428028');
SET @book_java = (SELECT book_id FROM book WHERE isbn = '9787115546081');
SET @book_mysql = (SELECT book_id FROM book WHERE isbn = '9787115473370');
SET @book_algorithm = (SELECT book_id FROM book WHERE isbn = '9787111218845');
SET @book_clean_code = (SELECT book_id FROM book WHERE isbn = '9787111213826');


SET FOREIGN_KEY_CHECKS = 0;
DELETE FROM penalty WHERE reader_id = @reader01_id;
DELETE FROM credit_log WHERE reader_id = @reader01_id;
DELETE FROM borrow WHERE reader_id = @reader01_id;
SET FOREIGN_KEY_CHECKS = 1;

START TRANSACTION;

-- 1. 逾期 67 天，未缴，金额触发 100.00 元封顶
INSERT INTO borrow
    (reader_id, book_id, borrow_time, due_time, return_time, status, penalty_amount, penalty_paid, remark)
VALUES
    (@reader01_id, @book_system,
     DATE_SUB(NOW(), INTERVAL 72 DAY),
     DATE_SUB(NOW(), INTERVAL 67 DAY),
     NULL, 2, 100.00, 0, 'D 模块演示：逾期封顶罚单');
SET @borrow_cap = LAST_INSERT_ID();

INSERT INTO penalty
    (reader_id, borrow_id, penalty_type, overdue_days, daily_rate, amount,
     paid_status, paid_time, remark, create_time)
VALUES
    (@reader01_id, @borrow_cap, 1, 67, 1.49, 100.00, 0, NULL,
     '阶梯罚金：1-7天0.50元/天；8-30天1.00元/天；31天起2.00元/天；封顶100.00元',
     DATE_SUB(NOW(), INTERVAL 67 DAY));

-- 2. 逾期 35 天，已缴，借阅汇总同步为已缴
INSERT INTO borrow
    (reader_id, book_id, borrow_time, due_time, return_time, status, penalty_amount, penalty_paid, remark)
VALUES
    (@reader01_id, @book_java,
     DATE_SUB(NOW(), INTERVAL 80 DAY),
     DATE_SUB(NOW(), INTERVAL 66 DAY),
     DATE_SUB(NOW(), INTERVAL 31 DAY),
     1, 31.50, 1, 'D 模块演示：已缴罚单');
SET @borrow_paid = LAST_INSERT_ID();

INSERT INTO penalty
    (reader_id, borrow_id, penalty_type, overdue_days, daily_rate, amount,
     paid_status, paid_time, remark, create_time)
VALUES
    (@reader01_id, @borrow_paid, 1, 35, 0.90, 31.50, 1,
     DATE_SUB(NOW(), INTERVAL 31 DAY),
     '阶梯罚金：1-7天0.50元/天；8-30天1.00元/天；31天起2.00元/天；封顶100.00元',
     DATE_SUB(NOW(), INTERVAL 31 DAY));

-- 3. 逾期 18 天，未缴，包含前两档的区间累加
INSERT INTO borrow
    (reader_id, book_id, borrow_time, due_time, return_time, status, penalty_amount, penalty_paid, remark)
VALUES
    (@reader01_id, @book_mysql,
     DATE_SUB(NOW(), INTERVAL 25 DAY),
     DATE_SUB(NOW(), INTERVAL 18 DAY),
     NULL, 2, 14.50, 0, 'D 模块演示：未缴罚单');
SET @borrow_unpaid = LAST_INSERT_ID();

INSERT INTO penalty
    (reader_id, borrow_id, penalty_type, overdue_days, daily_rate, amount,
     paid_status, paid_time, remark, create_time)
VALUES
    (@reader01_id, @borrow_unpaid, 1, 18, 0.81, 14.50, 0, NULL,
     '阶梯罚金：1-7天0.50元/天；8-30天1.00元/天；31天起2.00元/天；封顶100.00元',
     DATE_SUB(NOW(), INTERVAL 18 DAY));

-- 4. 提前归还，信用 +2
INSERT INTO borrow
    (reader_id, book_id, borrow_time, due_time, return_time, status, penalty_amount, penalty_paid, remark)
VALUES
    (@reader01_id, @book_algorithm,
     DATE_SUB(NOW(), INTERVAL 8 DAY),
     DATE_SUB(NOW(), INTERVAL 3 DAY),
     DATE_SUB(NOW(), INTERVAL 4 DAY),
     1, 0.00, 0, 'D 模块演示：提前归还');
SET @borrow_early = LAST_INSERT_ID();

-- 5. 应还当日归还，不算逾期，信用 +2
INSERT INTO borrow
    (reader_id, book_id, borrow_time, due_time, return_time, status, penalty_amount, penalty_paid, remark)
VALUES
    (@reader01_id, @book_clean_code,
     DATE_SUB(NOW(), INTERVAL 5 DAY),
     DATE_ADD(DATE_SUB(CURDATE(), INTERVAL 2 DAY), INTERVAL 18 HOUR),
     DATE_ADD(DATE_SUB(CURDATE(), INTERVAL 2 DAY), INTERVAL 10 HOUR),
     1, 0.00, 0, 'D 模块演示：应还当日归还');
SET @borrow_due_day = LAST_INSERT_ID();

-- 信用流水按时间顺序构造，当前分数与最后一条流水一致
INSERT INTO credit_log
    (reader_id, change_score, before_score, after_score, change_type, reason, ref_id, operator_id, create_time)
VALUES
    (@reader01_id, -5, 100, 95, 1, '逾期 67 天归还/罚金生成', @borrow_cap, NULL, DATE_SUB(NOW(), INTERVAL 67 DAY)),
    (@reader01_id, -5, 95, 90, 1, '逾期 35 天归还', @borrow_paid, NULL, DATE_SUB(NOW(), INTERVAL 31 DAY)),
    (@reader01_id, -5, 90, 85, 1, '逾期 18 天罚金生成', @borrow_unpaid, NULL, DATE_SUB(NOW(), INTERVAL 18 DAY)),
    (@reader01_id, +2, 85, 87, 2, '按时归还，信用加分', @borrow_early, NULL, DATE_SUB(NOW(), INTERVAL 4 DAY)),
    (@reader01_id, +2, 87, 89, 2, '应还当日归还，信用加分', @borrow_due_day, NULL, DATE_SUB(NOW(), INTERVAL 2 DAY));

UPDATE reader SET credit_score = 89 WHERE reader_id = @reader01_id;

COMMIT;

SELECT 'D 模块演示数据已生成' AS result,
       @reader01_id AS reader_id,
       (SELECT credit_score FROM reader WHERE reader_id = @reader01_id) AS credit_score,
       (SELECT COUNT(*) FROM penalty WHERE reader_id = @reader01_id AND paid_status = 0) AS unpaid_count,
       (SELECT COUNT(*) FROM penalty WHERE reader_id = @reader01_id AND paid_status = 1) AS paid_count;