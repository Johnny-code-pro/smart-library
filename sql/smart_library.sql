-- =====================================================================
-- 智慧图书借阅与信用管理系统  建库建表脚本
-- 目标库：smart_library    适用：MySQL 8.0.16+   字符集：utf8mb4
-- 执行方式：Navicat 连接 localhost:3306 → 新建查询 → 粘贴本文件 → 运行
-- 说明：本脚本可重复执行（先 DROP TABLE，再重建 + 重置初始数据）
-- =====================================================================

CREATE DATABASE IF NOT EXISTS smart_library
    DEFAULT CHARACTER SET utf8mb4
    COLLATE utf8mb4_general_ci;

USE smart_library;

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

DROP TABLE IF EXISTS op_log;
DROP TABLE IF EXISTS credit_log;
DROP TABLE IF EXISTS penalty;
DROP TABLE IF EXISTS reservation;
DROP TABLE IF EXISTS borrow;
DROP TABLE IF EXISTS book;
DROP TABLE IF EXISTS reader;
DROP TABLE IF EXISTS admin;

-- ---------------------------------------------------------------------
-- 1. admin 管理员表
-- ---------------------------------------------------------------------
CREATE TABLE admin (
    admin_id        INT             NOT NULL AUTO_INCREMENT      COMMENT '管理员ID，主键',
    username        VARCHAR(50)     NOT NULL                     COMMENT '登录名，唯一',
    password        CHAR(32)        NOT NULL                     COMMENT '密码，MD5(明文) 32位小写',
    real_name       VARCHAR(50)     NOT NULL DEFAULT ''          COMMENT '真实姓名',
    phone           VARCHAR(20)     NOT NULL DEFAULT ''          COMMENT '联系电话',
    role            TINYINT         NOT NULL DEFAULT 1           COMMENT '角色：0-超级管理员 1-普通管理员',
    status          TINYINT         NOT NULL DEFAULT 1           COMMENT '状态：1-启用 0-禁用',
    create_time     DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    last_login_time DATETIME        NULL     DEFAULT NULL        COMMENT '最后登录时间',
    PRIMARY KEY (admin_id),
    UNIQUE KEY uk_admin_username (username)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '管理员表';

-- ---------------------------------------------------------------------
-- 2. reader 读者表
-- ---------------------------------------------------------------------
CREATE TABLE reader (
    reader_id     INT             NOT NULL AUTO_INCREMENT   COMMENT '读者ID，主键',
    card_no       VARCHAR(20)     NOT NULL                  COMMENT '借书证号，唯一',
    username      VARCHAR(50)     NOT NULL                  COMMENT '登录名，唯一',
    password      CHAR(32)        NOT NULL                  COMMENT '密码，MD5(明文) 32位小写',
    real_name     VARCHAR(50)     NOT NULL                  COMMENT '真实姓名',
    gender        TINYINT         NOT NULL DEFAULT 1        COMMENT '性别：1-男 0-女',
    phone         VARCHAR(20)     NOT NULL DEFAULT ''       COMMENT '手机号',
    email         VARCHAR(100)    NOT NULL DEFAULT ''       COMMENT '邮箱',
    avatar        VARCHAR(255)    NOT NULL DEFAULT ''       COMMENT '头像路径，空串表示未设置（按性别回落默认头像）',
    reader_type   TINYINT         NOT NULL DEFAULT 1        COMMENT '读者类型：1-学生 2-教师 3-校外',
    credit_score  INT             NOT NULL DEFAULT 100      COMMENT '信用分，区间 0-100',
    max_borrow    INT             NOT NULL DEFAULT 5        COMMENT '同时可借册数上限',
    status        TINYINT         NOT NULL DEFAULT 1        COMMENT '状态：1-正常 0-冻结',
    register_time DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '注册时间',
    update_time   DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (reader_id),
    UNIQUE KEY uk_reader_card_no (card_no),
    UNIQUE KEY uk_reader_username (username),
    KEY idx_reader_status (status),
    KEY idx_reader_credit (credit_score)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '读者表';

-- ---------------------------------------------------------------------
-- 3. book 图书表（按书目维度，册数用 total_count / available_count 聚合）
-- ---------------------------------------------------------------------
CREATE TABLE book (
    book_id         INT             NOT NULL AUTO_INCREMENT      COMMENT '图书ID，主键',
    isbn            VARCHAR(20)     NOT NULL                     COMMENT 'ISBN，唯一',
    title           VARCHAR(200)    NOT NULL                     COMMENT '书名',
    author          VARCHAR(100)    NOT NULL DEFAULT ''          COMMENT '作者',
    publisher       VARCHAR(100)    NOT NULL DEFAULT ''          COMMENT '出版社',
    publish_date    DATE            NULL     DEFAULT NULL        COMMENT '出版日期',
    category_name   VARCHAR(50)     NOT NULL DEFAULT ''          COMMENT '分类名称',
    price           DECIMAL(10,2)   NOT NULL DEFAULT 0.00        COMMENT '定价（元）',
    location        VARCHAR(50)     NOT NULL DEFAULT ''          COMMENT '馆藏位置，如 A-01-01',
    total_count     INT             NOT NULL DEFAULT 1           COMMENT '馆藏总册数',
    available_count INT             NOT NULL DEFAULT 1           COMMENT '当前可借册数',
    cover_path      VARCHAR(255)    NOT NULL DEFAULT '/upload/cover/default.jpg' COMMENT '封面相对路径',
    summary         VARCHAR(500)    NOT NULL DEFAULT ''          COMMENT '内容简介',
    status          TINYINT         NOT NULL DEFAULT 1           COMMENT '状态：1-上架 0-下架',
    deleted         TINYINT         NOT NULL DEFAULT 0           COMMENT '软删除标记：0-正常 1-已删除（回收站，可撤销恢复）',
    create_time     DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '入库时间',
    update_time     DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (book_id),
    UNIQUE KEY uk_book_isbn (isbn),
    KEY idx_book_title (title),
    KEY idx_book_category (category_name),
    KEY idx_book_status (status),
    KEY idx_book_available (available_count),
    KEY idx_book_deleted (deleted)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '图书表';

-- ---------------------------------------------------------------------
-- 4. borrow 借阅记录表
-- ---------------------------------------------------------------------
CREATE TABLE borrow (
    borrow_id      INT             NOT NULL AUTO_INCREMENT   COMMENT '借阅ID，主键',
    reader_id      INT             NOT NULL                  COMMENT '读者ID，外键 reader.reader_id',
    book_id        INT             NOT NULL                  COMMENT '图书ID，外键 book.book_id',
    borrow_time    DATETIME        NOT NULL                  COMMENT '借出时间',
    due_time       DATETIME        NOT NULL                  COMMENT '应还时间',
    return_time    DATETIME        NULL     DEFAULT NULL     COMMENT '实际归还时间，未还为 NULL',
    renew_count    TINYINT         NOT NULL DEFAULT 0        COMMENT '已续借次数',
    status         TINYINT         NOT NULL DEFAULT 0        COMMENT '状态：0-借出 1-已还 2-逾期',
    penalty_amount DECIMAL(10,2)   NOT NULL DEFAULT 0.00     COMMENT '本条产生的罚金（元）',
    penalty_paid   TINYINT         NOT NULL DEFAULT 0        COMMENT '罚金是否已缴：0-未缴 1-已缴',
    operator_id    INT             NULL     DEFAULT NULL     COMMENT '办理管理员ID，外键 admin.admin_id',
    remark         VARCHAR(200)    NOT NULL DEFAULT ''       COMMENT '备注',
    create_time    DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time    DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (borrow_id),
    KEY idx_borrow_reader (reader_id),
    KEY idx_borrow_book (book_id),
    KEY idx_borrow_status (status),
    KEY idx_borrow_due (due_time),
    KEY idx_borrow_operator (operator_id),
    CONSTRAINT fk_borrow_reader   FOREIGN KEY (reader_id)   REFERENCES reader (reader_id)   ON DELETE RESTRICT ON UPDATE CASCADE,
    CONSTRAINT fk_borrow_book     FOREIGN KEY (book_id)     REFERENCES book (book_id)       ON DELETE RESTRICT ON UPDATE CASCADE,
    CONSTRAINT fk_borrow_operator FOREIGN KEY (operator_id) REFERENCES admin (admin_id)     ON DELETE SET NULL ON UPDATE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '借阅记录表';

-- ---------------------------------------------------------------------
-- 5. reservation 预约记录表
-- ---------------------------------------------------------------------
CREATE TABLE reservation (
    reserve_id   INT             NOT NULL AUTO_INCREMENT   COMMENT '预约ID，主键',
    reader_id    INT             NOT NULL                  COMMENT '读者ID，外键 reader.reader_id',
    book_id      INT             NOT NULL                  COMMENT '图书ID，外键 book.book_id',
    reserve_time DATETIME        NOT NULL                  COMMENT '预约时间',
    expire_time  DATETIME        NULL     DEFAULT NULL     COMMENT '预约失效时间（保留到该时刻）',
    queue_no     INT             NOT NULL DEFAULT 0        COMMENT '排队序号，1 为队首',
    status       TINYINT         NOT NULL DEFAULT 0        COMMENT '状态：0-排队中 1-已通知可取 2-已取书 3-已取消 4-已过期',
    notify_time  DATETIME        NULL     DEFAULT NULL     COMMENT '通知时间',
    cancel_time  DATETIME        NULL     DEFAULT NULL     COMMENT '取消/失效时间',
    remark       VARCHAR(200)    NOT NULL DEFAULT ''       COMMENT '备注',
    create_time  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (reserve_id),
    KEY idx_reserve_reader (reader_id),
    KEY idx_reserve_book (book_id),
    KEY idx_reserve_status (status),
    KEY idx_reserve_expire (expire_time),
    CONSTRAINT fk_reserve_reader FOREIGN KEY (reader_id) REFERENCES reader (reader_id) ON DELETE RESTRICT ON UPDATE CASCADE,
    CONSTRAINT fk_reserve_book   FOREIGN KEY (book_id)   REFERENCES book (book_id)     ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '预约记录表';

-- ---------------------------------------------------------------------
-- 6. penalty 罚金表
-- ---------------------------------------------------------------------
CREATE TABLE penalty (
    penalty_id   INT             NOT NULL AUTO_INCREMENT   COMMENT '罚金ID，主键',
    reader_id    INT             NOT NULL                  COMMENT '读者ID，外键 reader.reader_id',
    borrow_id    INT             NULL     DEFAULT NULL     COMMENT '关联借阅ID，外键 borrow.borrow_id',
    penalty_type TINYINT         NOT NULL DEFAULT 1        COMMENT '类型：1-逾期 2-污损 3-丢失',
    overdue_days INT             NOT NULL DEFAULT 0        COMMENT '逾期天数',
    daily_rate   DECIMAL(10,2)   NOT NULL DEFAULT 0.00     COMMENT '结算时使用的每日单价（元），阶梯快照',
    amount       DECIMAL(10,2)   NOT NULL DEFAULT 0.00     COMMENT '本笔罚金金额（元）',
    paid_status  TINYINT         NOT NULL DEFAULT 0        COMMENT '缴费状态：0-未缴 1-已缴',
    paid_time    DATETIME        NULL     DEFAULT NULL     COMMENT '缴费时间',
    remark       VARCHAR(200)    NOT NULL DEFAULT ''       COMMENT '备注',
    create_time  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (penalty_id),
    KEY idx_penalty_reader (reader_id),
    KEY idx_penalty_borrow (borrow_id),
    KEY idx_penalty_paid (paid_status),
    UNIQUE KEY uk_penalty_borrow_type (borrow_id, penalty_type),
    CONSTRAINT fk_penalty_reader FOREIGN KEY (reader_id) REFERENCES reader (reader_id) ON DELETE RESTRICT ON UPDATE CASCADE,
    CONSTRAINT fk_penalty_borrow FOREIGN KEY (borrow_id) REFERENCES borrow (borrow_id) ON DELETE SET NULL ON UPDATE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '罚金表';

-- ---------------------------------------------------------------------
-- 7. credit_log 信用分流水表
-- ---------------------------------------------------------------------
CREATE TABLE credit_log (
    log_id       INT             NOT NULL AUTO_INCREMENT   COMMENT '流水ID，主键',
    reader_id    INT             NOT NULL                  COMMENT '读者ID，外键 reader.reader_id',
    change_score INT             NOT NULL DEFAULT 0        COMMENT '变动分值，正数加分、负数扣分',
    before_score INT             NOT NULL DEFAULT 0        COMMENT '变动前信用分',
    after_score  INT             NOT NULL DEFAULT 0        COMMENT '变动后信用分',
    change_type  TINYINT         NOT NULL DEFAULT 1        COMMENT '类型：1-逾期扣分 2-按时归还加分 3-缴清罚金恢复 4-预约违约扣分 5-管理员调整',
    reason       VARCHAR(200)    NOT NULL DEFAULT ''       COMMENT '变动原因描述',
    ref_id       INT             NULL     DEFAULT NULL     COMMENT '关联业务主键（borrow_id 或 reserve_id 或 penalty_id）',
    operator_id  INT             NULL     DEFAULT NULL     COMMENT '操作管理员ID，读者自助行为为 NULL',
    create_time  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '发生时间',
    PRIMARY KEY (log_id),
    KEY idx_credit_reader (reader_id, create_time),
    KEY idx_credit_type (change_type),
    CONSTRAINT fk_credit_reader FOREIGN KEY (reader_id) REFERENCES reader (reader_id) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '信用分流水表';

-- ---------------------------------------------------------------------
-- 8. op_log 管理员操作日志表
-- ---------------------------------------------------------------------
CREATE TABLE op_log (
    log_id      INT             NOT NULL AUTO_INCREMENT   COMMENT '日志ID，主键',
    admin_id    INT             NULL     DEFAULT NULL     COMMENT '管理员ID，外键 admin.admin_id',
    op_type     VARCHAR(30)     NOT NULL DEFAULT ''       COMMENT '操作类型，如 BOOK_ADD/BOOK_UPDATE/BORROW_AUDIT',
    op_desc     VARCHAR(500)    NOT NULL DEFAULT ''       COMMENT '操作描述',
    ip          VARCHAR(50)     NOT NULL DEFAULT ''       COMMENT '来源IP',
    create_time DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '操作时间',
    PRIMARY KEY (log_id),
    KEY idx_oplog_admin (admin_id, create_time),
    KEY idx_oplog_time (create_time),
    CONSTRAINT fk_oplog_admin FOREIGN KEY (admin_id) REFERENCES admin (admin_id) ON DELETE SET NULL ON UPDATE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '管理员操作日志表';

SET FOREIGN_KEY_CHECKS = 1;

-- =====================================================================
-- 初始数据
-- =====================================================================

-- 管理员 2 个：1 超级管理员 + 1 普通管理员  密码均为 admin123
INSERT INTO admin (username, password, real_name, phone, role, status) VALUES
('admin',  MD5('admin123'), '超级管理员', '13800000001', 0, 1),
('admin2', MD5('admin123'), '张管理员',   '13800000002', 1, 1);

-- 读者 5 个  密码均为 123456
INSERT INTO reader (card_no, username, password, real_name, gender, phone, email, reader_type, credit_score, max_borrow, status) VALUES
('R20250001', 'reader01', MD5('123456'), '王小明', 1, '13900000001', 'reader01@lib.edu.cn', 1, 100, 5, 1),
('R20250002', 'reader02', MD5('123456'), '李静',   0, '13900000002', 'reader02@lib.edu.cn', 1,  95, 5, 1),
('R20250003', 'reader03', MD5('123456'), '赵腾',   1, '13900000003', 'reader03@lib.edu.cn', 1,  88, 5, 1),
('R20250004', 'reader04', MD5('123456'), '孙雅琴', 0, '13900000004', 'reader04@lib.edu.cn', 2,  70, 8, 1),
('R20250005', 'reader05', MD5('123456'), '周浩然', 1, '13900000005', 'reader05@lib.edu.cn', 1,  55, 3, 0);

-- 读者默认头像：按性别分配（与 migration_V4_reader_avatar.sql 路径保持一致）
UPDATE reader SET avatar = CASE gender WHEN 1 THEN '/static/img/avatar-male.png' ELSE '/static/img/avatar-female.png' END
WHERE avatar = '';

-- 兼容早期版本：把旧的 .svg 默认头像换成圆形 PNG（重复导入也安全）
UPDATE reader SET avatar = '/static/img/avatar-male.png' WHERE avatar = '/static/img/avatar-male.svg';
UPDATE reader SET avatar = '/static/img/avatar-female.png' WHERE avatar = '/static/img/avatar-female.svg';

-- 图书 30 本
INSERT INTO book (isbn, title, author, publisher, publish_date, category_name, price, location, total_count, available_count, summary) VALUES
('9787115428028', '深入理解计算机系统（原书第3版）', 'Randal E. Bryant', '机械工业出版社', '2016-11-01', '计算机', 139.00, 'A-01-01', 4, 2, '从程序员视角讲解计算机系统的经典教材'),
('9787111544937', '深入理解Java虚拟机（第2版）', '周志明', '机械工业出版社', '2016-09-01', '计算机',  79.00, 'A-01-02', 5, 3, 'JVM 内存模型、类加载与性能调优'),
('9787115546081', 'Java核心技术 卷I', 'Cay S. Horstmann', '人民邮电出版社', '2021-01-01', '计算机', 149.00, 'A-01-03', 3, 1, 'Java SE 基础与面向对象编程'),
('9787121374425', '阿里巴巴Java开发手册', '杨冠宝', '电子工业出版社', '2020-04-01', '计算机',  59.00, 'A-01-04', 6, 6, 'Java 工程规范与编码约定'),
('9787115473370', 'MySQL必知必会', 'Ben Forta', '人民邮电出版社', '2009-01-01', '计算机',  49.00, 'A-02-01', 5, 2, 'SQL 入门与常用查询'),
('9787111213826', '代码大全（第2版）', 'Steve McConnell', '电子工业出版社', '2006-03-01', '计算机', 128.00, 'A-02-02', 2, 1, '软件构建的实践指南'),
('9787115543578', '图解HTTP', '上野宣', '人民邮电出版社', '2014-04-01', '计算机',  49.00, 'A-02-03', 4, 4, 'HTTP 协议图解入门'),
('9787508673707', '人类简史', '尤瓦尔·赫拉利', '中信出版社', '2017-02-01', '历史',  68.00, 'B-01-01', 3, 2, '从动物到上帝的人类发展史'),
('9787544270878', '万历十五年', '黄仁宇', '南海出版公司', '2015-08-01', '历史',  39.50, 'B-01-02', 2, 2, '明代政治与社会的切片式叙述'),
('9787020002207', '红楼梦', '曹雪芹', '人民文学出版社', '1996-12-01', '文学',  59.70, 'B-02-01', 5, 3, '中国古典四大名著之一'),
('9787020024759', '三国演义', '罗贯中', '人民文学出版社', '1998-05-01', '文学',  39.50, 'B-02-02', 4, 4, '中国古典四大名著之一'),
('9787532776306', '活着', '余华', '上海文艺出版社', '2017-06-01', '文学',  45.00, 'B-02-03', 6, 2, '一个普通人一生的坚韧'),
('9787536692930', '三体', '刘慈欣', '重庆出版社', '2008-01-01', '文学',  23.00, 'B-02-04', 8, 1, '中国科幻长篇小说代表作'),
('9787530216781', '平凡的世界', '路遥', '北京十月文艺出版社', '2017-04-01', '文学', 108.00, 'B-03-01', 3, 3, '中国当代现实主义长篇小说'),
('9787542617253', '国富论', '亚当·斯密', '上海三联书店', '2009-03-01', '经济',  88.00, 'C-01-01', 2, 2, '古典经济学奠基之作'),
('9787508633558', '经济解释', '张五常', '中信出版社', '2012-01-01', '经济',  78.00, 'C-01-02', 2, 1, '制度经济学的通俗阐释'),
('9787111213833', '经济学原理（第4版）', 'N.格里高利·曼昆', '机械工业出版社', '2007-05-01', '经济', 108.00, 'C-01-03', 3, 2, '微观与宏观经济学入门教材'),
('9787115373991', '数学之美（第2版）', '吴军', '人民邮电出版社', '2014-11-01', '科普',  49.00, 'D-01-01', 4, 3, '搜索引擎与自然语言处理中的数学'),
('9787535732330', '时间简史', '史蒂芬·霍金', '湖南科学技术出版社', '2010-04-01', '科普',  45.00, 'D-01-02', 5, 5, '宇宙起源与黑洞科普读物'),
('9787115440853', '人工智能：一种现代的方法', 'Stuart Russell', '人民邮电出版社', '2013-06-01', '科普', 168.00, 'D-01-03', 2, 1, '人工智能领域的体系化教材'),
('9787121301322', '计算机网络（第7版）', '谢希仁', '电子工业出版社', '2017-01-01', '计算机',  49.00, 'A-03-01', 6, 4, '计算机网络分层体系与协议'),
('9787111548072', '操作系统概念', 'Abraham Silberschatz', '机械工业出版社', '2018-03-01', '计算机',  89.00, 'A-03-02', 3, 2, '进程、内存与文件系统原理'),
('9787111218845', '算法导论（原书第3版）', 'Thomas H. Cormen', '机械工业出版社', '2013-01-01', '计算机', 128.00, 'A-03-03', 4, 2, '算法设计与分析的权威教材'),
('9787121310928', 'Vue.js实战', '梁灏', '电子工业出版社', '2017-07-01', '计算机',  79.00, 'A-04-01', 3, 3, 'Vue 组件化开发实践'),
('9787121295102', 'Spring实战（第4版）', 'Craig Walls', '电子工业出版社', '2016-04-01', '计算机',  89.00, 'A-04-02', 3, 2, 'Spring IoC 与 AOP 应用指南'),
('9787040406641', '数据库系统概论（第5版）', '王珊', '高等教育出版社', '2014-09-01', '计算机',  43.00, 'A-04-03', 8, 5, '关系模型、SQL 与数据库设计'),
('9787508647357', '学会提问', 'Neil Browne', '机械工业出版社', '2019-04-01', '社科',  45.00, 'E-01-01', 3, 3, '批判性思维训练读本'),
('9787115362780', '影响力', 'Robert B. Cialdini', '万卷出版公司', '2010-09-01', '社科',  45.00, 'E-01-02', 2, 2, '说服心理学的六大原则'),
('9787544253994', '解忧杂货店', '东野圭吾', '南海出版公司', '2014-05-01', '文学',  39.50, 'B-03-02', 4, 2, '温暖治愈的日本推理小说'),
('9787544258609', '白夜行', '东野圭吾', '南海出版公司', '2013-01-01', '文学',  39.50, 'B-03-03', 3, 1, '日本社会派推理长篇');
