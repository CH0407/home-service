# 家政上门服务平台（home-service）

前后端分离的家政服务平台：后端 Spring Boot 4 + Spring Data JPA + Flyway + MySQL 8，前端 Vue 3 + Vite + Element Plus。用户端与管理员端在路由、权限、视图三个层面隔离。

- 仓库地址：<https://gitee.com/chang-hao-0407/home-service>
- 默认分支：`master`
- 后端端口：`8080`（`/api/health` 可用）
- 前端开发端口：`5173`

---

## 1. 架构决策（重要）

自 2026-12-03 起，仓库以 **前后端分离技术栈** 为准：

| 路径 | 定位 | 状态 |
| --- | --- | --- |
| `backend/` | 新后端（`com.homeservice`，Spring Boot 4，Flyway + JPA + Security） | **唯一在维护的后端** |
| `frontend/` | 新前端（Vue 3 SPA，Vite + Element Plus） | **唯一在维护的前端** |
| `src/` + 根 `pom.xml` | 旧版 Thymeleaf 服务端渲染单体（`com.jiazheng.homeservice`） | 历史参考，**不再作为启动入口** |

约定：

- 不要再在仓库根目录执行 `mvn spring-boot:run`，那会启动旧单体并占用 `8080`，与 `backend/` 冲突。
- 旧单体的数据库、表结构、账号与新后端互不相通，不要把两者的数据混用。
- 旧代码暂时保留用于对照旧页面与接口（见 `docs/07-旧版页面与接口梳理.md`），后续可单独清理。

---

## 2. 技术栈（以实际依赖为准）

### 2.1 后端（`backend/pom.xml`）

| 组成 | 选型 |
| --- | --- |
| 语言 / 构建 | Java 21、Maven |
| 框架 | Spring Boot `4.1.3` |
| Web | Spring MVC |
| 持久层 | Spring Data JPA（Hibernate） |
| 数据库 | MySQL 8 |
| 数据库迁移 | Flyway（`backend/src/main/resources/db/migration`） |
| 安全 | Spring Security + JJWT `0.12.6`（JWT 过滤器尚未实现） |
| 参数校验 | Jakarta Validation |
| 辅助 | Lombok |
| 测试 | JUnit 5、MockMvc（`spring-boot-webmvc-test`） |

> 说明：`RULES.md` 中登记的 `4.1.11` 在 Maven Central 不存在，实际采用 `4.1.3`；旧根工程的 `4.1.1` 属于历史版本。

### 2.2 前端（`frontend/package.json`）

| 组成 | 选型 |
| --- | --- |
| 框架 | Vue 3（组合式 API，SPA） |
| 构建 | Vite 7 |
| UI | Element Plus 2.9 |
| 状态管理 | Pinia 3 |
| 路由 | Vue Router 4 |
| 请求 | Axios 1.7 |

---

## 3. 目录结构

```text
home-service/
├─ backend/                       # 新后端（唯一维护）
│  ├─ pom.xml
│  ├─ db/                         # 数据库参考脚本（schema.sql / seed.sql，非启动时执行）
│  └─ src/
│     ├─ main/java/com/homeservice/
│     │  ├─ controller/           # 目前只有 HealthController
│     │  ├─ service/              # 待实现
│     │  ├─ repository/           # 已有基础仓储
│     │  ├─ entity/               # 实体与枚举
│     │  ├─ security/             # SecurityConfig 骨架
│     │  ├─ config/               # 全局异常、种子数据
│     │  └─ common/ dto/
│     ├─ main/resources/
│     │  ├─ application.yml
│     │  ├─ application-dev.yml
│     │  ├─ application-standalone.yml
│     │  └─ db/migration/V1__init.sql
│     └─ test/java/com/homeservice/
├─ frontend/                      # 新前端（唯一维护）
│  ├─ package.json
│  ├─ vite.config.js              # /api 代理到 8080
│  ├─ .env.development            # VITE_USE_MOCK=true
│  ├─ .env.production             # VITE_USE_MOCK=false
│  └─ src/
│     ├─ api/                     # 接口封装（/api/v1/**）
│     ├─ mock/                    # 开发态 Mock 适配器
│     ├─ router/                  # 路由与守卫
│     ├─ stores/                  # Pinia 登录态
│     ├─ layouts/                 # Public / User / Admin 布局
│     └─ views/                   # public / user / admin 页面
├─ docs/                          # 需求、架构、数据库、接口、权限、错误码
├─ prompts/ skills/               # 过程材料
├─ src/ + pom.xml                 # 旧版 Thymeleaf 单体（历史参考，不再启动）
├─ RULES.md
├─ CHANGELOG.md
└─ .env.example
```

---

## 4. 当前实现状态

| 能力 | 状态 | 说明 |
| --- | --- | --- |
| 后端启动 | ✅ | `dev` profile 可连接 MySQL 并启动 |
| MySQL 表结构（Flyway） | ✅ | `V1__init.sql` 已执行，`home_service_test` 已有数据 |
| 开发种子数据 | ✅ | 22 个账号、10 个分类、50 个项目、20 笔订单 |
| 健康检查 `GET /api/health` | ✅ | 固定返回 `{status:"up"}`，不探测数据库 |
| 业务接口 `/api/v1/**` | ❌ | 后端尚未实现，除健康检查外无控制器 |
| JWT 认证 | ❌ | `SecurityConfig` 仅为骨架，无 JWT 过滤器 |
| 前端页面与路由 | ✅ | 用户端/管理端页面、路由守卫均已实现 |
| 前端数据 | ⚠️ | 开发态使用 `src/mock` 假数据，非真实后端 |
| 前后端真实联调 | ❌ | 需先补齐后端业务接口与认证 |
| 生产构建可用性 | ❌ | `VITE_USE_MOCK=false` 时登录与业务请求会失败 |
| 旧 Thymeleaf 单体 | 🗄️ | 功能完整但已不再维护，仅作参考 |

---

## 5. 快速开始

### 5.1 环境要求

- JDK 21
- Maven 3.9+
- Node.js 20.19+ / 22.12+（Vite 7 要求；当前实测 Node 26 可用）
- MySQL 8.x（默认 `localhost:3306`）

### 5.2 准备数据库

新后端使用独立数据库，默认由环境变量指定：

```sql
CREATE DATABASE IF NOT EXISTS home_service_test
  DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
```

- 表结构由 Flyway 全量管理（`backend/src/main/resources/db/migration`），不要手工建表。
- `dev` profile 启动时会自动执行迁移并写入种子数据。
- `application.yml` 默认 profile 为 `standalone`（不连数据库，仅保证 `/api/health` 可启动），联调数据库必须显式激活 `dev`。

### 5.3 启动后端

`.env` 不会被 Spring Boot 自动加载，需要在启动前注入环境变量。PowerShell 示例：

```powershell
cd backend

$env:MYSQL_HOST = "localhost"
$env:MYSQL_PORT = "3306"
$env:MYSQL_DATABASE = "home_service_test"
$env:MYSQL_USERNAME = "root"
$env:MYSQL_PASSWORD = "<你的本机密码>"
$env:JWT_SECRET = "<至少32位的本地开发密钥>"
$env:SPRING_PROFILES_ACTIVE = "dev"

mvn spring-boot:run
```

验证：

```powershell
curl.exe http://localhost:8080/api/health
# {"code":0,"message":"ok","data":{"status":"up","time":"..."}}
```

> 业务接口 `/api/v1/**` 当前尚未实现；带 `Authorization` 头也会被安全链拦截返回 403，属于已知状态，见第 9 节。

### 5.4 启动前端

```powershell
cd frontend
npm install
npm run dev
```

访问 <http://localhost:5173>。开发服务器已配置代理：`/api` → `http://localhost:8080`。

开发态默认 `VITE_USE_MOCK=true`，`/api/v1/**` 由 `src/mock` 返回假数据；`/api/health` 仍请求真实后端。页面上的业务数据不代表数据库真实数据。

### 5.5 默认账号

**前端 Mock 账号**（仅开发态、仅内存）：

| 用户名 | 密码 | 角色 |
| --- | --- | --- |
| `user` | `user123` | USER |
| `staff` | `staff123` | STAFF |
| `admin` | `admin123` | ADMIN |

**`dev` 数据库种子账号**（由 `DataSeeder` 写入，统一密码 `Test@1234`）：

| 用户名 | 角色 |
| --- | --- |
| `2024001` ~ `2024020` | USER（20 个测试客户） |
| `admin01` | ADMIN |
| `root01` | SUPER_ADMIN |

> 注意：种子账号目前没有对应的登录接口，前端开发态登录仍走 Mock。

---

## 6. 配置说明

### 6.1 后端

| 文件 | 作用 |
| --- | --- |
| `backend/src/main/resources/application.yml` | 端口 8080；默认 profile `standalone`；JPA `ddl-auto: validate`；Flyway 开启 |
| `application-dev.yml` | 连接 MySQL，读取 `MYSQL_*` 环境变量；启用 Flyway 与 JPA 校验 |
| `application-standalone.yml` | 排除 DataSource / JPA / Flyway 自动配置，用于无数据库启动 |

| 环境变量 | 默认值 | 说明 |
| --- | --- | --- |
| `MYSQL_HOST` | `localhost` | 数据库主机 |
| `MYSQL_PORT` | `3306` | 数据库端口 |
| `MYSQL_DATABASE` | `home_service` | 数据库名（本地建议 `home_service_test`） |
| `MYSQL_USERNAME` | `root` | 数据库账号 |
| `MYSQL_PASSWORD` | 空 | 数据库密码 |
| `JWT_SECRET` | `dev-only-change-me` | JWT 密钥，生产必须替换 |
| `SPRING_PROFILES_ACTIVE` | — | 设为 `dev` 连接数据库 |

### 6.2 前端

| 变量 | 开发态 | 生产态 | 说明 |
| --- | --- | --- | --- |
| `VITE_USE_MOCK` | `true` | `false` | 开发态只拦截 `/v1/**`，其余接口仍走真实后端 |

- 接入真实后端后，把开发态改为 `false` 即可，业务代码无需改动。
- 生产构建前必须确保后端业务接口已实现，否则登录与列表请求会失败。

---

## 7. 接口现状

### 7.1 已实现

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/api/health` | 健康检查，返回 `status` 与服务器时间 |

统一响应结构：

```json
{ "code": 0, "message": "ok", "data": {} }
```

### 7.2 规划中的业务接口

前端已按 `/api/v1` 前缀封装，完整清单见 [docs/05-接口清单.md](docs/05-接口清单.md)，主要包括：

- 认证：`POST /api/v1/auth/tokens`、`POST /api/v1/auth/accounts`、`DELETE /api/v1/auth/tokens/current`
- 服务：`GET /api/v1/service-categories`、`GET /api/v1/service-items`
- 人员：`GET /api/v1/staff`
- 订单：`GET/POST /api/v1/orders`，确认/拒绝/取消/完成等状态流转
- 预约、通知、统计、入驻申请、管理端审核与审计日志

这些接口目前均未在后端实现。

---

## 8. 前端页面与权限

### 8.1 公开页面

`/`、`/login`、`/register`、`/403`、404。

### 8.2 用户端（USER / STAFF）

`/dashboard`、`/statistics`、`/items`、`/staffs`、`/orders`、`/appointments`、`/apply`、`/my-application`、`/notifications` 及对应新增/编辑页。

### 8.3 管理端（ADMIN / SUPER_ADMIN）

`/admin`、`/admin/applications`、`/admin/applications/:id`、`/admin/logs`。

隔离规则（前端路由守卫）：

- 未登录访问受保护页面 → 跳转 `/login?redirect=...`
- 管理员访问用户端页面 → 重定向 `/admin`
- 非管理员访问 `/admin/**` → 403
- 管理端侧边栏不包含任何用户端入口

> 这些规则目前只在前端生效；后端权限控制待 JWT 与接口实现后补全。

---

## 9. 已知限制与待办

1. **后端业务接口缺失**：`backend` 只有 `/api/health`，前端 `/api/v1/**` 无真实实现。
2. **JWT 尚未接入**：`SecurityConfig` 使用 `anyRequest().authenticated()`，但没有认证入口，业务请求统一 403。
3. **生产构建不可用**：`VITE_USE_MOCK=false` 时登录接口返回 500，页面无法取数。
4. **异常状态码不准确**：全局异常处理把 404/405 也转换为 500，排查困难。
5. **前后端字段不一致**：例如订单接口返回 `contactName`，部分页面使用 `customerName`；Mock 分类与后端种子分类也不同。
6. **展示缺陷**：服务人员性别显示 `FEMALE/MALE`；订单列表/工作台客户列为空。
7. **前端构建产物过期**：`frontend/dist` 早于最新源码，部署前必须重新 `npm run build`。
8. **健康检查不探测依赖**：`/api/health` 固定返回 `up`，不能反映数据库或迁移状态。
9. **CORS 未配置**：当前依赖 Vite 开发代理；若前后端分域部署，需要补充跨域配置。
10. **旧单体未清理**：根目录 `src/` 与 `pom.xml` 仍在，容易误启动，后续应单独移除或归档。

---

## 10. 测试

```powershell
cd backend
mvn test
```

当前已有 `HealthControllerTest`、`DataSeederTest`。前端暂无自动化测试脚本。

---

## 11. 文档索引

| 文档 | 说明 |
| --- | --- |
| [docs/00-全景图.md](docs/00-全景图.md) | 角色、分层、模块与数据全景 |
| [docs/01-需求.md](docs/01-需求.md) | 需求、状态流转与 MVP 范围 |
| [docs/02-架构.md](docs/02-架构.md) | 目标架构与技术选型 |
| [docs/03-数据库.md](docs/03-数据库.md) | 新库表结构设计 |
| [docs/04-权限.md](docs/04-权限.md) | 权限边界与数据权限 |
| [docs/05-接口清单.md](docs/05-接口清单.md) | `/api/v1` 接口清单 |
| [docs/06-前端改造方案.md](docs/06-前端改造方案.md) | 前端改造方案 |
| [docs/07-旧版页面与接口梳理.md](docs/07-旧版页面与接口梳理.md) | 旧单体页面与接口对照 |
| [docs/08-订单接口文档.md](docs/08-订单接口文档.md) | 订单模块接口契约、状态机与错误码 |
| [docs/09-订单测试用例清单.md](docs/09-订单测试用例清单.md) | 订单模块测试用例与覆盖状态 |
| [docs/10-服务人员权重排名规则.md](docs/10-服务人员权重排名规则.md) | 排名指标、权重、防作弊、新人保护与申诉规则 |
| [docs/11-服务人员排名实施计划.md](docs/11-服务人员排名实施计划.md) | 排名功能的分阶段任务、数据模型、接口与验收计划 |
| [docs/api-permissions.md](docs/api-permissions.md) | 接口权限登记 |
| [docs/error-codes.md](docs/error-codes.md) | 错误码登记 |
| [RULES.md](RULES.md) | 工程规范与安全红线 |
| [CHANGELOG.md](CHANGELOG.md) | 变更记录 |

---

## 12. 安全说明

- 密码使用 BCrypt 哈希存储，仓储中不保存明文。
- 数据库账号、JWT 密钥等敏感项通过环境变量注入，不写死仓库。
- 前端路由守卫只用于体验隔离，真正的权限控制必须在后端接口层实现。
- 旧单体 `src/main/resources/application.yml` 中仍存在明文数据库密码，属于历史遗留，不要沿用到新后端。

---

## License

本项目暂未声明开源许可证。如需对外开源，请补充 `LICENSE` 文件后再发布。
