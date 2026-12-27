# D 模块：信用分与罚金

本模块已接入团队主工程 `Curriculum design`，源码包名为 `com.library.credit.*`，不再作为独立子工程运行。

## 已实现

- 信用分、信用等级、基础额度、当前可用额度与信用流水
- 阶梯罚金计算、单笔 100 元封顶
- 罚单查询、支付宝/微信模拟支付
- 还书罚金生成与信用变更的幂等事务
- 三个 JSP 页面与独立 CSS

## 在 IDEA 中运行

1. 在仓库根目录执行 `pwsh -File .\配置IDEA工程.ps1`，生成本机 `.idea` 与 `smart-library.iml`。
2. 启动本机 MySQL，创建 `smart_library` 数据库并执行 `sql/smart_library.sql`。
3. 执行 `sql/d_module_demo_seed.sql` 准备 `reader01` 演示数据。
4. 将 `胡子墨：数据层 + 公共底座/src/main/resources/db.properties.example` 复制为同目录下的 `db.properties`，填写本机数据库账号密码。该真实配置文件已被 Git 忽略。
5. 在 IDEA 选择 JDK 8 和 Tomcat 8.5/9，部署 `smart-library:war exploded`，Application context 使用 `/smart_library`。
6. 启动 Tomcat 后访问：
   - `http://localhost:8080/smart_library/module-d/credit`
   - `http://localhost:8080/smart_library/module-d/fines`

## 登录身份

- 已登录时优先读取 Session 中的 `SessionKeys.LOGIN_READER`，类型为 `com.library.entity.Reader`。
- 兼容 Session 中 Number 类型的旧键 `loginUserId`。
- 未登录访问信用分或罚金入口时，由 `LoginFilter` 统一重定向到 `/login`；不再回退到演示身份。

## 接口与页面

- `GET /module-d/credit`
- `GET /module-d/fines`
- `POST /module-d/fines/pay`，参数 `penaltyId`、`paymentMethod=ALIPAY|WECHAT`
- `GET /module-d/payment-result`

Servlet 统一在 `web/WEB-INF/web.xml` 注册，不使用 `@WebServlet`。

## 代码位置

- Java：`徐翊晋：信用与罚金/src/main/java/com/library/credit`
- 测试：`徐翊晋：信用与罚金/src/test/java/com/library/credit`
- JSP：`web/WEB-INF/views/module-d`
- CSS：`web/css/module-d.css`
- SQL：`sql/smart_library.sql`、`sql/d_module_demo_seed.sql`

## Gitee

仓库地址：`https://gitee.com/feng-shuaige/course-design.git`

IDEA 的 Git 根目录应指向仓库根目录，而不是本模块目录。