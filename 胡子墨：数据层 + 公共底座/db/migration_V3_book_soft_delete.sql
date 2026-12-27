-- =====================================================================
-- 迁移脚本 V3：book 表增加「软删除」字段 deleted
-- 适用：已在使用旧版数据库的机器（本地 / 同伴机器 / 线上服务器）
-- 执行：mysql -uroot -p --default-character-set=utf8mb4 < db/migration_V3_book_soft_delete.sql
-- 说明：可重复执行（先判断列 / 索引是否存在，避免报 Duplicate）
-- 背景：管理端「删除图书」改为软删除（记录保留、可撤销恢复），
--       故需要 deleted 标记：0-正常 1-已删除。正常列表与读者端只查 deleted=0。
-- =====================================================================

USE smart_library;

-- 1. 加列
DROP PROCEDURE IF EXISTS add_book_deleted;
DELIMITER $$
CREATE PROCEDURE add_book_deleted()
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_schema = DATABASE()
          AND table_name = 'book'
          AND column_name = 'deleted'
    ) THEN
        ALTER TABLE book
            ADD COLUMN deleted TINYINT NOT NULL DEFAULT 0
            COMMENT '软删除标记：0-正常 1-已删除（回收站，可撤销恢复）'
            AFTER status;
    END IF;
END$$
DELIMITER ;

CALL add_book_deleted();
DROP PROCEDURE add_book_deleted;

-- 2. 加索引（列表按 deleted 过滤，加速查询）
DROP PROCEDURE IF EXISTS add_book_deleted_idx;
DELIMITER $$
CREATE PROCEDURE add_book_deleted_idx()
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.statistics
        WHERE table_schema = DATABASE()
          AND table_name = 'book'
          AND index_name = 'idx_book_deleted'
    ) THEN
        ALTER TABLE book ADD KEY idx_book_deleted (deleted);
    END IF;
END$$
DELIMITER ;

CALL add_book_deleted_idx();
DROP PROCEDURE add_book_deleted_idx;

-- 3. 校验：确认新增列存在，且现有图书均为正常状态
SELECT deleted, COUNT(*) AS cnt FROM book GROUP BY deleted;
SHOW COLUMNS FROM book LIKE 'deleted';
