-- =====================================================================
-- 迁移脚本 V4：reader 表增加「头像」字段 avatar
-- 适用：已在使用旧版数据库的机器（本地 / 同伴机器 / 线上服务器）
-- 执行：mysql -uroot -p --default-character-set=utf8mb4 < db/migration_V4_reader_avatar.sql
-- 说明：可重复执行（先判断列是否存在，避免报 Duplicate）
-- 背景：注册时头像按性别自动确定；未上传时按性别给默认头像（男 / 女各一张圆形 PNG），
--       已存在的读者在本次迁移中自动补上默认头像，无需重新注册。
-- =====================================================================

USE smart_library;

-- 1. 加列：存相对路径，如 /static/img/avatar-male.png 或 /upload/avatar/20261208/xxx.png
DROP PROCEDURE IF EXISTS add_reader_avatar;
DELIMITER $$
CREATE PROCEDURE add_reader_avatar()
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_schema = DATABASE()
          AND table_name = 'reader'
          AND column_name = 'avatar'
    ) THEN
        ALTER TABLE reader
            ADD COLUMN avatar VARCHAR(255) NOT NULL DEFAULT ''
            COMMENT '头像路径，空串表示未设置（读取时按性别回落到默认头像）'
            AFTER email;
    END IF;
END$$
DELIMITER ;

CALL add_reader_avatar();
DROP PROCEDURE add_reader_avatar;

-- 2. 老用户补默认头像：按性别分配（1-男 0-女），只补空值，不覆盖用户已设置的头像
UPDATE reader SET avatar = '/static/img/avatar-male.png'
WHERE (avatar IS NULL OR avatar = '') AND gender = 1;

UPDATE reader SET avatar = '/static/img/avatar-female.png'
WHERE (avatar IS NULL OR avatar = '') AND gender = 0;

-- 2b. 兼容早期版本：V4 最初写入的是两张 .svg 默认头像，改为圆形 PNG 后
--     这些历史值会指向已删除的文件，这里统一换新（可重复执行，无匹配时 0 行受影响）
UPDATE reader SET avatar = '/static/img/avatar-male.png'
WHERE avatar = '/static/img/avatar-male.svg';

UPDATE reader SET avatar = '/static/img/avatar-female.png'
WHERE avatar = '/static/img/avatar-female.svg';

-- 3. 校验：应看到每行都有头像路径
SELECT card_no, real_name, gender, avatar FROM reader ORDER BY reader_id;
SHOW COLUMNS FROM reader LIKE 'avatar';
