# 智慧图书借阅与信用管理系统（Smart Library Management System）

基于原生 **Java 8 + JSP + Servlet 4.0（Tomcat 9）+ JavaBean + JDBC（MySQL 8.0）** 手写构建的零框架 MVC 图书借阅与信用管理平台，内置联动真实馆藏数据的 **AI 馆藏智能问答助手**，并配套 **400+ 项自动化断言与多轮跨表不变量冒烟测试**。

全项目不依赖 Spring / MyBatis / Hibernate 等第三方开发框架，所有 Servlet 与三级鉴权 Filter 统一在 `web.xml` 显式声明，分层清晰（`Entity → DAO → Service → Servlet → JSP`），聚焦解决**高并发借书防超借**、**预约到书库存锁定一致性**、**阶梯逾期罚金与信用分幂等联动**三大真实工程问题。

---

## 核心技术与业务亮点

### 1. 高并发防超借：条件原子更新 + `ThreadLocal` 统一事务底座
- **防超借行锁更新**：摒弃「先查库存再扣减」的竞态写法，将库存边界判断下沉至单条 SQL 条件更新，借助 InnoDB 行级锁保证原子性：
  ```sql
  UPDATE book
  SET available_count = available_count + ?
  WHERE book_id = ? AND available_count + ? >= 0;
  ```
  *实测验证：50 线程并发争抢同一本仅剩 4 册的图书，成功 4 笔、拦截 46 笔、0 异常、库存不出现负值。*
- **无侵入事务收口（`DBUtil`）**：基于 `ThreadLocal<Connection>` 管理事务生命周期，Service 层仅调用 `beginTransaction / commit / rollback / close`；`close()` 自动检测未收尾事务并触发回滚告警，后台管理写操作与 `op_log` 审计日志同事务原子落盘。

### 2. 预约排队与到书保留闭环
- 预约队列按 `queue_no` 维护排队位次，取消或过期后队列序号自动顺延前移（`reorderQueue`）。
- **到书保留不回流**：读者归还图书时若存在排队预约，系统**不会将该册释放回公共可借池**，而是直接为队首读者锁定保留 2 天并记录 `notify_time / expire_time`；保留期超时自动释放或顺延至下一位，并联动扣减违约信用分，确保页面展示的「可借册数」即「当前可立刻借走的册数」。

### 3. 阶梯逾期罚金与可追溯信用分联动
- **三档阶梯计费（单笔封顶 50 元，网关幂等防重扣）**：
  - 逾期 1–7 天：`0.10 元/天`
  - 逾期 8–30 天：`0.20 元/天`
  - 逾期 31 天及以上：`0.50 元/天`
- **信用分动态奖惩**：初始信用分按规则动态调整（按时归还 `+2`、缴清罚金 `+5`、预约违约 `-5`、逾期每日 `-2` 且单笔封顶 `-20`；低于 `60 分` 或存在未缴罚金自动限制借书）。每次变动均写入 `credit_log`（含变动前后分值、原因与关联业务单号），完整可追溯。

### 4. 三层权限链路与五重文件上传安全校验
- **三级 Filter 鉴权链**：`CharacterEncodingFilter`（全站 UTF-8）→ `LoginFilter`（路径白名单与读者路由保护）→ `AdminAuthFilter`（`/admin/*` 后台隔离与超级管理员细粒度校验 `AuthUtil.requireSuperAdmin`）。
- **认证加固**：登录内置零临时文件内存流式 **4 位数字图形验证码**；读者注册支持 **SMTP 邮箱验证码校验**与 6 款预设圆形头像选择。
- **图书封面上传五重校验**：Multipart 请求检查 → 扩展名白名单 → Content-Type 校验 → **文件头魔数校验（JPEG `FF D8 FF` / PNG `89 50 4E 47`）防改后缀伪造** → `ImageIO` 实际解码与像素尺寸边界（`60×60 ~ 4096×4096`）校验。

### 5. AI 馆藏智能问答助手与公开数据大屏
- **AI 馆藏助手（`AgentChatServlet`）**：接入实时馆藏总量与可借余量数据，支持自然语言咨询馆藏检索、借期/续借规则、阶梯罚金与信用分口径；支持配置外部兼容大模型 API（`agent.properties`）并在未配置密钥时无缝降级为本地规则问答引擎。
- **未登录门户可视化大屏（`/public/stats`）**：登录页左侧实时展示脱敏聚合指标（馆藏总册数、注册读者数、今日借出量、热门借阅 TOP5、近 7 日借还趋势）。

---

## 系统架构

```mermaid
flowchart TB
    subgraph Client["浏览器视图层（JSP + JSTL + 原生 XHR/Fetch）"]
        PublicUI["公开数据大屏登录门户 / 注册验证码"]
        ReaderUI["读者端：即输即搜馆藏 / 借阅续借 / 预约排队 / 罚金与信用流水 / AI 助手"]
        AdminUI["管理端：图书与封面管理 / 柜台代借代还与遗失核销 / 读者与超管权限 / 四维统计报表 / 审计日志"]
    end

    subgraph FilterChain["Servlet 4.0 三级过滤器链（web.xml 无注解配置）"]
        F1["CharacterEncodingFilter"] --> F2["LoginFilter"] --> F3["AdminAuthFilter"]
    end

    subgraph Core["业务与数据访问层（纯手写 MVC + JDBC）"]
        Servlets["Servlet 控制层\n(参数校验 / 会话与响应分发)"]
        Services["Service 业务规则层\n(借书五步校验 / 预约顺延 / 阶梯罚金 / 遗失赔偿 / AI 问答守卫)"]
        DAOs["9 大 DAO 接口 & JDBC 实现\n(85 个数据访问方法 / PreparedStatement / 时间类型归一化)"]
        DBUtil["DBUtil 事务管理器\n(ThreadLocal 连接绑定 / 未提交自动回滚保护)"]
    end

    MySQL[("MySQL 8.0 (smart_library)\n8 张核心表 + InnoDB 条件行锁")]

    PublicUI & ReaderUI & AdminUI --> FilterChain --> Servlets --> Services --> DAOs --> DBUtil --> MySQL
```

---

## 界面预览

| 登录门户与实时馆藏大屏 | 读者注册与头像选择 |
| :---: | :---: |
| ![登录门户](%E5%86%AF%E5%9B%9B%E8%B6%85%EF%BC%9A%E8%AF%BB%E8%80%85%E7%AB%AF%E8%B4%A6%E5%8F%B7%E4%B8%8E%E6%A3%80%E7%B4%A2/screenshots/S2-2-login.png) | ![读者注册](%E5%86%AF%E5%9B%9B%E8%B6%85%EF%BC%9A%E8%AF%BB%E8%80%85%E7%AB%AF%E8%B4%A6%E5%8F%B7%E4%B8%8E%E6%A3%80%E7%B4%A2/screenshots/S2-1-register.png) |
| **馆藏图书即输即搜** | **图书详情、借阅与预约状态** |
| ![馆藏检索](%E5%86%AF%E5%9B%9B%E8%B6%85%EF%BC%9A%E8%AF%BB%E8%80%85%E7%AB%AF%E8%B4%A6%E5%8F%B7%E4%B8%8E%E6%A3%80%E7%B4%A2/screenshots/S2-3-list.png) | ![图书详情](%E5%86%AF%E5%9B%9B%E8%B6%85%EF%BC%9A%E8%AF%BB%E8%80%85%E7%AB%AF%E8%B4%A6%E5%8F%B7%E4%B8%8E%E6%A3%80%E7%B4%A2/screenshots/S2-4-detail.png) |

---

## 模块划分与目录结构

项目采用多模块分包协同结构，构建脚本自动汇总 5 个业务源码目录并组装为标准 Web 应用（`/smart-library`）：

```text
smart-library/
├── web/                              # 公共 Web 根目录（web.xml、管理端登录、公共样式与 JSP 视图）
├── sql/                              # 统一建库建表脚本（smart_library.sql）与演示种子数据
├── 胡子墨：数据层 + 公共底座/          # 8 大实体、9 个 DAO 接口与实现、DBUtil 事务底座、三级 Filter、封面上传、AI 助手与公开大屏接口
├── 冯四超：读者端账号与检索/           # 读者登录/图形验证码、注册、个人资料与头像、即输即搜馆藏检索与图书详情
├── 卢俊翔：借阅核心业务/               # 借书五项规则校验、归还、续借、预约排队与到书保留流转
├── 徐翊晋：信用与罚金/                 # 逾期扫描、三档阶梯罚金核算、罚金缴纳与信用分变更流水（credit_log）
├── 黄子健：管理端全量/                 # 图书 CRUD 与上下架、库存调整、柜台代借代还、遗失赔偿登记、读者/管理员管理、统计报表与操作审计
├── .dev/build-deploy.ps1             # 免 IDEA 全量编译并热部署至本地 Tomcat 脚本
├── .selftest/                        # Java 单元/并发/事务自测套件与 Python 全站冒烟/越权测试脚本
├── deploy/                           # WAR 包构建与自动化远端部署脚本
├── 配置IDEA工程.ps1                   # 自动探测本机 JDK 8 / Tomcat 9 生成跨机器 IDEA 工程配置
├── 一键更新启动.bat / .ps1             # Windows 一键编译、部署、启动 Tomcat 并打开浏览器
└── 系统亮点总结.md / 集成审计报告.md   # 架构亮点、接口契约审计与测试验收文档
```

---

## 快速启动

### 1. 环境准备

| 组件 | 版本要求 | 说明 |
| :--- | :--- | :--- |
| **JDK** | **1.8（JDK 8）** | 使用 Java 8 标准语法 |
| **Apache Tomcat** | **9.0.x** | Servlet 4.0（`javax.servlet.*` 命名空间，请勿使用 Tomcat 10+） |
| **MySQL** | **8.0.x** | 字符集 `utf8mb4` |

### 2. 初始化数据库

在 MySQL 8.0 中执行建库与初始数据脚本（自动创建 `smart_library` 库、8 张核心表及 30 本馆藏、读者与管理员基准数据）：

```bash
mysql -uroot -p --default-character-set=utf8mb4 < "胡子墨：数据层 + 公共底座/db/smart_library.sql"
```

### 3. 配置数据源（可选：邮件与 AI 助手）

1. 将 `胡子墨：数据层 + 公共底座/src/main/resources/db.properties.example` 复制为同目录下的 `db.properties`，填入本机 MySQL 密码（运行构建脚本时若缺失也会自动从模板生成）。
2. *（可选）* 如需启用注册邮箱发码，复制 `mail.properties.example` 为 `mail.properties` 并配置 SMTP 授权码；如需接入外部大模型驱动 AI 馆藏助手，在 `WEB-INF/classes/agent.properties` 中配置兼容接口密钥（未配置时自动使用内置本地规则引擎应答）。

### 4. 编译与运行（两种方式任选）

#### 方式 A：命令行一键编译部署到 Tomcat（无需打开 IDEA）
```powershell
powershell -ExecutionPolicy Bypass -File .\.dev\build-deploy.ps1
```
编译 5 个模块源码并组装至本机 Tomcat `webapps/smart-library` 后，执行 `启动系统.bat`（或运行 Tomcat `bin\catalina.bat run`）。

#### 方式 B：使用 IntelliJ IDEA Ultimate 打开
在仓库根目录运行自动配置脚本（自动探测本机 JDK 8 与 Tomcat 9 并生成 `.idea/` 与 `smart-library.iml`）：
```powershell
powershell -ExecutionPolicy Bypass -File .\配置IDEA工程.ps1
```
随后用 IDEA 打开仓库根目录，直接启动 Tomcat 运行配置即可。

### 5. 环境自检与访问入口

- **环境健康检查**：`http://localhost:8080/smart-library/env-check`（五项绿灯即表示 JDBC 与 8 张表全部就绪）
- **读者端登录门户**：`http://localhost:8080/smart-library/login`
- **管理端登录入口**：`http://localhost:8080/smart-library/adminLogin.jsp`

---

## 默认测试账号

| 门户入口 | 角色 | 账号 / 借书证号 | 默认密码 |
| :--- | :--- | :--- | :--- |
| **读者端** | 读者测试号 | `R20250001` ~ `R20250005` | `123456` |
| **管理端** | 超级管理员 / 管理员 | `admin` / `admin2` | `admin123` |

---

## 自动化测试套件

仓库 `.selftest/` 目录内置超过 **400 项自动化断言**，覆盖 DAO 全方法、事务回滚、50 线程并发抢借、空值安全、越权模糊测试与跨表数据不变量回归：

```powershell
# 全站多轮业务冒烟 + 11 项跨表数据不变量校验（库存恒等式、信用流水一致性等）
python .selftest/smoke_loop.py http://localhost:8080/smart-library 3

# 异常参数、越权访问与安全边界回归测试
python .selftest/brute_test.py http://localhost:8080/smart-library
```

---

## License

MIT License
