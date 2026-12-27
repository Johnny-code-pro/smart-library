-- =====================================================================
-- 迁移脚本 V2：reader 表增加「学院」字段
-- 适用：已经在使用旧版数据库的机器（本地 / 同伴机器 / 线上服务器）
-- 执行：mysql -uroot -p --default-character-set=utf8mb4 < db/migration_V2_add_reader_college.sql
-- 说明：可重复执行（先判断列是否存在，避免报 Duplicate column）
-- 背景：任务书 2.(1) 注册要求「卡号、姓名、学院、手机号、密码」，
--       3.(4) 读者管理要求「按卡号、姓名、学院组合查询」，原表缺 college 列。
-- =====================================================================

USE smart_library;

-- 1. 加列（用存储过程判断，避免重复执行报错）
DROP PROCEDURE IF EXISTS add_reader_college;
DELIMITER $$
CREATE PROCEDURE add_reader_college()
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_schema = DATABASE()
          AND table_name = 'reader'
          AND column_name = 'college'
    ) THEN
        ALTER TABLE reader
            ADD COLUMN college VARCHAR(50) NOT NULL DEFAULT ''
            COMMENT '所属学院，读者管理与检索用'
            AFTER real_name;
    END IF;
END$$
DELIMITER ;

CALL add_reader_college();
DROP PROCEDURE add_reader_college;

-- 2. 加索引（同样判断存在性）
DROP PROCEDURE IF EXISTS add_reader_college_idx;
DELIMITER $$
CREATE PROCEDURE add_reader_college_idx()
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.statistics
        WHERE table_schema = DATABASE()
          AND table_name = 'reader'
          AND index_name = 'idx_reader_college'
    ) THEN
        ALTER TABLE reader ADD KEY idx_reader_college (college);
    END IF;
END$$
DELIMITER ;

CALL add_reader_college_idx();
DROP PROCEDURE add_reader_college_idx;

-- 3. 初始 5 个读者补学院数据（仅当仍为空时更新，不覆盖人工填写）
UPDATE reader SET college = '计算机科学与工程学院' WHERE card_no IN ('R20250001','R20250002') AND college = '';
UPDATE reader SET college = '外国语学院'           WHERE card_no = 'R20250003' AND college = '';
UPDATE reader SET college = '经济管理学院'         WHERE card_no = 'R20250004' AND college = '';
UPDATE reader SET college = '机械工程学院'         WHERE card_no = 'R20250005' AND college = '';

-- 4. 校验
SELECT reader_id, card_no, real_name, college FROM reader ORDER BY reader_id;
