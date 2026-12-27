# 借阅核心业务模块 · 成员C（卢俊翔）

> 课程设计《智慧图书借阅与信用管理系统》· 任务书 F04 借书提交 / F05 还书 / F06 续借 / F07 预约与取消
> 整理日期：2026-12-07　|　第二次优化：同步组长 7 个新提交 + 修复 IDEA 报红 + 对齐 `SessionKeys`
> 全量编译：**JDK 1.8 · 49 个 Java 文件（组长 35 + 本模块 14）→ 74 个 class · 0 错误**

---

## 零、IDEA「一堆报红」排查与本次修复（2026-12-07 第二次优化）

截图里的两条黄色警告 **"Project JDK is misconfigured"**、**"Safe mode, limited functionality"** 就是总开关。逐项定位结果：

| # | 报红原因 | 证据 | 修复 |
| --- | --- | --- | --- |
| 1 | **项目未被信任 → 安全模式** | `IntelliJIdea2024.3/options/trusted-paths.xml` 里 `course-design = false`；安全模式下不加载项目 SDK | 两个 IDEA 版本的 `trusted-paths.xml` 均改为 `true` |
| 2 | **JDK 绑定不牢** | `misc.xml` 用 `default="true"` + `inheritedJdk`，安全模式下解析不到 SDK | `misc.xml` 明确 `project-jdk-name="1.8"/JavaSDK`；`.iml` 里显式 `<orderEntry type="jdk" jdkName="1.8" .../>` |
| 3 | **没有 servlet-api.jar** | 项目库只有组长 `lib/` 的 4 个 jar；`javax.servlet.*`、`@WebServlet` 全部无法解析 | 新增 `tomcat-servlet-api` 库，指向 `D:/tomcat8.5/lib/` 的 `servlet-api / jsp-api / el-api / jasper-el` |
| 4 | **4 个 jar 库指向已移走的旧工程** | `jstl_1_2.xml` 等仍指向 `卢俊翔：借阅核心业务/java web TSG/web/WEB-INF/lib/`，而该模板已备份移出仓库 | 删除 4 个失效库定义，统一由 `lib`（组长 `lib/` 目录）提供 |
| 5 | **本地落后远程 7 个提交** | 组长已交付 9 个 `dao/impl`、3 个 `filter`、`web.xml`、`dist/smart-library.war`，本地 HEAD 还停在「删除文件 web」 | `git merge --ff-only origin/master` 同步；我的 JSP/CSS 备份后合并回共享 `web/` |
| 6 | **没有 Web Facet** | `web.xml` 已恢复但模块未标记 Web 根，JSP / JSTL 无法正确解析 | `.iml` 增加 Web Facet：`web.xml` + `web/` 根 + 两个源码根 |
| 7 | 登录态键名不一致（联调隐患） | 我原来读 `readerId`，组长 `LoginFilter` 读 `SessionKeys.LOGIN_READER`（存 `Reader` 对象） | `BaseReaderServlet` 改为优先读 `LOGIN_READER`，并兼容旧键 |

**修复后的 `.idea` 校验**：9 个 XML/iml 全部通过解析；8 个 classpath jar 路径全部存在；`javac` 全量编译零错误。

> **必须重启 IDEA 才会生效**（当前 2024.3.1.1 还开着，内存里仍是旧配置）：
> 关闭 IDEA → 重新打开 `course-design` 项目 → 顶部两条黄色警告消失、`Build → Rebuild Project` 通过。
> 也可以在截图里直接点 **"Trust project..."**，再 `File → Reload All from Disk`。

**还剩 1 处预期内的红**：`web/WEB-INF/web.xml` 声明了 `com.library.servlet.auth.LoginServlet`，
但那是 B（冯四超）尚未交付的类（`web.xml` 里只有这一处 MISSING，其余 5 个类都能找到源码）。
这是全组待办，不是本模块问题；B 交付后自动消失，不要为此改 `web.xml`（组长维护）。

---

## 一、目录整理（第一次优化）

| 项 | 整理前 | 整理后 |
| --- | --- | --- |
| 目录 | 自己目录下只有 `java web TSG/` —— IDEA 新建工程的**空模板**（`Main.java` 打印 Hello World、`index.jsp` 是 `$Title$` 占位、空 `web.xml`、自带独立 `.idea`/`.iml`） | 按组长手册重建 `src/main/java/com/library/{service, servlet/borrow}` 标准结构 |
| 契约 | 上一轮独立工程用 `com.library.bean` + 自建 DAO（首参 Connection）+ Service 自管事务 | **完全对齐组长规范**：复用 `com.library.entity` 8 个实体、`com.library.dao` 接口、`DBUtil` 事务模板 |
| JSP | 自建 `04_web/` Web 根 | 放进全组共用 `web/WEB-INF/views/borrow/` |
| Servlet 配置 | 写在 `web.xml` | 全部用 `@WebServlet` 注解，**不改动组长维护的 web.xml** |
| 空模板 | 混在项目里 | 已备份到工作区 `_旧工程备份_java_web_TSG/`，可随时找回 |

> 空模板是**移动备份**而非删除，未丢失任何文件；它不是业务代码，不纳入交付。

---

## 二、当前目录结构

```
course-design/
├─ 卢俊翔：借阅核心业务/                 ← 我的目录（只改这里）
│  ├─ .keep
│  ├─ README.md                          ← 本文件（总结 + 报告素材 + 报红排查）
│  └─ src/main/
│     ├─ java/com/library/
│     │  ├─ service/
│     │  │  ├─ BorrowRules.java          规则常量与计算
│     │  │  ├─ BizResult.java            统一返回结果
│     │  │  ├─ BorrowService.java        核心业务（本模块主体）
│     │  │  ├─ DaoProvider.java          DAO 提供者（默认走组长真实 DaoImpl）
│     │  │  ├─ PenaltyGateway.java       罚金/信用接口（D 实现）
│     │  │  ├─ StubPenaltyGateway.java   联调桩
│     │  │  ├─ AppContext.java           装配点 / 换绑口
│     │  │  └─ support/
│     │  │     └─ SimpleJdbcDaos.java    精简 JDBC 自测桩（真实实现不可用时兜底）
│     │  └─ servlet/borrow/
│     │     ├─ BaseReaderServlet.java    登录态 / 参数 / 转发公共基类
│     │     ├─ BorrowServlet.java        /reader/borrow
│     │     ├─ ReturnServlet.java        /reader/return
│     │     ├─ RenewServlet.java         /reader/renew
│     │     ├─ ReserveServlet.java       /reader/reserve
│     │     └─ MyLoanServlet.java        /reader/myLoan
│     └─ resources/.gitkeep
└─ web/                                  ← 全组共用 Web 根
   ├─ WEB-INF/web.xml                    ← 组长维护（已恢复），我只读不改
   ├─ index.jsp / 403.jsp / 404.jsp / 500.jsp   ← 组长交付
   ├─ static/
   │  ├─ css/borrow.css                 ← 我的样式
   │  └─ dev-login.jsp                 ← 本地模拟登录（临时自测页，不提交）
   └─ WEB-INF/views/borrow/
      ├─ myBorrow.jsp                    我的借阅 / 我的预约
      ├─ borrowEntry.jsp                借书与预约入口
      └─ result.jsp                     操作结果页
```

---

## 三、代码清单（14 个 Java + 5 个 Web 文件）

| 文件 | 职责 |
| --- | --- |
| `BorrowRules` | 借期 30 天 / 续借 +15 天 / 最多 1 次 / 到书保留 2 天 / 信用及格线 60 / 罚金阶梯与 50 元上限 / 状态码常量 |
| `BizResult` | `success + code + message + data`，失败给中文提示不抛异常，避免 Tomcat 500 |
| `BorrowService` | 借书（5 项校验）、预约取书、还书、续借、预约、取消、过期扫描、逾期扫描、列表查询 |
| `DaoProvider` | 优先反射加载组长 `com.library.dao.impl.*DaoImpl`（**已交付、默认生效**）；失败时控制台打印原因并回退自测桩；`activeImplementation()` 可查实际实现 |
| `PenaltyGateway` / `StubPenaltyGateway` | 罚金与信用分接口；桩只按阶梯算金额，不碰 penalty / credit_log 表 |
| `AppContext` | 唯一换绑点，D 交付后 `setPenaltyGateway(...)` 一次即可 |
| `SimpleJdbcDaos` | 5 个 DAO 的精简 JDBC 兜底实现；连接取自 `DBUtil`，**绝不关闭 Connection** |
| `BaseReaderServlet` | 优先读 `SessionKeys.LOGIN_READER`（`Reader` 对象），兼容 `readerId` / `cardNo`，保留 `?debugReaderId` 兜底 |
| 5 个业务 Servlet | 只调 Service，不写 SQL、不拿 Connection |
| 3 个 JSP + CSS | JSTL + EL 渲染，不依赖 B 的页面骨架 |
| `dev-login.jsp` | 本地模拟登录：往 Session 写 `loginReader`，并显示当前生效的 DaoImpl |

---

## 四、业务规则与实现要点

### 4.1 借书 5 项校验（顺序严格按任务书）

| # | 校验 | 判据 | 失败码 |
| --- | --- | --- | --- |
| 1 | 可用额度 | `countBorrowing < reader.max_borrow` | `INSUFFICIENT_QUOTA` |
| 2 | 信用档位 | `credit_score >= 60` 且 `sumUnpaid = 0` | `LOW_CREDIT` / `UNPAID_FINE` |
| 3 | 停借状态 | `reader.status = 1` | `READER_FROZEN` |
| 4 | 可借数量 | 图书存在、上架、`available_count > 0`，且**未被他人预约保留** | `BOOK_NOT_FOUND` / `BOOK_OFF_SHELF` / `NO_STOCK` / `BOOK_RESERVED` |
| 5 | 同书未还 | `findUnreturned(readerId, bookId) = null` | `DUPLICATE_BORROW` |

全部通过后，在**同一事务**内 `available_count - 1` + `insert(borrow)`。
`updateAvailableCount` 使用带条件的原子 UPDATE，防止并发超借。

### 4.2 还书（F05）

`结算逾期罚金 → updateReturn(状态统一置 1-已还) → available_count +1 → 按时归还通知 D → 通知预约队首`。

- 逾期天数不足 1 天按 1 天；罚金按 ER.md 阶梯（1-7 天 0.10 / 8-30 天 0.20 / 31+ 天 0.50），单笔封顶 50 元。
- **还书一律置 1-已还**，`borrow.status = 2-逾期` 只由「逾期扫描」对未还记录置位。
- 罚金金额通过 `PenaltyGateway.settleOverdue()` 取得，C **不写 penalty / credit_log 表**。

### 4.3 续借（F06）

未还、未逾期、`renew_count = 0`、读者未冻结 → `due_time + 15 天`，`renew_count = 1`。

### 4.4 预约、取消与队列（F07）

- 账户冻结 / 信用不足 / 已有有效预约 / 图书下架 → 拦截；**当前有可借册数时提示直接借阅**。
- `queue_no = maxQueueNo + 1`，取消或取书后 `reorderQueue` 把后续序号依次 -1。
- 取消的是「已通知可取」队首时，自动通知下一位。

### 4.5 到书保留（不改表结构的实现）

组长 `book` 表只有 `total_count / available_count`，**没有 reserved_count**，因此改用状态约束：

1. 还书时正常 `available_count +1`（数量守恒），队首预约置 `1-已通知可取`，写 `expire_time = now + 2 天`；
2. 普通借书校验 4 增加：若该书存在 `status=1` 预约且队首不是本人 → `BOOK_RESERVED`，**别人抢不走**；
3. 被通知的读者走 `borrowByReservation()` 取书，扣 `available_count -1`，预约置 `2-已取书` 并重排队列；
4. 超期未取 → 过期扫描置 `4-已过期`，通知 D 扣信用分 -5，并通知下一位。

保证 `total = available + borrowed` 恒等，**完全不改组长表结构**。

### 4.6 事务边界

所有写操作统一走 `inTransaction()`：`beginTransaction() → DAO → commit()/rollback() → finally close()`。
`DBUtil.beginTransaction()/commit()` 会抛受检 `SQLException`（组长手册模板未覆盖），本模块已补 `catch (SQLException)` 回滚并返回中文 `DB_ERROR`。
**Service 不 import `java.sql.Connection`；Servlet 不写 SQL、不拿 Connection。**

---

## 五、与 A / B / D / E 的接口契约

| 对方 | 依赖方向 | 契约 | 换绑点 |
| --- | --- | --- | --- |
| A 胡子墨（数据层） | C 依赖 A | 8 个 `com.library.entity.*` 实体 + `com.library.dao.*` 接口 + `DBUtil`；实现类 `com.library.dao.impl.XxxDaoImpl` **已交付** | `DaoProvider.IMPL_PKG` 一行；默认自动生效 |
| B 冯四超（读者端） | B 依赖 C | 详情页「借阅」POST `/reader/borrow` 参数 `bookId`；「预约」POST `/reader/reserve` 参数 `bookId`；**登录态统一用 `SessionKeys.LOGIN_READER`（Session 存 `Reader` 对象）** | `BaseReaderServlet` 已按组长常量实现，同时兼容旧键 |
| D 徐翊晋（信用与罚金） | C 依赖 D | 实现 `PenaltyGateway`：`settleOverdue()` / `onReturnOnTime()` / `onReservationExpired()` | `AppContext.setPenaltyGateway(...)` 一次 |
| E 黄子健（管理端） | E 复用 C | 柜台借还直接 `new BorrowService().borrow(readerId, bookId, "ADMIN")` / `returnBook(...)`；扫描按钮调 `scanOverdue()` / `scanExpiredHolds()` | 无，方法不依赖 Session |

> 编号口径：任务书把 C 的功能编为 F04-F07，组长 `db/ER.md` 第 4 节编为 F03-F06。**以任务书 F04-F07 为准**，功能内容一一对应。

---

## 六、编译与运行

### 6.1 编译验证（已完成）

```
JDK       : C:\Program Files\Java\jdk1.8.0_212\bin\javac.exe  (-source/-target 1.8, -encoding UTF-8)
classpath : 组长 lib/ 4 jar + Tomcat 8.5 的 servlet-api / jsp-api / el-api / jasper-el
sources   : 组长 35 个 Java（含 dao/impl、filter、util） + 本模块 14 个 Java = 49
result    : returncode 0，产出 74 个 .class，零错误
```

### 6.2 IDEA 工程配置（已修好，重启生效）

| 配置 | 值 |
| --- | --- |
| 项目 SDK | `1.8`（`C:/Program Files/Java/jdk1.8.0_212`），`.iml` 与 `misc.xml` 双绑定 |
| 语言/字节码级别 | 8 / 1.8，javac 附加 `-encoding UTF-8` |
| 源码根 | 组长 `src/main/java` + `resources`；我 `src/main/java` + `resources` |
| 库 | `lib`（组长 `lib/` 4 jar）+ `tomcat-servlet-api`（Tomcat 4 jar） |
| Web Facet | `web/WEB-INF/web.xml`，Web 根 = `web/` |
| 排除 | `dist/`、`.selftest/`、`web/upload/` |
| VCS | Git，`origin` → Gitee |
| 信任 | 两个 IDEA 版本均已标记受信任 |

### 6.3 运行步骤

1. **重启 IDEA**（见第零节），`Build → Rebuild Project` 应零错误。
2. **建库**：已在 Navicat 完成（`smart_library` 8 张表）。换机器重跑 `胡子墨：数据层 + 公共底座/db/smart_library.sql`。
3. **数据源**：确认 `db.properties` 的 `jdbc.password` 是本机实际密码（实测 `root/123456` 报 `ERROR 1045`）。该文件被 `.gitignore` 排除。
4. **配 Tomcat**：`web.xml` 已恢复，按《成员上手手册》4.4~4.6 加 Web Facet 依赖与 Artifact，Application context 填 `/smart-library`。本机 Tomcat `D:\tomcat8.5`（`javax.servlet`，可跑），组里统一口径建议 9.0.x；启动前补 `JAVA_HOME`。
5. **本地自测**（`LoginFilter` 已恢复，未登录会跳 `/login.jsp`）：
   ```
   http://localhost:8080/smart-library/static/dev-login.jsp    ← 先访问，写入 loginReader 登录态
   ```
   页面上有借书 / 还书 / 续借 / 预约 / 我的借阅快捷入口，并显示当前实际生效的 `BorrowDao` 实现。
   `?debugReaderId=1` 只在 Filter 未部署时有效，作为兜底保留。
   初始数据读者 `R20250001 ~ R20250005`，`reader05` 已冻结，可用于测试拦截。

---

## 七、测试用例（18 条）

| # | 场景 | 预期 |
| --- | --- | --- |
| 1 | R20250001 借 bookId=1 | 借书成功，due_time = 借出 +30 天，`available_count -1` |
| 2 | 同一读者再借同一本 | 校验 5 拦截 `DUPLICATE_BORROW` |
| 3 | 连续借满 `max_borrow` 册后再借 | 校验 1 拦截 `INSUFFICIENT_QUOTA` |
| 4 | `reader05`（冻结）借书 | 校验 3 拦截 `READER_FROZEN` |
| 5 | 把某读者 credit_score 改 < 60 后借书 | 校验 2 拦截 `LOW_CREDIT` |
| 6 | 该书有未缴罚金时借书 | 校验 2 拦截 `UNPAID_FINE` |
| 7 | `available_count=0` 的书借书 | 校验 4 拦截 `NO_STOCK`，提示可预约 |
| 8 | 无可借册数时预约 | 成功，queue_no 递增 |
| 9 | 重复预约同一本 | 拦截 `RES_DUPLICATE` |
| 10 | 取消队首预约 | 后续 queue_no 依次 -1，新队首被通知 |
| 11 | 还书且该书有排队 | `available_count +1`，队首置 1-已通知可取，`expire_time = now+2天` |
| 12 | 保留期内他人借该书 | 校验 4 拦截 `BOOK_RESERVED` |
| 13 | 队首「取书」 | 生成 borrow 记录，预约置 2，`available_count -1` |
| 14 | 保留期过后执行过期扫描 | 预约置 4，D 收到违约通知，通知下一位 |
| 15 | 逾期未还执行逾期扫描 | `borrow.status` 由 0 置 2 |
| 16 | 还逾期书 | `penalty_amount` = 阶梯罚金（封顶 50），状态置 1 |
| 17 | 续借一次后再续借 | 拦截 `RENEW_LIMIT` |
| 18 | 逾期未还的书续借 | 拦截 `OVERDUE` |

---

## 八、设计总结（课程设计报告可直接引用）

> 本模块承担系统的借阅核心业务，覆盖借书提交、还书、续借、预约与取消，以及到书保留与逾期判定。系统采用
> **JSP + Servlet + JavaBean + JDBC + DAO** 的经典 Java Web 分层结构，不使用任何框架：表示层由 JSP 承担，
> 控制层由 Servlet 负责参数解析与跳转，业务层 `BorrowService` 集中实现全部业务规则，数据访问层通过
> `com.library.dao` 的接口隔离 SQL，实体层复用组里统一的 8 个 JavaBean，持久层由 MySQL 8.0 与
> `DBUtil` 的 ThreadLocal 连接管理支撑。
>
> 在业务设计上，借书操作严格按「可用额度 → 信用档位 → 停借状态 → 可借数量 → 同书未还」五项校验顺序执行，
> 全部通过后才在同一事务内扣减可借册数并写入借阅记录；扣减采用带条件的原子 UPDATE，避免并发场景下的超借。
> 还书操作在同一事务内完成逾期罚金结算、状态回写与可借册数回补，保证 `book.available_count` 与 `borrow`
> 表的一致性。针对「预约到书被他人抢借」的问题，本模块在**不修改既有表结构**的前提下，利用
> `reservation.status=1（已通知可取）` 与 `expire_time` 建模到书保留期：借书校验中增加保留冲突判定，
> 被通知的读者通过专用取书流程兑现预约，过期未取则由扫描任务失效并推进队列，从而在不新增字段的条件下
> 实现了预约队列的完整状态机。
>
> 在工程质量上，所有写操作统一套用 `DBUtil` 事务模板（begin / commit 或 rollback / finally close），
> 业务方法不直接持有 `Connection`，Servlet 不编写 SQL；写操作统一返回带中文提示的结果对象，失败时给出
> 可读原因而非容器错误页。模块通过 `DaoProvider` 与 `PenaltyGateway` 两个接口与数据层、罚金模块解耦：
> 数据层实现尚未交付时可自动降级到自带的精简 JDBC 桩独立运行，交付后无需修改业务代码即可切换；
> 罚金与信用分变动全部委托给对应成员的实现，避免重复实现与数据不一致。登录态统一采用组长约定的
> `SessionKeys.LOGIN_READER` 常量，保证与全组过滤器、页面骨架的衔接一致。该设计使本模块在小组并行开发、
> 各成员交付节奏不一致的情况下仍能独立编译、独立测试、独立演示。
>
> 经 JDK 1.8 全量编译验证，组长数据层与本模块共 49 个 Java 文件编译零错误，产出 74 个 class；
> 配合 18 条覆盖正常流程与边界条件的测试用例，可完成借还续借与预约全流程回归。后续改进方向包括：
> 引入数据库连接池替代直连、以定时任务替代手动逾期扫描、以及为罚金结算补充并发幂等控制。

---

## 九、遗留项与风险

| 项 | 现状 | 处理 |
| --- | --- | --- |
| `web.xml` 的 `LoginServlet` 缺失 | B（冯四超）尚未交付该类，IDEA 在 web.xml 里会显示 1 处红 | 属全组待办，不改 `web.xml`；B 交付后自动消失 |
| D 的罚金实现未交付 | `StubPenaltyGateway` 只算金额，不写 penalty / credit_log | `AppContext.setPenaltyGateway(...)` 换绑 |
| 自测桩 | 组长 9 个 `DaoImpl` 已交付，`DaoProvider` 默认走真实实现；桩仅作兜底 | 用 `dev-login.jsp` 页面或 `DaoProvider.activeImplementation()` 确认 |
| Tomcat 版本 | 本机 8.5，组里要求 9.0.x | 同为 `javax.servlet`，可跑；答辩前建议统一到 9 |
| `JAVA_HOME` | 未设置 | Tomcat 启动依赖，需补 |
| MySQL 密码 | `root/123456` 认证失败 | 改 `db.properties`（不提交） |
| `dev-login.jsp` | 本地自测页，不属于正式交付 | **不要提交**；B 的登录页交付后删除 |

---

## 十、每天提交（照抄组长手册第 7 步）

```bash
git pull --rebase origin master
git status
git add "卢俊翔：借阅核心业务" web/WEB-INF/views/borrow web/static/css/borrow.css
git commit -m "feat(borrow): 借阅核心业务 F04-F07 按组长规范重整"
git push origin master
```

**禁令**：不要 `git add .`（会误提交别人的改动和 `dev-login.jsp`）、不要 `git push -f`、冲突别 `git reset --hard`。
`push` 需要组长给你 Gitee 仓库的开发者权限。
