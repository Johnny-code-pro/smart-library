# 智慧图书借阅与信用管理系统 · 数据层与公共底座

成员胡子墨交付物：建表脚本、实体 JavaBean、DAO 接口、DBUtil 事务模板、数据源配置、公共底座规范。

## 1. 运行环境

| 组件 | 版本 | 说明 |
|---|---|---|
| JDK | 1.8（jdk8u 任一版本） | 源码仅用 JDK 8 语法，已用 javac -release 8 编译验证 |
| Tomcat | 9.0.x | Servlet 4.0，javax.servlet 命名空间 |
| MySQL | 8.0.16 及以上 | 项目已在 8.0.30 上实际建库验证 |
| JDBC 驱动 | mysql-connector-java 8.0.30 | 已放 lib/ 目录 |
| 上传组件 | commons-fileupload 1.4 + commons-io 2.11.0 | 封面上传模块使用，自行放入 lib |

## 2. 目录结构

```
smart-library/
├─ 胡子墨：数据层 + 公共底座/
│  ├─ db/
│  │  ├─ smart_library.sql     建库建表 + 初始数据
│  │  └─ ER.md                 ER 图、字段清单、索引、规则口径
│  ├─ lib/
│  │  └─ mysql-connector-java-8.0.30.jar
│  ├─ src/main/java/com/library/
│  │  ├─ entity/               8 个实体 JavaBean
│  │  ├─ dao/                  8 个 DAO 接口 + ReportDao（A09 报表）
│  │  ├─ dao/impl/             9 个 DaoImpl + SqlHelper（纯 JDBC + PreparedStatement）
│  │  ├─ filter/               编码 / 登录鉴权 / 管理员权限 三个 Filter
│  │  ├─ util/DBUtil.java      连接 + 事务 + 批量查询
│  │  ├─ util/FileUploadUtil.java 封面上传（五重校验）
│  │  ├─ util/SessionKeys.java  Session 属性名常量
│  │  └─ web/EnvCheckServlet.java 环境自检
│  ├─ db/A09_报表SQL.md        A09 四条报表 SQL 与口径
│  ├─ 代码完整性清单.md         逐文件核对清单 + 接口契约
│  ├─ 代码审计报告.md           审计发现、修复记录、复查命令
│  ├─ 测试报告.md               自测与验收结果
│  ├─ 成员上手手册.md
│  ├─ src/main/resources/
│  │  └─ db.properties.example 数据源配置模板（复制为 db.properties 使用）
│  └─ README.md
└─ 冯四超 / 卢俊翔 / 徐翊晋 / 黄子健：各自模块目录
```

## 3. 建库步骤（每人本机都要做一遍）

**Navicat**
1. 新建连接：主机 localhost、端口 3306、用户 root、密码自定。
2. 打开连接 → 右键「新建查询」→ 打开 `db/smart_library.sql` → 运行。
3. 刷新连接，应看到 smart_library 库与 8 张表。

**命令行**
```bash
mysql -uroot -p --default-character-set=utf8mb4 < db/smart_library.sql
```

脚本先 `CREATE DATABASE IF NOT EXISTS` 再 `DROP TABLE IF EXISTS`，可重复执行，每次执行都会把初始数据重置回基线。

## 4. 数据库连接：三种方案，按组内情况选一种

### 方案一（推荐）：每人本机装 MySQL + 导入同一个 SQL

这是课程设计的标准做法，好处是答辩现场断网也能跑、5 个人改数据互不影响、不会被别人删库打断调试。

1. 各自安装 MySQL 8.0，root 密码统一设为 **123456**。
2. 各自执行 `db/smart_library.sql`。
3. 把 `src/main/resources/db.properties.example` 复制成同目录下的 `db.properties`，内容不用改。
4. 跑 Tomcat，能查到 30 本书即配置成功。

> 密码若不想统一，只改自己本机 `db.properties` 的 `jdbc.password` 一行即可。该文件已加入 .gitignore，不会互相冲突。

### 方案二：连胡子墨本机的 MySQL（同一局域网时可用）

只在「大家坐在一起联调」或「需要共享同一份数据演示」时用。

1. 定库人本机建远程账号（只开放本项目的库，不给 root）：
```sql
CREATE USER 'lib'@'%' IDENTIFIED BY '<数据库密码>';
GRANT SELECT, INSERT, UPDATE, DELETE ON smart_library.* TO 'lib'@'%';
FLUSH PRIVILEGES;
```
2. 查本机内网 IP：`ipconfig` 看 WLAN 的 IPv4，例如 `10.48.38.122`。
3. 放行防火墙 3306（管理员 PowerShell 执行一次）：
```powershell
netsh advfirewall firewall add rule name="MySQL3306" dir=in action=allow protocol=TCP localport=3306
```
4. 其他人把 `db.properties` 的 url 改成对方的 IP：
```properties
jdbc.url=jdbc:mysql://<MySQL主机IP>:3306/smart_library?useUnicode=true&characterEncoding=utf8&useSSL=false&serverTimezone=Asia/Shanghai&allowPublicKeyRetrieval=true
jdbc.username=<数据库账号>
jdbc.password=<数据库密码>
```
5. 用命令行先验证通不通：`mysql -h<MySQL主机IP> -u<数据库账号> -p -e "select count(*) from smart_library.book;"`

限制：**必须同一局域网**（同一校园网/同一个手机热点）。校园网通常开了客户端隔离，宿舍之间也可能连不通，先测这一步再往下做；跨互联网访问需要内网穿透（frp / cpolar），课程设计不建议折腾。

### 方案三：云数据库（临时共用一个库）

阿里云/腾讯云 MySQL 有免费试用或学生机，所有人连同一台云库。优点是外网随时可用，缺点是 5 个人共用一个库容易互相踩数据，且要额外花钱。程序无需改代码，只改 `db.properties` 的 url / 账号 / 密码。

### 三种方案怎么选

| 场景 | 用哪个 |
|---|---|
| 日常各写各的模块 | 方案一 |
| 5 人一起联调、联调完还要答辩 | 方案一 + 方案二临时切 |
| 有人不在同一网络又想共享数据 | 方案三 |

**结论：日常一律用方案一，方案二只在联调时临时切，切完记得改回 localhost。**

## 5. 数据源配置

复制 `src/main/resources/db.properties.example` 为 `src/main/resources/db.properties`：

```properties
jdbc.driver=com.mysql.cj.jdbc.Driver
jdbc.url=jdbc:mysql://localhost:3306/smart_library?useUnicode=true&characterEncoding=utf8&useSSL=false&serverTimezone=Asia/Shanghai&allowPublicKeyRetrieval=true
jdbc.username=root
jdbc.password=your_password
```

`db.properties` 已加入 .gitignore，**不要提交**，否则每次 pull 都会因为密码不同产生冲突。文件必须位于类路径根目录（Maven 工程即 resources 根，普通 Web 工程放 WEB-INF/classes）。

## 6. 默认账号

| 角色 | 账号 | 密码 | 说明 |
|---|---|---|---|
| 超级管理员 | admin | admin123 | role=0，可管理管理员账号 |
| 普通管理员 | admin2 | admin123 | role=1 |
| 读者 | reader01 ~ reader05 | 123456 | 证号 R20250001 ~ R20250005；reader05 已冻结（status=0），用于测试拦截 |

密码入库前统一 `MD5(明文)` 转 32 位小写十六进制，SQL 与 Java 两端算法一致。

## 7. 初始数据规模

| 表 | 行数 |
|---|---|
| admin | 2（1 超管 + 1 普通） |
| reader | 5 |
| book | 30（6 个分类，馆藏合计 117 册，可借合计 76 册） |
| borrow / reservation / penalty / credit_log / op_log | 0（业务表留空，由测试用例产生） |

## 8. Service 层事务模板

```java
public boolean borrow(int readerId, int bookId) {
    try {
        DBUtil.beginTransaction();
        // 1. 校验：读者状态、信用分、在借册数、是否重复借
        // 2. BookDao.updateAvailableCount(bookId, -1)
        // 3. BorrowDao.insert(borrow)
        DBUtil.commit();
        return true;
    } catch (RuntimeException e) {
        DBUtil.rollback();
        throw e;
    } finally {
        DBUtil.close();
    }
}
```

硬规矩：
1. DaoImpl 只关 ResultSet / PreparedStatement，**永不关 Connection**。
2. Service 每个业务方法 finally 必须 `DBUtil.close()`。
3. Service 不 import `java.sql.Connection`，只碰 DBUtil。
4. Servlet 不写 SQL、不拿 Connection。

## 9. 部署 war

已提供打好的部署包：`dist/smart-library.war`（约 3.1 MB，含 4 个 jar 与编译后的 class）。

部署方式：
1. 把 war 复制到 Tomcat 的 `webapps/` 下
2. 启动 Tomcat，访问 `http://localhost:8080/smart-library/env-check`
3. 若数据库密码不是 123456，启动后改 `webapps/smart-library/WEB-INF/classes/db.properties` 里的 `jdbc.password`，重启 Tomcat

> **war 内包含 `db.properties`（密码 123456，与本书第 6 节默认账号一致）**，目的是让部署开箱即用。
> 该文件的源码副本 `src/main/resources/db.properties` 不进版本库（各人密码不同），war 里这份是打给验收环境用的。
> 换机器或改密码只需改 war 内这一行。

**自己重新打包（推荐，代码改动后必须重打）**：

> 打包临时目录一定放在**项目外面**（下面用 `%TEMP%`）。放在项目内的 `build/` 会让 IDEA 把它误认成第二个 Web 模块，
> 项目树里就会出现两份同名的 `WEB-INF`、`index.jsp`，看着像重复文件。

```bash
# 在【仓库根目录】执行；保证 5 个成员目录的源码都编译进去
set SRC=胡子墨：数据层 + 公共底座/src/main/java
set LIB=胡子墨：数据层 + 公共底座/lib
set TMP=%TEMP%\smart-library-build

# 1. 编译
javac --release 8 -encoding UTF-8 ^
      -cp "%TOMCAT_HOME%\lib\servlet-api.jar;%LIB%\commons-fileupload-1.5.jar;%LIB%\commons-io-2.11.0.jar" ^
      -d "%TMP%\classes" (dir /s /b %SRC%\*.java)

# 2. 组装（复制到项目外的临时目录）
mkdir "%TMP%\war\WEB-INF\classes" "%TMP%\war\WEB-INF\lib"
xcopy web "%TMP%\war" /E /I /Y
xcopy "%TMP%\classes" "%TMP%\war\WEB-INF\classes" /E /I /Y
copy "%LIB%\*.jar" "%TMP%\war\WEB-INF\lib\"
copy "胡子墨：数据层 + 公共底座\src\main\resources\db.properties" "%TMP%\war\WEB-INF\classes\"

# 3. 打包
cd "%TMP%\war" && jar -cf "<仓库根目录>\dist\smart-library.war" .
```

IDEA 里打包更省事：`Project Structure → Artifacts → Web Application: Exploded → Build → Build Artifacts`，
产物路径会自动落在 `out/`（已在 .gitignore 中），不会污染项目树。

## 10. 公共类清单（其他成员可直接调用）

| 类 | 用途 |
|---|---|
| `com.library.util.DBUtil` | 连接、事务 begin/commit/rollback/close、批量执行 `executeBatch` |
| `com.library.util.FileUploadUtil` | 封面上传 `saveCover(request, realPath)`，返回相对路径；失败抛 `UploadException`，message 可直接展示 |
| `com.library.util.SessionKeys` | Session 属性名常量，全组必须用它写登录态 |
| `com.library.util.AuthUtil` | 超管校验 `requireSuperAdmin(...)`、本人校验 `isSelf(...)` |
| `com.library.dao.*Dao` + `impl/*DaoImpl` | 8 张表的增删改查 |
| `com.library.dao.ReportDao` | A09 四条报表 |
| `com.library.filter.CharacterEncodingFilter` | UTF-8 编码 |
| `com.library.filter.LoginFilter` | 登录鉴权 + 读者专属页越权拦截 |
| `com.library.filter.AdminAuthFilter` | `/admin/*` 管理员权限 |

## 11. 全组必须遵守的接口契约

1. **登录态**：Session 属性名只能用 `SessionKeys.LOGIN_READER` / `SessionKeys.LOGIN_ADMIN`，写错 Filter 认不出。
2. **事务**：Service 方法必须 `try { beginTransaction() ... commit() } catch { rollback() } finally { close() }`。
3. **Servlet**：不写 SQL、不 import `java.sql.Connection`；注册全部写进 `web/WEB-INF/web.xml`，不用 `@WebServlet`。
4. **实体**：只用 `com.library.entity` 的 8 个类，禁止自建 DTO 复制字段。
5. **上传**：调 `FileUploadUtil.saveCover(request, getServletContext().getRealPath("/"))`，返回路径直接写 `book.cover_path`。
6. **JSP**：放 `web/WEB-INF/views/<模块>/`，不要在 `web/` 根下堆页面。
7. **读者专属页**：路径要落在 `/reader/`、`/my/`、`/borrow/my`、`/reserve/my` 前缀下（可在 web.xml 的 `readerOnlyPrefixes` 调整），否则管理员越权访问不会被拦。

## 12. 已知问题

1. Service 层未实现（各成员模块），数据层已就绪可被调用。
2. 密码仅 MD5 无盐，课程设计要求范围内可接受。
3. 未配置数据库连接池，直接 DriverManager 建连，高并发下会慢。
4. `book.available_count` 与 `borrow` 表存在冗余，靠「借书/还书同一事务内更新」保证一致。
5. 逾期状态（borrow.status=2）需定时任务或登录时扫描触发，当前无调度器，由管理员手动点「逾期扫描」。
6. 上传已校验体积（2MB）与像素尺寸（60×60 ~ 4096×4096），但未做图片内容安全扫描（如 OCR 敏感词），课程范围外。
7. Session 超时 30 分钟为容器级配置，未做真实 30 分钟等待测试。
8. 管理员账号管理需超管权限，但 Filter 只区分「是否管理员」，Servlet 内必须调 `AuthUtil.requireSuperAdmin`。
9. 图书总量可被改到小于已借出册数（此时可借归 0，但已借记录仍在），Service 层应校验「新总量 >= 在借册数」。

## 13. 假设项（组内需确认）

1. 表名按 8 张：book / reader / admin / borrow / reservation / penalty / credit_log / op_log；不设 category 表（用 `book.category_name`），不设 book_copy 表（用 `total_count / available_count` 聚合）。
2. 状态机：borrow 0 借出 / 1 已还 / 2 逾期；reservation 0 排队中 / 1 已通知可取 / 2 已取书 / 3 已取消 / 4 已过期；penalty 缴费 0 未缴 / 1 已缴；admin.role 0 超管 / 1 普通。
3. 罚金阶梯：1-7 天 0.10 元/天，8-30 天 0.20 元/天，31 天以上 0.50 元/天，单笔上限 50 元。
4. 信用分：初始 100，逾期 -2/天（单条上限 -20），按时归还 +2，缴清罚金 +5，预约违约 -5，区间 0-100；低于 60 由管理员冻结。
5. 借期 30 天，续借 1 次 +15 天。
6. F01-F10 对应关系见 `db/ER.md` 第 4 节，编号口径以组内文档为准。

## 邮箱验证码（真实发信模式）

注册验证码不提供开发演示码：验证码只通过 SMTP 发到注册邮箱，不返回给浏览器；未配置 SMTP 或邮件发送失败时，系统拒绝发码与注册。配置模板为 `src/main/resources/mail.properties.example`，复制为被 gitignore 排除的 `mail.properties`，填写完整的发件邮箱和 SMTP 授权码。部署时须把 `mail.properties` 放进 `WEB-INF/classes/`；不要提交含凭据文件。完整收件/发件邮件链路尚需用有效发件邮箱实测。
