# prompt-log

## 本次提出的问题（原文）

> 这个项目，创建 prompt-log.md 并且在里回答：它有几种使用者？数据存在哪？换一个人能接手吗？如果 1000 人同时用会出什么问题？

以下回答均依据当前仓库代码与本机实际运行结果（Spring Boot 4.1.1 + JDK 21 + MySQL 8.4），涉及并发的部分是按现有配置做的推断，**未做压力测试**，文中会明确标注。

---

## 一、它有几种使用者？

### 结论

系统里有 **3 种登录角色**，加上**未登录的游客**，共 **4 类使用者**：

| 使用者 | 判定依据 | 能做什么 |
| --- | --- | --- |
| 游客（未登录） | `LoginInterceptor` 放行 `/`、`/index`、`/login`、`/register`、静态资源 | 浏览首页、注册、登录；访问其他页面会被跳转到 `/login?required` |
| 普通用户 `USER` | `sys_user.role = 'USER'` | 预约、订单、服务项目、服务人员、入驻申请、站内通知、工作台、统计 |
| 认证服务人员 `STAFF` | `sys_user.role = 'STAFF'` | 与 `USER` 使用同一套用户端页面，只是账号被标记为已通过审核 |
| 管理员 `ADMIN` | `sys_user.role = 'ADMIN'` | 只能使用管理端 `/admin/**`：审核入驻申请、批量审核、审核日志、管理端工作台 |

关键实现点：

- 角色字段在 `src/main/java/com/jiazheng/homeservice/entity/User.java` 的 `role` 字段，取值只有 `USER / STAFF / ADMIN` 三种。
- 路由隔离在 `config/WebMvcConfig.java` 注册了三个拦截器：
  - `LoginInterceptor`：未登录不能进业务页；
  - `UserOnlyInterceptor`：`ADMIN` 访问 `/dashboard`、`/orders/**`、`/staffs/**`、`/apply`、`/my-application` 等用户端路径时，直接重定向到 `/admin`；
  - `AdminInterceptor`：非 `ADMIN` 访问 `/admin/**` 时跳到 `/admin/access-denied`（HTTP 403）。
- 管理员账号由 `config/DataInitializer.java` 在启动时创建：用户名 `admin`、密码 `Admin123456`，代码里写死。
- `STAFF` **不是独立登录体系**：审核通过时 `StaffApplicationService.approve()` 只是把申请人账号的 `role` 改成 `STAFF`，同时往 `staff` 表插一条档案。`staff` 表没有 `user_id` 字段，账号与人员档案之间没有外键，这一点在数据核对时要注意。
- 当前库中的真实分布：`sys_user` 共 6 个账号（`ADMIN` 1、`STAFF` 3、`USER` 2），`staff` 表 5 条档案，数量并不一一对应，说明“账号”和“服务人员档案”确实是两套数据。
- 另外，订单和预约表只存 `customer_name`、`customer_phone`，没有 `user_id`，所以**所有登录用户看到的是同一份订单/预约数据**，并没有“我的订单”隔离。

---

## 二、数据存在哪？

### 1. 业务数据：本机 MySQL 8 的 `home_service` 库

配置在 `src/main/resources/application.yml`：

```yaml
spring:
  datasource:
    url: jdbc:mysql://localhost:3306/home_service?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai&useSSL=false&allowPublicKeyRetrieval=true&createDatabaseIfNotExist=true
    username: root
    password: "123456"
  jpa:
    hibernate:
      ddl-auto: update
    show-sql: true
```

- 数据库账号密码是**明文**写在配置文件里的，且 `createDatabaseIfNotExist=true` 会在首次启动时自动建库。
- 表结构由 Hibernate 根据实体生成/同步（`ddl-auto: update`），项目里**没有 SQL 建表脚本，也没有 Flyway/Liquibase 迁移文件**。
- 库中实际有 8 张表（已用 `information_schema` 核对）：

| 表 | 实体 | 存什么 |
| --- | --- | --- |
| `sys_user` | `User` | 账号、BCrypt 密码、昵称、电话、角色 |
| `service_item` | `ServiceItem` | 服务项目、分类、单价、上下架状态 |
| `staff` | `Staff` | 服务人员档案（与账号无外键） |
| `service_order` | `ServiceOrder` | 订单编号、客户、项目、人员、金额、状态 |
| `appointment` | `Appointment` | 预约日期、时段、地址、状态 |
| `staff_application` | `StaffApplication` | 入驻资料、审核状态、审核人、审核备注 |
| `notification` | `Notification` | 站内通知、已读标记 |
| `audit_log` | `AuditLog` | 审核操作日志 |

- 关联关系：`service_order.item_id → service_item.id`、`service_order.staff_id → staff.id`、`appointment.item_id → service_item.id`、`staff_application.user_id → sys_user.id`、`notification.user_id → sys_user.id`。

### 2. 静态资源：打进 Jar 里

首页图片、CSS、JS 都在 `src/main/resources/static/`（`images/home/hero.jpg`、`images/services/*.jpg`、`css/*.css`、`js/app.js`、`js/admin.js`），随 `home-service-1.0.0.jar` 一起发布，不依赖外部文件服务器。项目没有用户上传功能，因此没有上传目录。

### 3. 登录状态：JVM 内存里的 HttpSession

- `AuthController` 登录成功后执行 `session.setAttribute("loginUser", user)`，把**整个 User 对象（含 BCrypt 密文）**放进 Session。
- 没有引入 Spring Session / Redis，Session 存在内嵌 Tomcat 内存中：重启即全部失效，也无法直接多实例共享。
- 项目没有配置 `server.servlet.session.timeout`，使用容器默认值。

### 4. 其他

- 日志：只配置了 `logging.level.root: info`，输出到控制台，没有文件日志、没有日志切割。
- 没有 Redis、没有消息队列、没有对象存储、没有定时任务表。
- 数据库没有备份脚本，也没有主从/集群配置，数据只在本机这一份 MySQL 里。

---

## 三、换一个人能接手吗？

### 结论

**能接手，属于“读代码 + 跑起来”式的接手，但缺少文档化交接，前期的隐性成本不低。**

### 有利因素（可直接核对）

1. 标准单模块 Maven 工程，`pom.xml` 只依赖 web、data-jpa、thymeleaf、validation、spring-security-crypto、mysql、lombok，没有私有组件。
2. 分层清晰：`controller`（11 个）/ `service`（9 个）/ `repository`（8 个）/ `entity`（8 个），统一构造器注入，没有字段注入。
3. 注释是中文的，类头基本都写了职责，例如 `ServiceOrderService` 写明“自动补齐订单编号、下单时间，并计算总金额”。
4. 业务规则集中：编号与金额在 `ServiceOrderService.save()`，审核联动在 `StaffApplicationService.approve()`，权限在三个拦截器，异常在 `GlobalExceptionHandler`，找起来不散。
5. 页面有公共片段 `templates/fragments/common.html`、`sidebar.html`、`admin.html`，CSS 有 `tokens/base/components/pages` 四层，风格统一，改版不用逐页复制。
6. 统一错误页 `error.html`，400/403/404/405/409/500 都有对应处理，不会只看到 Whitelabel 页。

### 阻碍因素（也是接手时的坑）

1. **没有 README、没有接口文档、没有部署说明**：仓库根目录只有 `pom.xml`、`src`、`target`、`.idea`、`.vscode`、`.screenshots`，没有任何 `.md` 文档。
2. **没有测试**：`pom.xml` 引入了 `spring-boot-starter-test`，但没有 `src/test` 目录，任何改动只能靠手点页面回归。
3. **没有版本管理**：项目根目录没有 `.git`，改坏了无法回滚、也无法看历史决策。
4. **没有数据库迁移**：靠 `ddl-auto: update` 自动改表，字段改名/删列不会自动处理，换环境容易出现“代码能跑、库结构不对”。
5. **凭据硬编码**：`DataInitializer` 里写死 `admin/Admin123456`，`application.yml` 里写死数据库 `root/123456`，接手后必须先改，否则等于公开密码。
6. **没有初始化业务数据**：启动只创建管理员，服务项目、人员、订单都要手工录，新环境打开是空页面，容易误判“功能坏了”。
7. **业务边界靠约定**：例如订单/预约不绑定用户、`staff` 与账号无外键、审核没有乐观锁，这些在代码里没有显式文档说明，接手人只能从表结构反推。
8. **模板与样式体量不小**：24 个 Thymeleaf 模板、约 2600 行 CSS，页面改动需要同时理解 Thymeleaf 表达式和自定义设计变量。
9. **运行环境绑定**：必须本机有 JDK 21 与 MySQL 8.4；没有 Dockerfile、没有启动脚本、没有 CI。

### 接手的最小核对路径

```bash
# 1. 改 application.yml 的数据库账号密码
# 2. 打包并启动
mvn -DskipTests package
java -jar target/home-service-1.0.0.jar
# 3. 打开 http://localhost:8080/ ，用 admin / Admin123456 登录
# 4. 看三处即可摸清权限：WebMvcConfig、三个 Interceptor、User.role
# 5. 看两处即可摸清业务：ServiceOrderService.save()、StaffApplicationService.approve()
```

---

## 四、如果 1000 人同时用会出什么问题？

> 说明：项目没有做过压测，也没有任何容量配置；下面是按代码与 Spring Boot 默认值推断的真实瓶颈。当前 `application.yml` 里**没有** `server.tomcat.*`、`spring.datasource.hikari.*`、`spring.servlet.session.*` 任何一项配置，因此全部走默认值。

### 1. Web 线程先被打满

- 内嵌 Tomcat 默认 `max-threads=200`、`accept-count=100`、`max-connections=8192`。
- 1000 个请求同时进来时，只有 200 个能被处理，其余进入等待队列；队列满 100 后，新连接会被拒绝，浏览器表现为**一直转圈、连接被重置或 `ERR_CONNECTION_REFUSED`**。
- 这台机器同时还要跑 MySQL 和 IDE，CPU 竞争会让单请求耗时进一步放大。

### 2. 数据库连接池只有 10 个连接

- 未配置 HikariCP，默认 `maximum-pool-size=10`、`connection-timeout=30000ms`。
- 一个页面请求里往往不止一次查库（首页 3 次 count + 2 次列表；统计页约 11 次聚合查询），10 个连接很快被占满，后面的请求开始排队。
- 排队超过 30 秒会抛 `SQLTransientConnectionException: Connection is not available, request timed out after 30000ms`，被 `GlobalExceptionHandler` 的兜底分支接住，用户看到 **500“服务器开小差了”**。
- 现场表现是：前几十秒页面只是慢，随后成片 500，且越刷新越糟。

### 3. 数据库本身扛不住当前查询写法

- 订单检索用 `like concat('%', :keyword, '%')`（`ServiceOrderRepository.search`），前后通配符**用不上索引**，数据量一大就是全表扫描。
- 分页依赖 Spring Data 的 `count` 查询，每翻一页都要再扫一遍匹配行；`service_order` 上只有主键、`order_no` 唯一索引和两个外键索引，`service_time`、`status`、`customer_name` 都没有索引。
- 统计页每次访问都会重复执行 `count(*)`、`count by status`、`sum(totalAmount)`、按分类/按月份分组等约 11 条聚合 SQL（`StatisticsService` 里多个方法还会重复调用 `totalRevenue()`、`orderCount()`），**没有任何缓存**；1000 人里只要有几十人反复刷新统计页，MySQL CPU 就会被打满，并拖慢所有写操作。
- 首页对游客也实时执行 3 次 `count` 和 2 次列表查询，流量高峰时“最轻的页面”也会压到数据库。

### 4. CPU 被模板编译、SQL 日志和 BCrypt 吃掉

- `thymeleaf.cache: false`：每次渲染都要重新解析模板，并发高时 CPU 大量消耗在模板解析上，而不是业务逻辑。
- `show-sql: true` + `format_sql: true`：每条 SQL 都格式化后打控制台，日志 I/O 是同步的，高并发下会明显拖慢响应，还会快速撑大控制台缓冲。
- 登录/注册使用 `new BCryptPasswordEncoder()` 默认强度 10，单次 `matches/encode` 大约几十毫秒级 CPU；若出现集中登录（例如活动开始），CPU 会被密码哈希占满，形成“越登录越慢”的正反馈。
- 系统没有验证码、没有登录失败锁定、没有限流，恶意或脚本化的高频登录会直接放大上面的 CPU 问题。

### 5. 会话与扩展性

- Session 存在单个 JVM 内存里，没有 Redis/Spring Session。要加机器只能靠粘性会话，否则用户会在实例间“掉登录”；重启一次，1000 人全部被踢回登录页。
- 单实例 + 单 MySQL 是明确的单点：Tomcat 进程挂掉、MySQL 挂掉，整站不可用；`ddl-auto: update` 还会在每次启动时检查和改表，发布瞬间可能出现短暂锁表。
- 静态资源由内嵌 Tomcat 直接返回，没有 Nginx、没有 CDN、没有显式缓存头；首页大图在弱网下会进一步拉长首屏时间。

### 6. 并发写入会出现数据不一致

- 审核没有乐观锁：`StaffApplication` 没有 `@Version`，`approve()` 是“先查状态再改”的 `requirePending()` 模式。两个管理员同时点“通过”时，两个事务都可能读到“待审核”，最终**重复生成两条 `staff` 档案、两条审核通知**，而申请只应通过一次。
- 订单状态快捷更新是“查出来改字段再保存”（`ServiceOrderService.updateStatus`），并发修改同一订单时后写覆盖先写，没有冲突提示。
- 订单号是“时间戳毫秒 + 4 位随机数”，高并发下有小概率重复，靠 `order_no` 唯一约束兜底，表现为偶发 409“存在重复数据”。

### 7. 真实观感（按当前配置推断）

| 并发规模 | 预期现象 |
| --- | --- |
| 1000 人在线、几十人同时操作 | 大部分页面可用，统计页明显变慢（秒级），登录偶发卡顿 |
| 1000 人同时点提交/刷新 | Tomcat 队列堆积，响应从百毫秒级涨到数秒，随后出现 30 秒连接池超时和成片 500 |
| 1000 人同时登录 | BCrypt + 模板解析争抢 CPU，登录接口最慢，可能拖垮已经登录用户的页面 |
| 两名管理员同时审核同一申请 | 可能出现重复服务人员档案与重复通知 |

### 8. 想撑住 1000 人，按优先级要补的东西（当前均未实现）

1. 打开模板缓存、关闭 `show-sql`/`format_sql`，生产环境改 `logging` 级别。
2. 显式配置 Tomcat 线程数、Hikari 连接池（如 30–50）与连接超时，配 Nginx 做前置与静态资源缓存。
3. 给 `service_order.service_time/status/customer_name`、`staff_application.status` 等加索引；关键词检索改为前缀匹配或全文检索；统计结果加缓存或定时汇总表。
4. 登录加限流/验证码/失败锁定；会话迁移到 Redis；至少两台实例 + 负载均衡。
5. 审核加 `@Version` 或 `select ... for update`，把“查状态—改状态—建档案”放进同一把锁；订单状态更新同样处理。
6. 数据库做主从与定时备份，补监控（连接池、慢 SQL、JVM、错误率）和告警。

---

## 附：本文核对依据

- 实体与角色：`src/main/java/com/jiazheng/homeservice/entity/User.java`、`Staff.java`、`ServiceOrder.java`、`StaffApplication.java`
- 权限：`config/WebMvcConfig.java`、`interceptor/LoginInterceptor.java`、`UserOnlyInterceptor.java`、`AdminInterceptor.java`
- 认证与会话：`controller/AuthController.java`、`service/UserService.java`
- 审核联动：`service/StaffApplicationService.java`
- 数据访问：`repository/ServiceOrderRepository.java`、`service/StatisticsService.java`
- 配置：`src/main/resources/application.yml`（无 Tomcat / Hikari / Session 自定义项）
- 初始化：`config/DataInitializer.java`
- 运行核对：`mysql -uroot -p home_service -e "show tables;"` 得到 8 张表；`select role,count(*) from sys_user group by role;` 得到 1 个管理员、3 个 STAFF、2 个 USER。
