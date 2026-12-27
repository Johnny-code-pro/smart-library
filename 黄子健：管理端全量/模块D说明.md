# 模块 D（管理端）实现说明 · 黄子健

> 最后更新：2026-12-08（补 A04 藏量与遗失/报损）　本地分支 master
> 本文只记录**已实现并实测通过**的部分；未做的、需要别人配合的，在第八节单列。
> 全程只改自己目录下的文件 + `web/WEB-INF/web.xml` 里属于本模块的那一段，
> `胡子墨 / 冯四超 / 卢俊翔 / 徐翊晋` 目录下的代码**一行未动**。

## 一、当前完成度

管理端全量 A01–A10 已全部落地。仓库当前 5 个成员、119 个 `.java` 合并编译零错误（146 个 class），在 Tomcat 9 + MySQL 8 上逐个 URL 实测通过；管理员用真实的 `/admin-login`（`admin / admin123`）登录验证，同时确认读者端 `/login`、`/books` 与徐翊晋的 `/module-d/*` 都能打开。

| 功能块 | 状态 | 页面 |
|---|---|---|
| 图书管理（列表/检索/分页/新增/编辑/上下架/删除/封面上传） | 已完成 | `bookList.jsp`、`bookForm.jsp` |
| 图书回收站（软删除 + 撤销删除） | 已完成（队友 650a2db 合入） | `bookList.jsp?view=deleted` |
| **A04 馆藏维护（增加藏量 / 遗失登记 / 损坏报损，可借数量不得为负）** | 已完成 | `bookStock.jsp` |
| 读者管理（列表/冻结解冻/信用分调整/删除） | 已完成 | `readerList.jsp` |
| 管理员管理（列表/新增/启停/改资料/重置密码/删除，**仅超管**） | 已完成 | `adminList.jsp` |
| 操作日志（分页 + 按操作人/类型筛选） | 已完成 | `opLogList.jsp` |
| A09 统计报表（四口径 + 纯 CSS 柱状图） | 已完成 | `report/index.jsp` |
| 统一管理端导航 + 共享样式 | 已完成 | `nav.jsp`、`static/css/admin.css` |

## 二、新增文件

全部在 `黄子健：管理端全量/src/main/java/com/library/` 下，包名与团队约定一致：

| 文件 | 作用 |
|---|---|
| `exception/BizException.java` | 业务异常，message 直接面向用户 |
| `service/BookManageService.java` + `impl/BookManageServiceImpl.java` | 图书管理：校验 + 事务 + 操作日志 |
| `service/ReaderManageService.java` + `impl/ReaderManageServiceImpl.java` | 读者管理：冻结/解冻/调分/删除，含自动冻结 |
| `service/AdminManageService.java` + `impl/AdminManageServiceImpl.java` | 管理员管理：内置 MD5，含超管护栏 |
| `service/OpLogQueryService.java` + `impl/OpLogQueryServiceImpl.java` | 日志只读查询 + 操作类型清单 |
| `service/ReportService.java` + `impl/ReportServiceImpl.java` | 报表四口径兜底（只做范围限制，不碰 SQL） |
| `servlet/admin/BookListServlet.java` | 列表 / 检索 / 分页 |
| `servlet/admin/BookFormServlet.java` | 新增 / 编辑表单回填 |
| `servlet/admin/BookSaveServlet.java` | 保存（新增或修改） |
| `servlet/admin/BookDeleteServlet.java` | 删除 + 上架/下架 |
| `servlet/admin/BookCoverServlet.java` | 封面上传 |
| `servlet/admin/BookStockServlet.java` | A04 馆藏维护：增藏 / 遗失 / 报损，按 URI 后缀分派 |
| `servlet/admin/ReaderListServlet.java` | 读者列表，组装 `ReaderRow`（在借数 + 未缴罚金） |
| `servlet/admin/ReaderActionServlet.java` | 冻结 / 解冻 / 调分 / 删除，按 URI 后缀分派 |
| `servlet/admin/AdminListServlet.java` | 管理员列表（超管校验 + 当前登录行标记） |
| `servlet/admin/AdminActionServlet.java` | 保存 / 启停 / 重置密码 / 删除 |
| `servlet/admin/OpLogListServlet.java` | 日志列表（每页 20） |
| `servlet/admin/ReportServlet.java` | 四个口径共用一个 Servlet，按 URI 后缀切视图 |
| `servlet/admin/AdminSupport.java` | 小工具：取当前管理员、取 IP、拼重定向、超管判定与 403 转发 |
| `servlet/admin/ReaderRow.java` | 读者行视图对象，`unpaidText` 保留两位小数 |
| `servlet/admin/AdminRow.java` | 管理员行视图对象，预格式化创建/最后登录时间 |
| `servlet/admin/OpLogRow.java` | 日志行视图对象，预格式化到秒 |
| `servlet/admin/TimeText.java` | 时间格式化小工具（见 4.9 为什么不用 `fmt`） |

视图与静态资源：`web/WEB-INF/views/admin/` 下 7 个 JSP + `nav.jsp`，样式统一在 `web/static/css/admin.css`。
Servlet 全部写进 `web/WEB-INF/web.xml` 的 `<!-- 黄子健：管理端全量 begin/end -->` 段内，**没有用注解**。

## 三、URL 约定

| URL | 方法 | 参数 |
|---|---|---|
| `/admin/book/list` | GET | `keyword`、`category`、`status`、`page` |
| `/admin/book/form` | GET | `bookId`（空=新增） |
| `/admin/book/save` | POST | 普通表单 |
| `/admin/book/status` | POST | `bookId`、`status(0/1)` |
| `/admin/book/delete` | POST | `bookId`（软删除：置 `deleted=1`，进回收站） |
| `/admin/book/restore` | POST | `bookId`（撤销删除：置 `deleted=0`） |
| `/admin/book/cover` | POST | `multipart/form-data`，`bookId` 走查询串 |
| `/admin/book/stock` | GET | `bookId`，展示库存明细 + 三个操作入口 |
| `/admin/book/stock/add` | POST | `bookId`、`amount`(1–999)、`reason` 备注 |
| `/admin/book/stock/lost` | POST | `bookId`、`amount`、`reason` 原因 |
| `/admin/book/stock/damage` | POST | `bookId`、`amount`、`reason` 原因 |
| `/admin/reader/list` | GET | `keyword`、`status`、`page` |
| `/admin/reader/freeze` | POST | `readerId`、`action=freeze\|unfreeze` |
| `/admin/reader/credit` | POST | `readerId`、`delta`（±1–100）、`reason` |
| `/admin/reader/delete` | POST | `readerId` |
| `/admin/admin/list` | GET | `keyword`、`role`、`status`、`page`（**仅超管**） |
| `/admin/admin/save` | POST | 新增或改资料（**仅超管**） |
| `/admin/admin/status` | POST | `adminId`、`status` |
| `/admin/admin/resetpwd` | POST | `adminId`、`password` |
| `/admin/admin/delete` | POST | `adminId` |
| `/admin/oplog/list` | GET | `adminId`、`opType`、`page` |
| `/admin/report/top` | GET | `topN`（1–50，默认 10） |
| `/admin/report/overdue` | GET | — |
| `/admin/report/daily` | GET | `days`（1–60，默认 14） |
| `/admin/report/stock` | GET | — |

**为什么封面单独一个请求**：`FileUploadUtil.saveCover()` 会独占解析请求体，和 `readFormFields()` 不能对同一个请求各调一次（第二次流已空）。所以图书主表单用普通表单提交，封面单独上传，`bookId` 放 URL 上。

**写操作一律 POST + PRG**：处理完 `sendRedirect` 回列表页，`msg` / `err` 经 `AdminSupport.redirect()` 做 URL 编码，避免中文提示乱码、刷新重复提交。

## 四、业务细节（评审会问的点）

1. **ISBN 唯一 + 格式校验**：insert 前查 `findByIsbn`；update 时若查到的是别的书才报错，避免「改自己」被误判。格式上先去掉空格与连字符（含全角／破折号），再去掉后必须是 **10 位或 13 位**、且**只由数字组成**（ISBN-10 末位允许 `X`）。种子数据全是 13 位数字，实测带连字符的 `978-7-000-00012-8` 与 `080442957X` 都能正常录入，`123`、`ABC1234567890` 会被拒。
2. **库存同步**：上游 `07f5a819` 审计修复后，`BookDaoImpl.update()` 会按总册数差额联动调整 `available_count`（`LEAST/GREATEST` 夹到 0..总数）。所以 Service 里**只算展示值、不再调 `updateAvailableCount`**，否则会重复扣减。实测：2 册改 5 册可借同步 5；有 1 本在借时改 3 册可借变 2；想改成 1 册（小于在借 2 本）被拒并报「总册数不能小于当前已借出册数 2 本」。
3. **馆藏册数下限**：`totalCount <= 0` 直接拒绝（0 册的图书记录没有业务意义，还会让「在借／可借」统计失真），提示「总册数必须大于 0」。
4. **上下架幂等**：状态没变化时不再落库、不再写日志，提示「该图书当前已是上架／下架状态，无需重复操作」，避免连点刷出一堆无意义的 `op_log`；非法状态值报「上架状态只能是 0 或 1」。
5. **删除保护**：借阅表外键 RESTRICT，删除被数据库拦下后顺着异常链找 `SQLIntegrityConstraintViolationException`，转成中文提示，不弹 500 页。
6. **信用分口径**：区间夹到 0–100；`before == after` 时直接报「本次调整后无变化」；调整后 `after < 60` 且读者原为正常状态时**自动冻结**，并在提示里说明「低于 60 分，该读者已自动冻结，借书会被拒绝」。每次调整都写一条 `credit_log`（`change_type = 5` 管理员调整），记录前后分值、原因、操作人。
7. **读者删除**：外键 RESTRICT，先逐项判定并给出条数（在借 N 本 / 历史借阅 N 条 / 罚金 N 条 / 预约 N 条），最后再用异常兜底，提示比单纯「删除失败」有用。
8. **管理员护栏**：不能停用自己的账号、不能删除自己的账号、不能降低自己的超管权限、系统至少保留一个启用的超管（`count(null, 0, 1)` 判）。密码 `MD5(明文)` 32 位小写，实测 `123456 → e10adc3949ba59abbe56e057f20f883e`，与 SQL 里的 `MD5()` 完全一致。MD5 写成 Service 内的私有方法，**不新增 `com.library.util.MD5Util`**，避免和模块 A 将来可能交付的同名类冲突。
9. **超管校验**：用上游 `AuthUtil.requireSuperAdmin(request, response, admin)` 与 `isSuperAdmin(...)`；列表页不通过时转发 `403.jsp`，不返回裸 JSON。普通管理员实测访问 `/admin/admin/*` 得到 403 页，访问图书/读者/日志/报表均 200。
10. **日志写法**：业务动作与 `op_log` 写在**同一个事务**里，回滚时日志也不留。`op_desc` 是 `VARCHAR(500)`，拼接了书名/证号/原因等内容，统一截断到 500 字，避免 MySQL 报「Data too long」。
11. **为什么不直接用 `<fmt:formatDate>`**：本仓库下发的 `jstl-1.2.jar` 在本机（Tomcat 9 + JDK 8）实测该标签不生效，会把 `Timestamp` 的 `toString` 原样输出（`2026-10-28 11:33:46.0`）；`formatNumber` 同样失效。反编译确认类与 `fmt.tld` 映射都在、Jasper 生成的代码也确实调用了标签，属运行时实现问题。为不依赖别人的 jar，**所有日期/金额在 Servlet 侧预格式化成字符串**（`TimeText`、`ReaderRow.unpaidText`、`AdminRow`、`OpLogRow`），三个 JSP 不再声明 `fmt` taglib。
12. **MySQL 时间类型**：`ReportDaoImpl` 用 `rs.getObject()`，Connector/J 8 对 DATETIME 返回 `java.time.LocalDateTime`、对 DATE 返回 `LocalDate`，JSTL/EL 不认。`ReportServlet.normalize()` 统一转成 `java.sql.Timestamp` / `java.sql.Date`，**不改数据层一行代码**。
13. **分页双向兜底**：`?page=0`、`?page=-3`、`?page=999`、`?page=abc` 全部回到合法页码（下限 1、上限末页），不会出现「第 -3 页」和「下一页 → -2」这种链接。上游 `SqlHelper.offset()` 本身有下限保护，但页面回显仍需在 Servlet 侧夹。
14. **报表参数**：`topN` / `days` 越界（0、负数、超上限）回退默认值，保证下拉框能正确回显、且与 Service 的口径一致。
15. **A04 三个动作只改「总册数」**：增加藏量、遗失登记、损坏报损都不直接写 `available_count`，而是把新总册数交给上游 `BookDaoImpl.update()`，由它按差额联动 `available_count = GREATEST(0, LEAST(available_count + 差额, 新总数))`。这样"增藏时新副本天然可借""报损时少一册可借""永远不会出现可借为负或可借>总数"三件事一次解决，也不用改别人的 DAO。
16. **可借数量不得为负的三层保障**：① 业务层——报损/遗失时校验 `amount <= available_count`，在借的书（读者手上）必须先归还，提示里直接报出"当前可借 X 册、在借 Y 册，最多只能报损 X 册"；② 校验层——`amount` 必须 > 0 且 ≤ 999，方向用参数 `direction` 表达而不是允许传负数，否则 `registerLost(amount=-5)` 会翻转成"增加 5 册"；③ SQL 层——`GREATEST(0, ...)` 兜底。另外报损到"最后一册"（总册将变 0）会被拦下，提示改用「删除图书」，因为 0 册记录会让库存统计失真。
17. **删除改成了软删除（队友 650a2db 合入）**：`/admin/book/delete` 不再物理删行，只置 `book.deleted=1`，记录留在库里；正常列表和读者端检索都只查 `deleted=0`，回收站用 `/admin/book/list?view=deleted` 看，`/admin/book/restore` 撤销删除。这样误删可以自救，也保住了 `borrow` 等外键引用。依赖 `book.deleted` 列（默认 0），**旧库必须先跑 `migration_V3_book_soft_delete.sql`**，否则图书列表直接 500（`Unknown column 'deleted'`）。

## 五、实测记录（本机真实跑出来的）

**页面**：`book/list`、`book/form`、`book/form?bookId=1`、`reader/list`、`admin/list`、`oplog/list`、`report/top`、`report/overdue`、`report/daily`、`report/stock` 全部 HTTP 200；异常参数 `reader/list?page=-3`、`report/daily?days=0` 也 200。

**图书 + 封面上传**：
- 上传 120×120 PNG → 302 `msg=封面已更新`，文件落 `upload/cover/20261207/<uuid>.png`，静态访问 200 `image/png`；`book.cover_path` 写入 `/upload/cover/20261207/<uuid>.png`，列表页 `<img src="/smart-library/upload/cover/...">` 正常。
- 内容为纯文本的假 PNG → 302 `err=文件内容与扩展名不符，已拒绝上传`，未落库。
- 默认封面 `/upload/cover/default.jpg` 在本仓库里**没有对应图片文件**（种子 SQL 的默认值就有它），所以 29 本书原本显示浏览器破图。已在 `bookList.jsp` / `bookForm.jsp` 加 `onerror` 兜底，加载失败换成「书封 / 暂无封面」文字块，不依赖新增二进制资产。

**图书 CRUD 与校验**：
- 新增 → `msg=已新增图书`（库内 `book_id=33`）；重复 ISBN → `err=ISBN 已存在，不能重复录入`；空书名 / 空作者 / 空分类 → 逐项被拒。
- ISBN 格式：`123` → `err=ISBN 应为 10 位或 13 位（可带连字符），当前：123`；`ABC1234567890` → `err=ISBN 只能由数字组成（ISBN-10 末位可为 X）`；`978-7-000-00012-8`（带连字符）、`080442957X`（末位 X）均可正常录入。
- 册数：`0` → `err=总册数必须大于 0`；2 册改 5 册 `available_count` 同步 5；有 1 本在借时改 3 册可借变 2；在借 2 本时想改 1 册 → `err=总册数不能小于当前已借出册数 2 本`。
- 上下架：下架 → `msg=已下架`；再下架 → `err=该图书当前已是下架状态，无需重复操作`；上架同理；`status=5` → `err=上架状态只能是 0 或 1`。
- 删除：存在借阅记录 → `err=该图书存在借阅记录，无法删除，请先将相关借阅处理完毕`；删不存在的 ID → `err=图书不存在或已被删除，ID=99999`。

**A04 馆藏维护**（`book_id=2` 实测，初始 总册 5 / 可借 3 / 在借 2）：
- 增加藏量 2 册 → `msg=增加藏量成功：总册 7 册，可借 5 册`，库内 `7/5`（可借同步 +2）。
- 遗失登记 1 册 → `6/4`；损坏报损 2 册 → `4/2`。
- 报损 3 册（超过可借 2）→ `err=当前可借 2 册、在借 2 册，最多只能损坏报损 2 册；在借的图书请先办理归还`；库内仍 `4/2`。
- `amount` 异常值：`-5` → 「册数必须大于 0，当前填了 -5 册」；`0` → 同上；`1000` → 「单次增加藏量不能超过 999 册」；`abc` → 按 0 处理并拒绝。
- 报损 2 册把可借打到 0（`4/2 → 2/0`），**没有出现负数**；此时再报损 1 册 → `err=当前可借 0 册、在借 2 册，最多只能遗失登记 0 册`。
- `book_id=9`（2/2）报损 1 册降到 `1/1`，再报损 1 册 → `err=这是该书的最后一册，损坏报损后馆藏将变为 0；如不再收藏请直接「删除图书」`。
- 日志：5 次成功操作在 `op_log` 里正好 5 条（`BOOK_STOCK_ADD` ×1、`BOOK_LOST` ×1、`BOOK_DAMAGED` ×3），**被拒绝的操作零写入**；日志页按三种新类型筛选均能命中，类型下拉框含新选项。
- 全表一致性：`available_count < 0` 的 **0 行**、`available_count > total_count` 的 **0 行**。
- 权限：读者会话（`R20250001`）POST 四个 `/admin/book/stock*` → 全部 302 到 `/403.jsp`，库里 `book2` 仍是 `5/3`；`/admin/book/list` 每行都有「库存」入口。
- 非法入参：`bookId=0` / `abc` → 「图书ID不合法」回列表；`bookId=99999` → 「图书不存在或已被删除，ID=99999」；增藏传 `99999` 同样被拒。
- 与列表/报表联动：增藏 3 册后列表页该行库存列由 `3 / 5` 变为 `6 / 8`，旧值不再出现（列表与报表都是实时查库，不存在缓存不一致）。

**读者**：冻结 → `msg=已冻结该读者`；重复冻结 → `err=该读者当前已是冻结状态，无需重复冻结`；扣 30 分（88→58）→ `msg=信用分已调整为 58 分；低于 60 分，该读者已自动冻结，借书会被拒绝`；加回 42 分 → 100；解冻 → `msg=已解冻该读者`；`delta=0` → `err=调整分值不能为 0`；`delta=200` → `err=单次调整幅度不能超过 100 分`；原因超 200 字 → `err=调整原因不能超过 200 字，当前 201 字`（拦截后库中零写入）。

**管理员**：新增 → `msg=已新增管理员 admin3（初始密码已按 MD5 入库）`；重名 → `err=账号已存在，请换一个：admin3`；停用 / 重复停用 / 启用 / 重置密码全对；重置为 `123456` 后查库 `password=e10adc3949ba59abbe56e057f20f883e`（= `MD5('123456')`）；弱密码 `12345` → `err=密码至少 6 位`；停用自己 → `err=不能停用自己的账号`；删除自己 → `err=不能删除自己的账号`；删除他人 → `msg=账号已删除`，重复删除 → `err=管理员不存在或已被删除`。

**权限边界（普通管理员 admin2）**：`/admin/admin/list` 返回 403 页内容；`/admin/admin/status` POST 直接 **HTTP 403**，库里数据未变；`book/list`、`reader/list`、`oplog/list`、`report/top` 均 200。

**会话隔离（读者 ↔ 管理员，双向都测了）**：
- 读者登录（`cardNo=R20250001` / `123456`）→ 302 `/books`，`/books`、`/my/credit` 均 200（同一 session 有效）。带该 session 打 `/admin/book/list`、`/admin/reader/list`、`/admin/report/index`、`/admin/admin/list`、`/admin/oplog/list`、`/admin/book/form` → **全部 302 到 `/403.jsp`**，落地页 `<title>无权访问</title>` +「仅管理员可访问」。带 `X-Requested-With: XMLHttpRequest` → 直接 **HTTP 403** + `text/plain`「该页面仅管理员可访问」。
- 越权写接口：读者 session POST `/admin/book/delete?bookId=1`、`/admin/reader/freeze`、`/admin/reader/credit?delta=-30` → 全部 302 `/403.jsp`；复核 `book=30`、`book_id=1` 完好、`reader1 score=100 status=1`、`credit_log=0`、`op_log=0`（业务代码一行没执行）。拦截由上游 `AdminAuthFilter`（挂在 `/admin/*`）完成，我的 Servlet 不需要再各自判断登录态。
- 反向：管理员 session 打 `/my/credit`、`/my/penalty`、`/my/borrows`、`/reader/home` → 全部 302 `/403.jsp`；同一 session 打 `/admin/book/list`、`/admin/reader/list`、`/admin/admin/list` → 200。
- 停用账号登录：管理端停用 admin2 后，再用 `admin2/admin123` 登录 → HTTP **200** 回登录页并提示「账号已被禁用」（不会 302 进后台）；复原启用后正常。该提示来自上游 `AdminLoginServlet`，非本模块。

**操作日志**：累计 10 条，按 `opType=READER_CREDIT` 筛出 2 条、按 `adminId=1` 筛出 10 条，计数与明细一致；类型标签正常渲染（`READER_FREEZE / READER_CREDIT / ADMIN_RESET_PWD / BOOK_COVER` 等）。

**报表**：造 3 条 borrow 后 TOP 榜有数据、逾期行显示 `10 天` 红标、按日柱高 0%/100% 正常、藏量对比 30 条横条；日期列渲染 `2026-10-28 11:33`、X 轴 `11-24`。

**空态**：删空业务数据后，`report/top`「暂无借阅记录…」、`report/overdue`「没有逾期未还的图书」、`report/daily`「该区间没有借还记录…」、`oplog/list`「暂无操作日志」，四页均 200、无异常。

**数据回基线**：`book=30 / reader=5 / admin=2 / borrow=0 / reservation=0 / penalty=0 / credit_log=0 / op_log=0`；5 个读者信用分 100/95/88/70/55 与状态（reader05 冻结）与种子 SQL 完全一致；测试上传的封面文件已删、`cover_path` 已还原为默认值。

**合并队友回收站功能后回归（2026-12-08，合并提交 `bb04758`）**：
- 页面：`/admin/book/list`、`/admin/book/list?view=deleted`、`/admin/book/stock?bookId=2`、`/admin/reader/list`、`/admin/oplog/list`、`/admin/report/top|overdue|daily|stock` 全 200；读者端 `/books`、`/my/credit` 200。
- 图书 CRUD：新增（ID=31）→ 编辑 5 册（`5/5`）→ 下架（`status=0`）→ 增藏 2（`7/7`）→ 报损 2（`5/5`）→ 报损 99 被拒「最多只能损坏报损 5 册」。
- 软删除链路：删除后 `deleted=1`、正常列表不再出现、回收站出现「撤销删除」、撤销后 `deleted=0`。
- 权限：读者会话打 `/admin/book/stock`、POST `/admin/book/delete` 均 302 到 403 页，库内 `deleted` 未变。
- 清理：测试书与相关 `op_log` 已删，`AUTO_INCREMENT` 复位到 31，`book` 29 行、`deleted` 全 0、`avail<0` 与 `avail>total` 均 0 行。

## 六、本地怎么重新编译部署

**命令行（推荐，不用开 IDEA）**：

```powershell
pwsh -File D:\course-design\.dev\build-deploy.ps1
```

脚本会：用 JDK 8 编译 5 个成员目录的全部 `src/main/java` → 组装到 `Tomcat 9/webapps/smart-library`（保留已上传的 `upload/`）→ 打印启动命令。context 路径 `/smart-library`，端口 8080。

**编译顺序的坑**：跨成员依赖是成环的——胡子墨的 `com.library.web.AdminLoginServlet` 要 `冯四超` 的 `com.library.util.MD5Util`，而冯四超的 `ReaderService` 又要胡子墨的 DAO。所以**不能按成员目录顺序分批 javac**（第一批就报「找不到符号 MD5Util」）。正确做法是把 5 个成员的 `src/main/java` 合并成一棵源码树，一次 `javac` 编完；各成员用的都是 `com.library.*` 包，合并后没有同名类冲突。当前全量 119 个 `.java` → 146 个 class。

**视图来源的坑**：`web.xml` 是共享的，但 JSP 不一定都在共享 `web/` 里——冯四超把读者端页面放在他自己的 `冯四超：读者端账号与检索/web/reader/` 下。只拷贝共享 `web/` 部署，`/login`、`/books` 会 404（`LoginServlet` 转发 `/reader/login.jsp` 找不到）。所以组装部署目录时要**再把各成员目录下自带的 `web/` 叠加进去**：

```bash
for m in 胡子墨… 冯四超… 卢俊翔… 徐翊晋… 黄子健…; do
    [ -d "$REPO/$m/web" ] && cp -r "$REPO/$m/web/." "$WAR/"
done
```

IDEA 那边同理：`.idea/artifacts/smart_library_war_exploded.xml` 里我额外挂了 `reader/` 目录（7 个 JSP），并补上了 `javax.mail-1.6.2.jar`，否则 IDEA 部署出来读者端也是 404。这份工件定义在本机 `.idea/` 里（被 `.gitignore` 忽略），别人机器上要让 `配置IDEA工程.ps1` 一并生成。

**用 IDEA 跑（Tomcat 8.5 / 8088）**：运行配置名字叫 `Tomcat 9.0.124`，实际连的服务器若显示 `Apache Tomcat/8.5.95` 也不影响运行（都提供 `javax.servlet`；`web.xml` 声明 `version="4.0"` 时 Tomcat 8.5 会打一条「未知版本」警告，按 3.1 处理）。

部署报 **「找不到此 Web 模块的 D:\course-design\out\artifacts\smart_library_war_exploded」** 的原因是工件从没构建过，不是代码问题。两种修法：

1. IDEA 菜单 `Build → Build Artifacts… → smart-library:war exploded → Build`，目录就有了；
2. 或者用我已经组装好的那一份（`out/` 已被 `.gitignore` 忽略，不会进仓库）。

工件结构（与 `.idea/artifacts/smart_library_war_exploded.xml` 定义一致）：

```
out/artifacts/smart_library_war_exploded/
├── index.jsp adminLogin.jsp 403.jsp 404.jsp 500.jsp static/ css/ upload/
└── WEB-INF/
    ├── web.xml
    ├── classes/   ← out/production/smart-library（109 个 class + db.properties）
    └── lib/       ← 5 个 jar（含徐翊晋模块要的 javax.mail-1.6.2.jar）
```

改完代码后记得重新 `Build → Build Module` 再 `Build Artifacts`（运行配置里已勾 `Make` + `BuildArtifacts`，正常点运行会自动做）。

## 七、进管理端怎么登录

真实登录链路已经具备（不再需要任何临时占位页）：

1. 打开 `http://localhost:8088/smart-library/admin-login`（或 8080）；
2. 账号 `admin`，密码 `admin123`（种子数据，超管 role=0）；`admin2 / admin123` 是普通管理员，可用来验证越权 403。

`LoginFilter` 的 `loginPage` 现在指向 `/login`（读者登录）与 `/admin-login`（管理员登录），二者都在白名单里。读者端登录用借书证号 `R20250001` / `123456`。

> 早期版本曾在本机部署副本里放过一个临时 `login.jsp` 冒充登录，因为当时 `AdminLoginServlet` 还没交付。现在已删除，`web/` 下也不再需要这个文件。

## 八、交接注意事项

1. **别人的代码一行未改**：只在 `web/WEB-INF/web.xml` 的 `<!-- 黄子健 begin/end -->` 段内追加了自己 9 个 Servlet、17 个 `url-pattern`，其余分段（冯四超 / 卢俊翔 / 徐翊晋）原样保留，四段互不重叠、无同名 servlet。`AuthUtil`、`DBUtil`、`SessionKeys`、各 `XxxDao`、`MD5Util` 均为直接调用，没有改动。
2. **`BookDaoImpl.update` 的联动语义**：上游审计后它会按总册数差额联动调 `available_count`（`LEAST/GREATEST` 夹到 0..总数）。谁再调 `updateAvailableCount` 都会重复扣减；`BookManageServiceImpl.save()` 已按新语义改，后续接手人请沿用。
3. **`com.library.util.MD5Util` 是冯四超交付的共享类**（`md5(String)` + `matches(raw, hashed)`），管理员登录和重置密码都走它。我的 `AdminManageServiceImpl` 内置的是私有 `md5()`，两者结果一致（32 位小写），不必也不要去重命名别人的类。
4. **jstl 的 `fmt` 标签在本机不可用**：需要展示日期/金额时，请在 Servlet 侧格式化（可复用 `TimeText`），不要再引入 `fmt`。
5. **未做 / 可改进**：项目没有 CSRF token，写操作仅靠 POST + 登录态防护，属课程设计可接受范围，若要上线需补。
6. **默认封面缺文件**：`book.cover_path` 默认值是 `/upload/cover/default.jpg`，但仓库里没有这张图。页面已用 `onerror` 兜底成文字块；如果想让界面更好看，补一张 `web/upload/cover/default.jpg` 即可（属共享 `web/` 资源，需要和组里打个招呼）。
7. **两个 Tomcat 同时跑过**：命令行那套在 8080，IDEA 那套在 8088，互不冲突；旧实例没杀干净时新实例会 `BindException`，且请求仍打到旧 context（表现为莫名 500），排查时先 `netstat -ano | findstr :8080` 看清 PID。
8. **数据库 schema 会漂移，必须先跑迁移脚本**：`reader` 表在 V2 增加了 `college` 列（读者注册和"按学院检索"要用），但仓库根目录的 `sql/smart_library.sql` 仍是旧结构。拿旧库直接跑代码，读者端 `POST /login` 和 `/admin/reader/list` 会 **HTTP 500**，堆栈是 `java.sql.SQLSyntaxErrorException: Unknown column 'college' in 'field list'`（`ReaderDaoImpl.queryList` → `findByCardNo` → `ReaderService.login`）。解法：执行 `胡子墨：数据层 + 公共底座/db/migration_V2_add_reader_college.sql`（先判断列是否存在，可重复执行，只回填空值不覆盖人工数据）。本机已执行，5 个读者学院已回填。**换机器/重建库时这一步不能漏**。
9. **当前库里 `borrow` 为 0 但有多本书 `available_count < total_count`**（如 book_id=2 是 5/3、book_id=3 是 3/1）：这是导入数据时留下的，不是库存操作造成的。演示"遗失登记/损坏报损"时页面会显示"在借 2 册"，但借阅列表是空的，评审若追问，说明是初始化数据的既有差异即可；要使口径一致，用借阅模块把在借记录补齐，或把 `available_count` 重置为 `total_count`。
10. **IDEA 按 Ctrl+T 提示"没有变化"时先别怀疑队友没推**：本机出现过 `git fetch` 明明报 `xxx..yyy master -> origin/master`，但 `refs/remotes/origin/master` 文件没落地（reflog 有记录、ref 文件缺失），于是 `origin/master` 退回 `packed-refs` 里的旧值，IDEA 算出 `behind 0`，就静默不拉。判定方法：`git ls-remote origin refs/heads/master` 与 `git rev-parse origin/master` 对比，不一致就是这个问题。修正办法：先 `git fetch`（对象一定能下），再把远程真实 HEAD 写进 `.git/packed-refs`（packed 能持久），之后 `git merge origin/master`。仓库外放了兜底脚本 `C:\Users\Huangzijian\sync-gitee.ps1` 自动做这三步。
11. **大包传输会被掐断**：仓库历史里 `dist/smart-library.war` 存了 7 个副本（约 24MB），单次全量 fetch 要传 17MB，实测链路直连约 280KB/s，传到 40–90 秒就被服务端 RST（`curl 56 schannel: server closed abruptly` / `early EOF`），git 又不支持断点续传，所以永远差最后几 KB。已做缓解：gitee 域名直连（绕开本地代理）、`http.sslBackend=openssl`、`postBuffer=500MB`、`maintenance.auto=false`。治本要把 `dist/` 移出版本控制并清理历史，属团队级操作，需先和组里确认。
