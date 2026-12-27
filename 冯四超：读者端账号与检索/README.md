# 冯四超：读者端账号与检索

成员B 交付物。对应任务书 B-D1-01 ~ B-D5-03（UI-01、UI-02、F01、F02、F03、F04、QA-01）。

技术架构：**JSP + Servlet + JavaBean + JDBC + DAO**，按 MVC 分层；页面使用 **EL 与 JSTL**；前端 HTML / CSS / JS，不引入任何前端框架。

---

## 1. 交付内容一览

| 类别 | 文件 | 说明 |
|---|---|---|
| 工具 | `src/main/java/com/library/util/MD5Util.java` | 密码 MD5（32 位小写），与库里初始数据算法一致 |
| 工具 | `src/main/java/com/library/util/HtmlUtil.java` | 保留的转义工具（页面已改用 c:out，此类供 Java 侧备用） |
| 工具 | `src/main/java/com/library/util/BookPageBean.java` | 检索分页容器（当前页数据 + 页码信息） |
| 业务 | `src/main/java/com/library/service/ServiceException.java` | 业务异常，message 直接可显示给用户 |
| 业务 | `src/main/java/com/library/service/ReaderService.java` | 注册校验、卡号+密码登录、卡号/手机唯一性 |
| 业务 | `src/main/java/com/library/service/BookService.java` | 检索（关键字/分类/仅看可借）、详情、分类列表 |
| 控制 | `src/main/java/com/library/servlet/LoginServlet.java` | `/login` GET 显示页、POST 校验 |
| 控制 | `src/main/java/com/library/servlet/RegisterServlet.java` | `/register` GET 显示页、POST 提交 |
| 控制 | `src/main/java/com/library/servlet/LogoutServlet.java` | `/logout` 销毁 Session |
| 控制 | `src/main/java/com/library/servlet/BookListServlet.java` | `/books` 检索与分页 |
| 控制 | `src/main/java/com/library/servlet/BookDetailServlet.java` | `/book/detail` 详情 |
| 页面 | `web/reader/common/header.jsp` | 公共头部：顶栏 + 左侧导航 + 内容区容器 |
| 页面 | `web/reader/common/footer.jsp` | 公共尾部：关闭容器 + 页脚 |
| 页面 | `web/reader/login.jsp` | 登录页 |
| 页面 | `web/reader/register.jsp` | 注册页 |
| 页面 | `web/reader/_emailVerify.jsp` | 邮箱验证码片段（运行时包含进注册页） |
| 页面 | `web/reader/list.jsp` | 检索页（结果卡片 + 分页条） |
| 页面 | `web/reader/detail.jsp` | 详情页（库存面板 + 按钮互斥） |
| 依赖 | `lib/` | 本模块自有依赖位（见第 6 节，当前无需额外 jar） |
| 文档 | `README.md`、`测试用例-读者端.md` | 交付说明与用例记录 |
| 文档 | `UI走查清单.md` | B-D4-01：5 类页面逐条走查（45 项全通过） |
| 文档 | `报告第二章-系统分析.md` | B-D4-03：含用例图、业务流程图、图表索引 |
| 文档 | `截图说明.md`、`screenshots/S2-1~S2-4.png` | B-D4-03：4 张真实页面截图及引用说明 |
| 文档 | `报告章节自查表.md` | B-D5-02：29 项提交前自查 |
| 图片 | `web/upload/cover/b001.jpg ~ bNNN.jpg` | 179 本图书真实封面（来源见 `封面来源清单.md`） |

> 页面全部位于本模块自己的 `web/reader/` 下，不再占用根目录 `web/WEB-INF/views/`。

### 1.1 图书封面（web/upload/cover/）

- `web/upload/cover/b001.jpg ~ b179.jpg` 是 179 本图书的**真实封面**，全部来自豆瓣读书公开封面，已统一裁剪为 300×400 JPEG 并去除网站水印，未自行生成任何假封面；明细见 `封面来源清单.md`。
- 编号与 `seed_books.sql` 中第 N 条记录一一对应（数据库 `cover_path = /upload/cover/bNNN.jpg`）。
- **部署**：页面通过 `${ctx}${book.coverPath}` 读取封面，封面文件直接放在 Web 根下的 `web/upload/cover/`（本仓库已就位），Tomcat 启动后即可显示真实封面；新增/换图时只需覆盖同名文件，无需改代码。

---

## 2. 页面技术约定（EL + JSTL）

| 约定 | 做法 |
|---|---|
| 不写 scriptlet | 所有页面无 `<% ... %>`，只用 `${...}` 与 `<c:...>` |
| 循环 | `<c:forEach items="${pageInfo.books}" var="book">` |
| 条件 | `<c:choose>/<c:when>/<c:otherwise>`，按钮互斥、空状态都用它 |
| 输出转义 | `<c:out value="${book.title}"/>`，防 XSS，替代手写 escape |
| 链接与中文参数 | `<c:url>` + `<c:param>`，中文关键字自动 URL 编码 |
| 日期/金额格式 | `<fmt:formatDate>` / `<fmt:formatNumber>` |
| 路径判断 | `fn:startsWith` 控制侧栏当前项高亮 |
| 上下文路径 | `${pageContext.request.contextPath}`，禁止写死 `/smart-library` |

用到的三个标签库：

```jsp
<%@ taglib prefix="c"   uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fmt" uri="http://java.sun.com/jsp/jstl/fmt" %>
<%@ taglib prefix="fn"  uri="http://java.sun.com/jsp/jstl/functions" %>
```

---

## 3. 访问入口

| URL | 方法 | 是否需要登录 | 说明 |
|---|---|---|---|
| `/index.jsp` | GET | 否 | 按登录状态分流 |
| `/login` | GET / POST | 否 | 登录页与登录提交 |
| `/register` | GET / POST | 否 | 注册页与注册提交 |
| `/logout` | GET | 否 | 退出并销毁 Session |
| `/books` | GET | **是** | 检索，参数 `keyword` `category` `onlyAvailable` `pageNo` |
| `/book/detail?id=` | GET | **是** | 图书详情 |

页面文件本身位于 `/reader/*.jsp`，由 Servlet forward 进入，不直接对外暴露入口。
`/reader/` 前缀在 `LoginFilter` 的 `readerOnlyPrefixes` 中，管理员身份访问会被拦 403。

---

## 4. 与公共底座的接口（已全部遵守）

1. 登录态只写 `SessionKeys.LOGIN_READER`，没有手写字符串。
2. Service 每个方法 `finally { DBUtil.close(); }`；本次业务均为单表操作，未开显式事务。
3. Servlet 不写 SQL、不 import `java.sql.Connection`，全部走 `ReaderDao` / `BookDao` 接口。
4. 实体只用 `com.library.entity.Reader` / `Book`，未新建任何 DTO 复制字段。
5. Servlet 全部在 `web.xml` 的「冯四超」段注册，未使用 `@WebServlet`。

---

## 5. 业务规则实现要点

**注册（F01）**

| 规则 | 实现位置 |
|---|---|
| 借书证号 4-20 位字母数字，唯一 | `ReaderService.checkCardNo` + `findByCardNo` |
| 手机号 11 位，唯一 | `ReaderService.checkPhone` + `isPhoneUsed` |
| 密码 6-16 位且含字母和数字 | `ReaderService.checkPassword`，前端 `checkRegister()` 同规则 |
| 信用分默认 100、可借 5 册、状态正常 | `ReaderService.register` 内写死初值 |
| 密码入库前 MD5 | `MD5Util.encrypt` |

> 借书证号同时写入 `username` 字段：表里 `username` 是唯一非空字段，让「证号即登录名」避免多收一个用户记不住的账号名。

**登录（F02）**

- 凭据是**借书证号 + 密码**（`findByCardNo`），不是用户名。
- 账号不存在与密码错误返回同一句提示，避免被试探出哪些卡号存在。
- `status != 1` 时拒绝登录并提示已冻结。

**检索（F03）**

- 读者端固定 `status = 1`，下架书不会出现在结果里。
- 每页 10 条，页码 `< 1`、`> 总页数`、非数字三种情况都会被修正到合法页。
- 「仅看可借」：`BookDao.findPage` 没有可借数量条件，因此在 Service 层取回上架书全量后按 `availableCount > 0` 过滤再切片。课设数据量下代价可忽略；若数据量增长应由 DAO 增加带条件的查询方法。

**详情（F04）**

- 在借数量 = `totalCount - availableCount`，页面用 EL 直接算。
- 按钮互斥：`availableCount > 0` 显示「借书」，等于 0 显示「预约」。

---

## 6. 需要的 jar（重点）

**结论：本模块不需要额外下载任何 jar。**

| 依赖 | 用途 | 来源 |
|---|---|---|
| `jstl-1.2.jar` | 页面 c / fmt / fn 三个标签库 | 仓库 `胡子墨：数据层 + 公共底座/lib/` 已有，构建时会进 `WEB-INF/lib`，**直接可用** |
| `mysql-connector-java-8.0.30.jar` | JDBC 驱动 | 同上 |
| `servlet-api` / `jsp-api` / `el-api` | 编译期依赖 | Tomcat 9 自带，**不要**放进 `WEB-INF/lib` |
| `javax.mail-1.6.2.jar` | 邮箱验证码（他人迭代新增） | 已在公共 lib 中 |

`lib/` 目录已建好（含 `.gitkeep`），当前留空即可。如果希望本模块自带一份 JSTL，可以从
`胡子墨：数据层 + 公共底座/lib/jstl-1.2.jar` 复制进来 —— 但**不要**在 Artifact 里重复添加两处，
否则 `WEB-INF/lib` 会出现两份同名 jar。

---

## 7. 部署配置（IDEA）

页面在本模块目录下，`web` 根有两个，需要 Web Facet 同时挂上：

`Project Structure → Facets → Web → Web Resource Directories` 应有两行：

| 目录 | 部署路径 |
|---|---|
| `仓库根/web` | `/` |
| `仓库根/冯四超：读者端账号与检索/web` | `/` |

这样打包后 `reader/*.jsp` 落在 WAR 根的 `/reader/` 下，与 Servlet forward 的路径一致。
仓库里的 `course-design-team.iml` 已按此配置（`webroots` 两行），IDEA 打开即可识别。

---

## 8. 本地跑起来

前置：JDK 8、Tomcat 9、MySQL 已建库（179 本书），且 `胡子墨：数据层 + 公共底座/src/main/resources/db.properties` 已按本机密码配置（该文件不入库，重新克隆后需自己补一份）。

1. IDEA `Build → Rebuild Project`，确认无红叉（本模块已用 `javac --release 8` 全量编译验证）。
2. 按第 7 节确认两个 Web 根，Artifact 选 `war exploded`。
3. Tomcat 的 Application context 填 `/smart-library`。
4. 启动后访问 `http://localhost:8080/smart-library/`，应直接跳登录页。
5. 用 `R20250001 / 123456` 登录，应进入检索页并显示「179 本图书」。

---

## 9. 技术边界（严格按课程要求）

- 只用 JSP + Servlet + JavaBean + JDBC + DAO，**没有** Spring / SpringMVC / MyBatis / Hibernate。
- **没有** Maven / Gradle，传统 Web 工程 + `WEB-INF/lib` 放 jar。
- **没有** 使用 `@WebServlet` 注解，全部 `web.xml` 声明。
- 页面只用 **EL + JSTL**，没有 scriptlet。
- **没有** Lambda、Stream、Optional 等 Java 8 新语法，代码风格与教材一致。
- 前端只有原生 JS 做表单校验与验证码请求，**没有** jQuery / Vue / Bootstrap。

---

## 10. 需要注意

1. `web.xml` 只在「冯四超 begin/end」段内新增 5 个 Servlet 映射，其他成员段未改动。
2. `LoginFilter` 的 `loginPage` 为 `/login`（登录页在 `reader/` 下，原值 `/login.jsp` 会 404）。
3. 片段 JSP（`header.jsp` / `footer.jsp`）必须带 `<%@ page pageEncoding="UTF-8" %>`，否则 Jasper 按 ISO-8859-1 读取，中文会乱码。
4. 页面里不要用 `page` 作变量名（JSP 内置对象冲突）；公共头部内部变量统一用 `ctx`，页面通过 `${ctx}` 复用，不要再重复 `<c:set var="ctx">`。
5. 左侧导航中「我的借阅 / 我的预约 / 我的信用 / 我的罚金」已接入 C、D 模块的真实地址（`/reader/myLoan`、`/reader/borrow`、`/module-d/credit`、`/module-d/fines`），由 B-D5-01 全链路回归验证。
