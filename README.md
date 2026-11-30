# 家政上门服务平台（home-service）

基于 Spring Boot 4 + Thymeleaf + Spring Data JPA + MySQL 8 的家政服务管理系统。项目包含用户端与管理员端两套相互隔离的界面体系，覆盖服务展示、在线预约、订单管理、服务人员入驻审核、站内通知与数据统计等完整流程。

- 仓库地址：<https://gitee.com/chang-hao-0407/home-service>
- 默认分支：`master`
- 运行方式：Spring Boot 单体应用，内嵌 Tomcat，默认端口 `8080`

---

## 目录

- [1. 项目简介](#1-项目简介)
- [2. 功能特性](#2-功能特性)
- [3. 角色与权限边界](#3-角色与权限边界)
- [4. 技术栈](#4-技术栈)
- [5. 系统架构](#5-系统架构)
- [6. 目录结构](#6-目录结构)
- [7. 快速开始](#7-快速开始)
- [8. 页面路由](#8-页面路由)
- [9. JSON API](#9-json-api)
- [10. 数据模型](#10-数据模型)
- [11. 管理后台说明](#11-管理后台说明)
- [12. 配置项](#12-配置项)
- [13. 构建与部署](#13-构建与部署)
- [14. 安全说明](#14-安全说明)
- [15. 已知限制](#15-已知限制)
- [16. 项目文档](#16-项目文档)

---

## 1. 项目简介

平台面向家政服务场景，提供从服务浏览、预约下单到服务人员入驻审核的完整闭环：

- **普通用户**可以浏览服务项目与服务团队、创建预约与订单、查看经营数据、接收站内通知，并提交家政人员入驻申请。
- **服务人员**由入驻申请审核通过后自动升级，拥有用户端全部能力，同时生成平台服务人员档案。
- **管理员**拥有独立的管理后台，只能访问入驻申请审核、审核日志与审核数据看板，不会看到任何用户端功能与页面。

系统在 **路由、权限、视图** 三个层面实现用户端与管理端的彻底隔离：

- 管理员登录后直接进入 `/admin`，无法访问用户端首页、登录页、注册页及业务页面。
- 普通用户访问 `/admin/**` 会被拒绝并返回 403。
- 管理端使用独立布局与左侧导航，不渲染用户端导航、侧栏或业务入口。

---

## 2. 功能特性

### 2.1 用户端

| 模块 | 说明 |
| --- | --- |
| 首页展示 | 平台介绍、服务项目、服务团队、服务流程与预约入口；管理员访问会自动跳转管理后台 |
| 注册 / 登录 / 退出 | Session 登录，BCrypt 密码校验；登录后进入 `/dashboard` |
| 工作台 | 服务项目数、服务人员数、订单数、预约数、营收、最近订单、最近预约、最近通知 |
| 数据统计 | 订单量、完成量、营收、客单价、完成率、订单状态分布、服务分类分布、月度营收、热门项目 |
| 服务项目 | 项目列表、新增、编辑、删除、上下架与价格维护 |
| 服务人员 | 人员列表、新增、编辑、删除、在职状态与档案维护 |
| 订单管理 | 创建/编辑订单、订单状态流转（待服务 / 服务中 / 已完成 / 已取消）、删除 |
| 预约管理 | 创建/编辑/删除预约、预约成功页、预约状态展示 |
| 站内通知 | 通知列表、未读角标、全部标记已读 |
| 入驻申请 | 提交家政人员资料、查看当前申请与历史记录、查看审核结果 |

### 2.2 管理员端

| 模块 | 说明 |
| --- | --- |
| 管理后台首页 | 审核业务概览、待审核申请、最近审核动态、管理员功能入口 |
| 数据可视化 | 审核状态分布、近 6 个月审核处理量 |
| 入驻申请审核 | 多条件分页查询、查看详情、单条通过/驳回、批量审核 |
| 审核操作日志 | 按操作人、动作、对象等条件检索审核记录，全程可追溯 |

审核通过后系统自动完成：

1. 申请人角色由 `USER` 升级为 `STAFF`；
2. 生成服务人员档案，并展示在用户端服务团队中；
3. 向申请人发送站内通知；
4. 写入审核操作日志。

### 2.3 管理后台交互

- 左侧多级侧边栏：后台首页、审核管理、申请审核、审核操作日志。
- 桌面端支持整体收起/展开，状态保存在浏览器本地。
- 小屏幕自动切换为抽屉式导航，支持遮罩关闭。
- 后台内部导航采用无刷新切换：`fetch` 获取目标页面并局部替换主内容区，配合 History API 支持前进/后退。
- 当前激活菜单有独立高亮样式，并同步 `aria-current`。
- 审核表单等 POST 操作仍走服务端提交与重定向，保证数据写入可靠。

---

## 3. 角色与权限边界

| 角色 | 说明 | 登录后入口 | 可访问范围 |
| --- | --- | --- | --- |
| 游客 | 未登录用户 | `/` | 首页、登录、注册 |
| `USER` | 注册后的默认角色 | `/dashboard` | 用户端全部业务页面 |
| `STAFF` | 入驻审核通过后升级 | `/dashboard` | 用户端全部业务页面 |
| `ADMIN` | 平台管理员 | `/admin` | 仅管理后台 |

隔离规则：

- `ADMIN` 访问 `/`、`/index`、`/login`、`/register`、`/dashboard`、`/statistics`、订单、预约、服务项目、服务人员、通知、入驻申请等用户端路由时，统一重定向到 `/admin`。
- `USER` / `STAFF` 访问 `/admin/**` 时返回 403。
- 未登录用户访问受保护页面时重定向到登录页，登录成功后回到原目标页面（管理员只能回到管理端页面）。

---

## 4. 技术栈

| 分类 | 技术 |
| --- | --- |
| 语言 | Java 21 |
| 框架 | Spring Boot 4.1.1 |
| Web | Spring MVC、Thymeleaf |
| 持久层 | Spring Data JPA、Hibernate |
| 数据库 | MySQL 8.x |
| 密码加密 | Spring Security Crypto（BCrypt） |
| Token | 自实现 HS256 JWT（HMAC-SHA256） |
| 参数校验 | Jakarta Bean Validation |
| 构建 | Maven |
| 前端 | 原生 HTML / CSS / JavaScript，无前端框架、无第三方图表库 |
| 运行容器 | 内嵌 Tomcat |

---

## 5. 系统架构

```text
浏览器（用户端 / 管理端）
        │
        ▼
┌──────────────────────────────────────────────┐
│ Spring MVC 控制层                            │
│  ├─ 页面控制器（Thymeleaf 视图）             │
│  └─ JSON API（注册 / 登录 Token）            │
├──────────────────────────────────────────────┤
│ 权限层                                       │
│  ├─ LoginInterceptor       登录校验          │
│  ├─ UserOnlyInterceptor    用户端/管理端隔离 │
│  └─ AdminInterceptor       管理员校验        │
├──────────────────────────────────────────────┤
│ 业务层                                       │
│ 认证、预约、订单、项目、人员、审核、通知、    │
│ 统计、审计日志                               │
├──────────────────────────────────────────────┤
│ 持久层（Spring Data JPA + 8 个 Repository）  │
└──────────────────────────────────────────────┘
        │
        ▼
MySQL 8：home_service 数据库（8 张业务表）
```

- 页面登录态保存在 `HttpSession`。
- JSON API 使用 Token，不读写 Session。
- 管理端页面与用户端页面使用两套独立的 Thymeleaf 布局碎片。

---

## 6. 目录结构

```text
home-service/
├─ pom.xml
├─ README.md
├─ .gitignore
├─ src/main/java/com/jiazheng/homeservice/
│  ├─ HomeServiceApplication.java
│  ├─ config/          # Web 配置、数据初始化、密码编码器
│  ├─ controller/      # 页面控制器 + JSON API
│  ├─ dto/             # API 请求/响应模型
│  ├─ entity/          # 8 个 JPA 实体
│  ├─ exception/       # 业务异常与错误码
│  ├─ interceptor/     # 登录 / 角色隔离拦截器
│  ├─ repository/      # Spring Data JPA 仓储
│  └─ service/         # 业务服务与统计
├─ src/main/resources/
│  ├─ application.yml
│  ├─ static/
│  │  ├─ css/          # tokens / base / components / pages
│  │  ├─ js/           # app.js、admin.js
│  │  └─ images/       # 首页与服务图片
│  └─ templates/
│     ├─ admin/        # 管理端页面
│     ├─ fragments/    # 公共布局与导航碎片
│     └─ ...           # 用户端页面
├─ backend/db/         # 数据库参考脚本（schema / seed）
├─ docs/               # 需求、架构、数据库、权限与错误码文档
└─ prompt-log.md       # 项目问答记录
```

---

## 7. 快速开始

### 7.1 环境要求

- JDK 21
- Maven 3.9+
- MySQL 8.x（本地默认 `localhost:3306`）

### 7.2 准备数据库

`src/main/resources/application.yml` 默认配置：

```yaml
spring:
  datasource:
    url: jdbc:mysql://localhost:3306/home_service?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai&useSSL=false&allowPublicKeyRetrieval=true&createDatabaseIfNotExist=true
    username: root
    password: "123456"
  jpa:
    hibernate:
      ddl-auto: update
```

请将用户名、密码改为本机 MySQL 实际账号。连接参数 `createDatabaseIfNotExist=true` 会在首次启动时自动创建 `home_service` 数据库，`ddl-auto: update` 会自动建表并同步结构。

### 7.3 启动应用

```bash
# 开发模式
mvn spring-boot:run

# 或打包后运行
mvn clean package -DskipTests
java -jar target/home-service-1.0.0.jar
```

启动后访问：

- 用户端首页：<http://localhost:8080/>
- 登录页：<http://localhost:8080/login>
- 管理后台：<http://localhost:8080/admin>

### 7.4 默认管理员账号

应用首次启动时由 `DataInitializer` 自动创建：

| 用户名 | 密码 | 角色 |
| --- | --- | --- |
| `admin` | `Admin123456` | `ADMIN` |

> 生产环境请修改默认管理员密码，并避免在仓库中保存真实数据库凭据。

### 7.5 初始数据说明

首次启动仅自动创建管理员账号。服务项目、服务人员、订单等业务数据需要登录后在页面中录入。

`backend/db/schema.sql` 与 `backend/db/seed.sql` 是数据库设计与测试数据参考脚本，应用启动时不会自动执行。

---

## 8. 页面路由

### 8.1 公开页面

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/`、`/index` | 用户端首页（管理员会重定向到 `/admin`） |
| GET | `/login` | 登录页 |
| POST | `/login` | 提交登录 |
| GET | `/register` | 注册页 |
| POST | `/register` | 提交注册 |
| GET | `/logout` | 退出登录 |

### 8.2 用户端（`USER` / `STAFF`）

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/dashboard` | 工作台 |
| GET | `/statistics` | 数据统计看板 |
| GET | `/items` | 服务项目列表 |
| GET | `/items/new`、`/items/edit/{id}` | 项目新增 / 编辑 |
| POST | `/items/save` | 保存项目 |
| POST | `/items/delete/{id}` | 删除项目 |
| GET | `/staffs` | 服务人员列表 |
| GET | `/staffs/new`、`/staffs/edit/{id}` | 人员新增 / 编辑 |
| POST | `/staffs/save` | 保存人员 |
| POST | `/staffs/delete/{id}` | 删除人员 |
| GET | `/orders` | 订单列表 |
| GET | `/orders/new`、`/orders/edit/{id}` | 订单新增 / 编辑 |
| POST | `/orders/save` | 保存订单 |
| POST | `/orders/status/{id}` | 修改订单状态 |
| POST | `/orders/delete/{id}` | 删除订单 |
| GET | `/appointments` | 预约列表 |
| GET | `/appointments/new`、`/appointments/edit/{id}` | 预约新增 / 编辑 |
| GET | `/appointments/{id}/success` | 预约成功页 |
| POST | `/appointments/save` | 保存预约 |
| POST | `/appointments/delete/{id}` | 删除预约 |
| GET / POST | `/apply` | 提交入驻申请 |
| GET | `/my-application` | 我的入驻申请 |
| GET | `/notifications` | 站内通知 |
| POST | `/notifications/read-all` | 全部标记已读 |

### 8.3 管理端（`ADMIN`）

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/admin` | 管理后台首页 |
| GET | `/admin/applications` | 入驻申请审核列表（支持关键词、状态、分页） |
| GET | `/admin/applications/{id}` | 申请详情 |
| POST | `/admin/applications/{id}/approve` | 审核通过 |
| POST | `/admin/applications/{id}/reject` | 审核驳回 |
| POST | `/admin/applications/batch` | 批量审核 |
| GET | `/admin/logs` | 审核操作日志 |
| GET | `/admin/access-denied` | 无权限提示页 |

---

## 9. JSON API

当前 JSON API 仅提供账号注册与登录签发 Token，不读写 Session；页面登录仍由 `AuthController` 使用 Session 处理。

统一响应结构：

```json
{
  "code": 0,
  "message": "ok",
  "data": {}
}
```

### 9.1 注册

`POST /api/v1/auth/accounts`

```json
{
  "username": "zhangsan",
  "phone": "13800000000",
  "password": "Passw0rd!",
  "nickname": "张三"
}
```

字段规则：

- `username`：3–20 个字符，必填
- `phone`：中国大陆手机号，必填
- `password`：8–64 个字符，必填
- `nickname`：可选，最长 50 个字符

成功响应：

```json
{
  "code": 0,
  "message": "ok",
  "data": {
    "id": 1,
    "username": "zhangsan",
    "nickname": "张三",
    "role": "USER"
  }
}
```

### 9.2 登录并签发 Token

`POST /api/v1/auth/tokens`

```json
{
  "account": "zhangsan",
  "password": "Passw0rd!"
}
```

`account` 支持用户名或手机号。成功响应：

```json
{
  "code": 0,
  "message": "ok",
  "data": {
    "token": "<JWT>",
    "tokenType": "Bearer",
    "expiresIn": 7200,
    "expiresAt": "2026-11-30T23:59:59Z",
    "userId": 1,
    "username": "zhangsan",
    "role": "USER"
  }
}
```

Token 采用 HS256 签名，payload 包含 `sub`（用户 ID）、`role`、`iat`、`exp`。

### 9.3 错误码

| 错误码 | HTTP | 含义 |
| --- | --- | --- |
| `10001` | 400 | 参数校验失败 |
| `20001` | 401 | 用户名或密码错误（不区分具体原因） |
| `40001` | 409 | 用户名已被注册 |
| `40002` | 409 | 手机号已被注册 |
| `40003` | 409 | 用户名或手机号已被注册（并发兜底） |
| `50001` | 500 | 服务器内部异常 |

完整错误码说明见 [docs/error-codes.md](docs/error-codes.md)。

---

## 10. 数据模型

应用通过 JPA 管理以下 8 张业务表：

| 表名 | 说明 |
| --- | --- |
| `sys_user` | 用户账号，包含角色、昵称、手机号、BCrypt 密码 |
| `service_item` | 服务项目，包含分类、价格、单位、时长、上下架状态 |
| `staff` | 服务人员档案，包含服务类型、经验、评分、在职状态 |
| `service_order` | 订单主表，包含订单号、客户信息、项目、数量、金额、状态 |
| `appointment` | 预约单，包含联系人、服务日期、时间段、地址与状态 |
| `staff_application` | 家政人员入驻申请，包含资料、审核状态、审核人与备注 |
| `notification` | 站内通知，包含类型、内容、已读标记 |
| `audit_log` | 审核操作日志，记录操作人、对象、动作、备注与时间 |

核心关系：

```text
sys_user 1 ── N staff_application
sys_user 1 ── N notification
staff_application 1 ── 1 staff（审核通过后自动创建）
service_order N ── 1 service_item
service_order N ── 1 staff
```

`backend/db/schema.sql` 提供完整数据库设计参考，包含支付、退款、评价、投诉、权限等扩展表；当前运行版本实际使用的实体以上述 8 张表为准。

---

## 11. 管理后台说明

管理端采用独立布局：

- 顶部栏：平台标识、导航开关、管理员身份、退出登录。
- 左侧导航：后台首页、审核管理、申请审核（全部 / 待审核 / 已通过 / 已驳回）、审核操作日志。
- 主内容区：统计卡片、审核图表、待审核列表、审核动态与功能入口。

管理端首页图表：

1. **审核状态分布**：待审核 / 已通过 / 已驳回数量与占比；
2. **近 6 个月审核处理量**：按审核操作时间统计通过 / 驳回次数。

图表由服务端聚合数据、Thymeleaf 渲染，无第三方图表库依赖。

无刷新导航说明：

- 侧边栏菜单、站内链接、筛选表单的 GET 请求通过 `fetch` 局部替换 `.admin-main`。
- 使用 `history.pushState` / `popstate` 同步浏览器地址栏与前进后退。
- 切换后重新绑定提示消息与批量审核等交互。
- 审核通过/驳回等 POST 提交继续走服务端重定向，确保写入结果可靠。

---

## 12. 配置项

`src/main/resources/application.yml` 主要配置：

| 配置 | 默认值 | 说明 |
| --- | --- | --- |
| `server.port` | `8080` | 服务端口 |
| `spring.datasource.url` | 本地 `home_service` | MySQL 连接地址 |
| `spring.datasource.username` | `root` | 数据库用户名 |
| `spring.datasource.password` | `123456` | 数据库密码 |
| `spring.jpa.hibernate.ddl-auto` | `update` | 自动建表/同步结构 |
| `spring.jpa.show-sql` | `true` | 控制台打印 SQL |
| `spring.thymeleaf.cache` | `false` | 开发期关闭模板缓存 |
| `app.auth.token-secret` | 本地开发默认值 | Token 签名密钥，至少 32 字符 |
| `app.auth.token-expiration-minutes` | `120` | Token 有效期（分钟） |

支持通过环境变量覆盖 Token 配置：

```bash
AUTH_TOKEN_SECRET=<至少32位随机字符串>
AUTH_TOKEN_EXPIRATION_MINUTES=120
```

---

## 13. 构建与部署

```bash
# 编译
mvn compile

# 打包（跳过测试）
mvn clean package -DskipTests

# 运行 Jar
java -jar target/home-service-1.0.0.jar
```

生产部署建议：

1. 使用独立的数据库账号，避免 `root`。
2. 通过环境变量或外部配置文件提供数据库密码与 Token 密钥。
3. 将 `spring.jpa.show-sql` 调整为 `false`。
4. 将 `ddl-auto` 调整为 `validate` 或引入 Flyway/Liquibase 管理表结构。
5. 使用 Nginx 等反向代理启用 HTTPS。
6. 将默认管理员密码替换为强密码。

---

## 14. 安全说明

- 密码使用 BCrypt 哈希存储，不保存明文。
- 页面登录使用 `HttpSession`，登录拦截器统一校验。
- JSON API 使用 HS256 JWT，签名密钥从配置读取。
- 管理端与用户端在拦截器层双向隔离。
- 管理端与用户端模板、侧边栏、导航入口完全分离。
- Thymeleaf 默认进行 HTML 转义，降低 XSS 风险。
- 注册接口不接收角色字段，新注册账号固定为 `USER`。
- 登录失败统一提示“用户名或密码错误”，避免账号枚举。
- 审核操作写入审计日志，记录操作人、对象、备注与时间。

---

## 15. 已知限制

- 未接入在线支付、短信、对象存储、Redis、消息队列等外部服务。
- 管理后台目前仅覆盖入驻审核与审核日志，不包含订单、人员、项目的管理页面。
- 未启用完整的 Spring Security，未提供 CSRF Token、限流与登录失败锁定。
- 未包含自动化测试（`src/test` 为空）。
- `ddl-auto: update` 适用于开发环境，生产环境建议使用数据库迁移工具。
- JSON API 目前只有注册与登录，业务接口仍以服务端页面为主。
- 数据库账号密码默认写在 `application.yml` 中，生产环境务必外置。

---

## 16. 项目文档

| 文档 | 说明 |
| --- | --- |
| [docs/00-全景图.md](docs/00-全景图.md) | 角色、分层、模块与数据全景 |
| [docs/01-需求.md](docs/01-需求.md) | 需求与业务流程 |
| [docs/02-架构.md](docs/02-架构.md) | 系统架构与分层设计 |
| [docs/03-数据库设计.md](docs/03-数据库设计.md) | 数据库表结构设计 |
| [docs/04-权限.md](docs/04-权限.md) | 权限边界与数据权限 |
| [docs/api-permissions.md](docs/api-permissions.md) | API 权限说明 |
| [docs/error-codes.md](docs/error-codes.md) | 错误码登记 |
| [prompt-log.md](prompt-log.md) | 项目问答与分析记录 |

---

## License

本项目暂未声明开源许可证。如需对外开源，请补充 `LICENSE` 文件后再发布。
