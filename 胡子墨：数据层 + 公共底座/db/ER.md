# 数据库设计：ER 图与字段清单

库名 `smart_library`，MySQL 8.0.16+，字符集 `utf8mb4`，引擎 InnoDB，全部表带主键与外键约束。

## 1. ER 图

```mermaid
erDiagram
    READER ||--o{ BORROW : "借阅"
    BOOK   ||--o{ BORROW : "被借"
    ADMIN  ||--o{ BORROW : "办理"
    READER ||--o{ RESERVATION : "预约"
    BOOK   ||--o{ RESERVATION : "被预约"
    READER ||--o{ PENALTY : "产生"
    BORROW ||--o{ PENALTY : "关联"
    READER ||--o{ CREDIT_LOG : "信用流水"
    ADMIN  ||--o{ OP_LOG : "操作日志"

    READER {
        int reader_id PK
        varchar card_no UK
        varchar username UK
        char password
        varchar real_name
        tinyint gender
        varchar phone
        varchar email
        tinyint reader_type
        int credit_score
        int max_borrow
        tinyint status
    }
    BOOK {
        int book_id PK
        varchar isbn UK
        varchar title
        varchar author
        varchar publisher
        date publish_date
        varchar category_name
        decimal price
        varchar location
        int total_count
        int available_count
        varchar cover_path
        tinyint status
    }
    ADMIN {
        int admin_id PK
        varchar username UK
        char password
        varchar real_name
        tinyint role
        tinyint status
    }
    BORROW {
        int borrow_id PK
        int reader_id FK
        int book_id FK
        datetime borrow_time
        datetime due_time
        datetime return_time
        tinyint renew_count
        tinyint status
        decimal penalty_amount
        tinyint penalty_paid
        int operator_id FK
    }
    RESERVATION {
        int reserve_id PK
        int reader_id FK
        int book_id FK
        int queue_no
        tinyint status
        datetime expire_time
    }
    PENALTY {
        int penalty_id PK
        int reader_id FK
        int borrow_id FK
        tinyint penalty_type
        int overdue_days
        decimal daily_rate
        decimal amount
        tinyint paid_status
        datetime paid_time
    }
    CREDIT_LOG {
        int log_id PK
        int reader_id FK
        int change_score
        int before_score
        int after_score
        tinyint change_type
        int ref_id
    }
    OP_LOG {
        int log_id PK
        int admin_id FK
        varchar op_type
        varchar op_desc
        varchar ip
        datetime create_time
    }
```

关系口径：读者/图书与借阅、预约均为 1:N；借阅与罚金 1:N（一条借阅可产生逾期 + 污损两笔）；信用流水、操作日志为只增表，仅挂 1:N 外键。

## 2. 字段清单

### admin 管理员表
| 列名 | 类型 | 允许空 | 默认 | 说明 |
|---|---|---|---|---|
| admin_id | INT AI | 否 | - | 主键 |
| username | VARCHAR(50) | 否 | - | 登录名，唯一 |
| password | CHAR(32) | 否 | - | MD5(明文) |
| real_name | VARCHAR(50) | 否 | '' | 真实姓名 |
| phone | VARCHAR(20) | 否 | '' | 联系电话 |
| role | TINYINT | 否 | 1 | 0-超级管理员 1-普通管理员 |
| status | TINYINT | 否 | 1 | 1-启用 0-禁用 |
| create_time | DATETIME | 否 | CURRENT_TIMESTAMP | 创建时间 |
| last_login_time | DATETIME | 是 | NULL | 最后登录时间 |

### reader 读者表
| 列名 | 类型 | 允许空 | 默认 | 说明 |
|---|---|---|---|---|
| reader_id | INT AI | 否 | - | 主键 |
| card_no | VARCHAR(20) | 否 | - | 借书证号，唯一 |
| username | VARCHAR(50) | 否 | - | 登录名，唯一 |
| password | CHAR(32) | 否 | - | MD5(明文) |
| real_name | VARCHAR(50) | 否 | - | 真实姓名 |
| college | VARCHAR(50) | 否 | '' | 所属学院，注册与读者管理检索用 |
| gender | TINYINT | 否 | 1 | 1-男 0-女 |
| phone | VARCHAR(20) | 否 | '' | 手机号 |
| email | VARCHAR(100) | 否 | '' | 邮箱 |
| reader_type | TINYINT | 否 | 1 | 1-学生 2-教师 3-校外 |
| credit_score | INT | 否 | 100 | 信用分 0-100 |
| max_borrow | INT | 否 | 5 | 同时可借册数上限 |
| status | TINYINT | 否 | 1 | 1-正常 0-冻结 |
| register_time | DATETIME | 否 | CURRENT_TIMESTAMP | 注册时间 |
| update_time | DATETIME | 否 | 自动更新 | 更新时间 |

### book 图书表
| 列名 | 类型 | 允许空 | 默认 | 说明 |
|---|---|---|---|---|
| book_id | INT AI | 否 | - | 主键 |
| isbn | VARCHAR(20) | 否 | - | ISBN，唯一 |
| title | VARCHAR(200) | 否 | - | 书名 |
| author | VARCHAR(100) | 否 | '' | 作者 |
| publisher | VARCHAR(100) | 否 | '' | 出版社 |
| publish_date | DATE | 是 | NULL | 出版日期 |
| category_name | VARCHAR(50) | 否 | '' | 分类名称（不单设分类表） |
| price | DECIMAL(10,2) | 否 | 0.00 | 定价 |
| location | VARCHAR(50) | 否 | '' | 馆藏位置 A-01-01 |
| total_count | INT | 否 | 1 | 馆藏总册数 |
| available_count | INT | 否 | 1 | 可借册数 |
| cover_path | VARCHAR(255) | 否 | '/upload/cover/default.jpg' | 封面相对路径 |
| summary | VARCHAR(500) | 否 | '' | 简介 |
| status | TINYINT | 否 | 1 | 1-上架 0-下架 |
| create_time | DATETIME | 否 | CURRENT_TIMESTAMP | 入库时间 |
| update_time | DATETIME | 否 | 自动更新 | 更新时间 |

### borrow 借阅记录表
| 列名 | 类型 | 允许空 | 默认 | 说明 |
|---|---|---|---|---|
| borrow_id | INT AI | 否 | - | 主键 |
| reader_id | INT | 否 | - | FK → reader.reader_id |
| book_id | INT | 否 | - | FK → book.book_id |
| borrow_time | DATETIME | 否 | - | 借出时间 |
| due_time | DATETIME | 否 | - | 应还时间 |
| return_time | DATETIME | 是 | NULL | 实际归还时间 |
| renew_count | TINYINT | 否 | 0 | 已续借次数 |
| status | TINYINT | 否 | 0 | 0-借出 1-已还 2-逾期 |
| penalty_amount | DECIMAL(10,2) | 否 | 0.00 | 本条罚金 |
| penalty_paid | TINYINT | 否 | 0 | 0-未缴 1-已缴 |
| operator_id | INT | 是 | NULL | FK → admin.admin_id |
| remark | VARCHAR(200) | 否 | '' | 备注 |
| create_time / update_time | DATETIME | 否 | CURRENT_TIMESTAMP | 审计字段 |

### reservation 预约记录表
| 列名 | 类型 | 允许空 | 默认 | 说明 |
|---|---|---|---|---|
| reserve_id | INT AI | 否 | - | 主键 |
| reader_id | INT | 否 | - | FK → reader |
| book_id | INT | 否 | - | FK → book |
| reserve_time | DATETIME | 否 | - | 预约时间 |
| expire_time | DATETIME | 是 | NULL | 保留截止时间 |
| queue_no | INT | 否 | 0 | 排队序号，1 队首 |
| status | TINYINT | 否 | 0 | 0-排队中 1-已通知可取 2-已取书 3-已取消 4-已过期 |
| notify_time | DATETIME | 是 | NULL | 到书通知时间 |
| cancel_time | DATETIME | 是 | NULL | 取消/失效时间 |
| remark | VARCHAR(200) | 否 | '' | 备注 |
| create_time / update_time | DATETIME | 否 | CURRENT_TIMESTAMP | 审计字段 |

### penalty 罚金表
| 列名 | 类型 | 允许空 | 默认 | 说明 |
|---|---|---|---|---|
| penalty_id | INT AI | 否 | - | 主键 |
| reader_id | INT | 否 | - | FK → reader |
| borrow_id | INT | 是 | NULL | FK → borrow |
| penalty_type | TINYINT | 否 | 1 | 1-逾期 2-污损 3-丢失 |
| overdue_days | INT | 否 | 0 | 逾期天数 |
| daily_rate | DECIMAL(10,2) | 否 | 0.00 | 结算时的每日单价（阶梯快照） |
| amount | DECIMAL(10,2) | 否 | 0.00 | 金额 |
| paid_status | TINYINT | 否 | 0 | 0-未缴 1-已缴 |
| paid_time | DATETIME | 是 | NULL | 缴费时间 |
| remark | VARCHAR(200) | 否 | '' | 备注 |
| create_time | DATETIME | 否 | CURRENT_TIMESTAMP | 创建时间 |

### credit_log 信用分流水表
| 列名 | 类型 | 允许空 | 默认 | 说明 |
|---|---|---|---|---|
| log_id | INT AI | 否 | - | 主键 |
| reader_id | INT | 否 | - | FK → reader |
| change_score | INT | 否 | 0 | 正加负扣 |
| before_score | INT | 否 | 0 | 变动前 |
| after_score | INT | 否 | 0 | 变动后 |
| change_type | TINYINT | 否 | 1 | 1-逾期扣分 2-按时归还加分 3-缴清罚金恢复 4-预约违约扣分 5-管理员调整 |
| reason | VARCHAR(200) | 否 | '' | 原因 |
| ref_id | INT | 是 | NULL | 关联业务主键 |
| operator_id | INT | 是 | NULL | 操作管理员，读者自触发为 NULL |
| create_time | DATETIME | 否 | CURRENT_TIMESTAMP | 发生时间 |

### op_log 管理员操作日志表
| 列名 | 类型 | 允许空 | 默认 | 说明 |
|---|---|---|---|---|
| log_id | INT AI | 否 | - | 主键 |
| admin_id | INT | 是 | NULL | FK → admin |
| op_type | VARCHAR(30) | 否 | '' | BOOK_ADD / BOOK_UPDATE / READER_FREEZE 等 |
| op_desc | VARCHAR(500) | 否 | '' | 描述 |
| ip | VARCHAR(50) | 否 | '' | 来源 IP |
| create_time | DATETIME | 否 | CURRENT_TIMESTAMP | 操作时间 |

## 3. 索引与外键

| 表 | 唯一键 | 普通索引 | 外键（删除策略） |
|---|---|---|---|
| admin | uk_admin_username | - | - |
| reader | uk_reader_card_no、uk_reader_username | status、credit_score、college | - |
| book | uk_book_isbn | title、category_name、status、available_count | - |
| borrow | - | reader_id、book_id、status、due_time、operator_id | fk_borrow_reader(RESTRICT)、fk_borrow_book(RESTRICT)、fk_borrow_operator(SET NULL) |
| reservation | - | reader_id、book_id、status、expire_time | fk_reserve_reader(RESTRICT)、fk_reserve_book(RESTRICT) |
| penalty | - | reader_id、borrow_id、paid_status | fk_penalty_reader(RESTRICT)、fk_penalty_borrow(SET NULL) |
| credit_log | - | (reader_id, create_time)、change_type | fk_credit_reader(RESTRICT) |
| op_log | - | (admin_id, create_time)、create_time | fk_oplog_admin(SET NULL) |

## 4. 需求追溯矩阵（F01-F10 → 表 → DAO）

| 编号 | 功能点（假设口径） | 涉及表 | 主要 DAO 方法 |
|---|---|---|---|
| F01 | 读者/管理员登录鉴权 | reader、admin | ReaderDao.findByUsername、AdminDao.findByUsername、AdminDao.updateLastLoginTime |
| F02 | 图书检索（关键字+分类+分页） | book | BookDao.findPage、count、findAllCategories |
| F03 | 借书 | book、borrow | BookDao.updateAvailableCount、BorrowDao.countBorrowing、findUnreturned、insert |
| F04 | 还书 | borrow、book、penalty、credit_log | BorrowDao.updateReturn、BookDao.updateAvailableCount、PenaltyDao.insert、CreditLogDao.insert |
| F05 | 续借 | borrow | BorrowDao.findById、updateRenew |
| F06 | 预约与取消 | reservation、book | ReservationDao.findActive、maxQueueNo、insert、updateStatus |
| F07 | 逾期判定与阶梯罚金 | borrow、penalty | BorrowDao.findOverdue、updateStatus、PenaltyDao.insert、sumUnpaid |
| F08 | 信用分与账户冻结 | reader、credit_log | ReaderDao.updateCreditScore、updateStatus、CreditLogDao.insert |
| F09 | 图书/读者/管理员管理（含封面上传） | book、reader、admin | 三个 Dao 的 insert/update/delete/findPage |
| F10 | 操作日志与统计 | op_log、borrow、penalty | OpLogDao.insert/findPage、BorrowDao.count、PenaltyDao.sumPaid |

## 5. 业务规则口径（假设项，待组内确认）

**逾期阶梯罚金（按结清时总逾期天数一次性套档）**
| 逾期天数 | 每日单价 | 说明 |
|---|---|---|
| 1-7 天 | 0.10 元/天 | 提醒期 |
| 8-30 天 | 0.20 元/天 | 常规期 |
| 31 天以上 | 0.50 元/天 | 严重逾期 |

单笔罚金上限 50.00 元；`penalty.daily_rate` 保存结算实际使用的单价，便于事后核对。

**信用分规则（初始 100，区间 0-100）**
| 事件 | 变动 |
|---|---|
| 逾期 1 天 | -2（单条借阅最多 -20） |
| 按时归还 | +2 |
| 缴清罚金 | +5 |
| 预约到书未取（过期） | -5 |
| 管理员手工调整 | 按输入值 |

信用分低于 60 由管理员在后台置 `reader.status = 0`（冻结），冻结后禁止借书与预约。

**借阅规则**：借期 30 天，续借 1 次、+15 天；可借册数取 `reader.max_borrow`；同一本书未还不可重复借。
