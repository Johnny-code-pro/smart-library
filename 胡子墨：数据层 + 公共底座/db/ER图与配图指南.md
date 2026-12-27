# 系统 ER 图与论文配图指南

> 用途：论文第 3 章「数据库设计」配图与字段说明。
> 文末给出免费画图工具清单（含 GitHub 地址），能导出 300dpi 图片直接贴进 Word。

---

## 一、系统 E-R 图（Mermaid 源码，可在线渲染）

把下面代码块粘贴到 <https://mermaid.live> 即可出图，或 VS Code 装 Mermaid 插件预览。

```mermaid
erDiagram
    READER ||--o{ BORROW : "借阅 1:N"
    BOOK   ||--o{ BORROW : "被借 1:N"
    ADMIN  ||--o{ BORROW : "经办 1:N"
    READER ||--o{ RESERVATION : "预约 1:N"
    BOOK   ||--o{ RESERVATION : "被预约 1:N"
    READER ||--o{ PENALTY : "产生罚金 1:N"
    BORROW ||--o{ PENALTY : "关联罚金 1:N"
    READER ||--o{ CREDIT_LOG : "信用流水 1:N"
    ADMIN  ||--o{ OP_LOG : "操作日志 1:N"

    READER {
        int reader_id PK
        varchar card_no UK
        varchar username UK
        char password
        varchar real_name
        varchar college
        tinyint gender
        varchar phone
        varchar email
        tinyint reader_type
        int credit_score
        int max_borrow
        tinyint status
        datetime register_time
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
        varchar summary
        tinyint status
    }
    ADMIN {
        int admin_id PK
        varchar username UK
        char password
        varchar real_name
        varchar phone
        tinyint role
        tinyint status
        datetime last_login_time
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
        datetime reserve_time
        datetime expire_time
        int queue_no
        tinyint status
        datetime notify_time
        datetime cancel_time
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
        varchar reason
        int ref_id
        int operator_id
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

---

## 二、实体属性图（论文 3.2.1 每个实体一张）

论文要求每个实体一张「矩形 + 椭圆属性 + 主键加下划线」的 Chen 记法图。
用 draw.io 画，8 个实体对应 8 张图。下表是每张图要画的属性，直接照抄。

| 实体 | 主键（下划线） | 需画的属性 |
|---|---|---|
| 读者 | reader_id | card_no、username、password、real_name、college、gender、phone、email、reader_type、credit_score、max_borrow、status、register_time |
| 图书 | book_id | isbn、title、author、publisher、publish_date、category_name、price、location、total_count、available_count、cover_path、summary、status |
| 管理员 | admin_id | username、password、real_name、phone、role、status、last_login_time |
| 借阅记录 | borrow_id | reader_id、book_id、borrow_time、due_time、return_time、renew_count、status、penalty_amount、penalty_paid、operator_id |
| 预约记录 | reserve_id | reader_id、book_id、reserve_time、expire_time、queue_no、status、notify_time、cancel_time |
| 罚金 | penalty_id | reader_id、borrow_id、penalty_type、overdue_days、daily_rate、amount、paid_status、paid_time |
| 信用流水 | log_id | reader_id、change_score、before_score、after_score、change_type、reason、ref_id、operator_id |
| 操作日志 | log_id | admin_id、op_type、op_desc、ip、create_time |

---

## 三、联系说明（论文正文可直接引用）

1. **读者—借阅（1:N）**：一位读者可产生多条借阅记录。`borrow.reader_id` 外键，
   删除策略 `RESTRICT`，有借阅记录的读者不可删除。
2. **图书—借阅（1:N）**：一种图书可被反复借阅。`borrow.book_id` 外键，同样 `RESTRICT`。
3. **管理员—借阅（1:N，可空）**：柜台代借时登记经办人；管理员删除后 `operator_id`
   置空（`SET NULL`），借阅历史保留。
4. **读者—预约（1:N）**：预约以 `queue_no` 表示排队位置，
   同一读者同一图书仅允许 1 条有效预约（业务层校验）。
5. **图书—预约（1:N）**：一本书的等待队列按 `queue_no` 升序出队。
6. **读者—罚金（1:N）**：罚金按笔记录，支持逐笔缴纳（`paid_status`）。
7. **借阅—罚金（1:N，可空）**：一条借阅可能先后产生逾期罚金与污损罚金；
   借阅被删时罚金保留（`SET NULL`）用于审计。
8. **读者—信用流水（1:N）**：只增不改，`before_score / after_score` 形成可追溯轨迹。
9. **管理员—操作日志（1:N，可空）**：后台写操作全部留痕，管理员删除后日志保留。

---

## 四、画图工具清单（全部免费，附 GitHub）

### 4.1 ER 图 / 系统图

| 工具 | 地址 | 特点 | 建议用途 |
|---|---|---|---|
| **draw.io（diagrams.net）** | github.com/jgraph/drawio | 开源、可离线、导出 PNG/SVG/PDF，自带 ER 与 UML 图形库 | **论文配图首选**，画 8 张实体属性图 |
| **Mermaid** | github.com/mermaid-js/mermaid | 纯文本画图，改一行就改图 | 本项目 ER 图与流程图已用它 |
| **dbdiagram.io** | dbdiagram.io | 写 DBML 自动出 ER 图，可导出 PNG/PDF | 快速出一张整体 ER 图 |
| **DBeaver** | github.com/dbeaver/dbeaver | 连上 MySQL 一键「逆向生成 ER 图」 | **最省事**：8 张表自动排好含主外键 |
| **MySQL Workbench** | 官网免费版 | Database → Reverse Engineer 自动生成 ER 图 | 同上，无需额外装 DBeaver |
| **PlantUML** | github.com/plantuml/plantuml | 文本画 ER / 用例 / 时序图，IDEA 有插件 | 图多时统一风格 |

> 最省事路线：**DBeaver 连库 → 右键 smart_library → ER Diagram → 导出 PNG**，
> 主外键连线自动生成，8 张表一次出图。

### 4.2 鼠标指针 / 屏幕演示（答辩录屏、投屏讲解）

| 工具 | 地址 | 用途 |
|---|---|---|
| **ZoomIt**（微软 Sysinternals） | learn.microsoft.com/sysinternals/downloads/zoomit | **答辩首选**：Ctrl+1 放大屏幕、Ctrl+2 画笔标注、Ctrl+3 倒计时；免费、免安装 |
| **Carnac** | github.com/Code52/carnac | 屏幕角落实时显示按键与鼠标动作，录教程好用 |
| **PointerFocus** | pointerfocus.com | 点击时高亮光圈，投屏时观众看得清 |
| **ScreenBrush** | github.com/ulrikdamm/ScreenBrush | 开源屏幕标注（macOS） |
| **Presentify** | presentify.compzets.com | 画笔与聚光灯（macOS） |

### 4.3 用例图 / 功能模块图 / 业务流程图

| 工具 | 说明 |
|---|---|
| draw.io | 自带 UML 用例图、组件图模板 |
| StarUML | 免费版够用，UML 规范 |
| ProcessOn（在线） | 中文界面、模板多，免费额度够写一份报告 |

---

## 五、本项目已有的图与素材

| 内容 | 位置 | 说明 |
|---|---|---|
| 系统 E-R 图 | 本文件第一节 | Mermaid 源码，粘贴到 mermaid.live 即出图 |
| 8 张表完整字段清单 | `db/ER.md` | 含类型、约束、索引、外键策略 |
| A09 四条报表 SQL | `db/A09_报表SQL.md` | 论文第 4 章可引用 |
| 功能模块划分 | `代码完整性清单.md` | 8 实体 / 9 DAO / 3 Filter 的层次说明 |
| 系统架构图 | 建议用 draw.io 画四层 | 浏览器 → nginx（可选）→ Tomcat → MySQL |

### 架构图绘制要点（画的时候照这个摆）

```
┌─────────────┐   HTTP/HTTPS   ┌──────────────┐   JDBC   ┌────────────┐
│  浏览器      │ ─────────────► │ Tomcat 9     │ ───────► │ MySQL 8    │
│ JSP+JSTL    │ ◄───────────── │ Servlet      │ ◄─────── │ 8 张表     │
└─────────────┘                │ Service      │          └────────────┘
                               │ DAO          │
                               └──────────────┘
                      ▲
                      │ Filter 链：编码 → 登录鉴权 → 管理员权限
```

论文 3.1 可配这张四层图，说明 View（JSP）/ Controller（Servlet）/ Service / DAO 的调用方向，
并标注 Filter 拦截与 Session 会话管理的位置。
