# 家政上门服务平台（home-service）

前后端分离的家政服务平台：后端使用 Spring Boot 4 + Spring Data JPA + Flyway + MySQL 8，前端使用 Vue 3 + Vite + Element Plus。系统覆盖服务浏览、预约与下单、支付退款、履约、评价投诉、人员入驻与排名、排班结算、通知、审计和权限管理。

- GitHub 仓库：<https://github.com/CH0407/home-service>
- Gitee 镜像：<https://gitee.com/chang-hao-0407/home-service>
- 当前发布：`v0.12.1`
- 默认分支：`master`
- 后端开发端口：`8081`，可用 `SERVER_PORT` 覆盖
- 前端开发端口：`5174`

> 文档状态：2026-12-21，已按当前前后端分离实现与部署配置更新。`docs/03-数据库设计.md`、`docs/06-前端改造方案.md`、`docs/07-旧版页面与接口梳理.md` 属于历史设计或迁移资料，只用于追溯，不代表当前实现。

---

## 1. 当前架构

| 路径 | 定位 | 技术 |
| --- | --- | --- |
| `backend/` | 唯一维护的后端服务 | `com.homeservice`，Spring Boot 4.1.3、Java 21 |
| `frontend/` | 唯一维护的前端 SPA | Vue 3、Vite 7、Element Plus、Pinia、Vue Router |
| `deploy/` | Docker Compose 部署 | MySQL 8.4、Spring Boot、Nginx |
| `docs/` | 需求、架构、接口、权限和测试资料 | Markdown |

旧版 Thymeleaf 单体（`com.jiazheng.homeservice`，原根目录 `src/` 与 `pom.xml`）已从当前仓库删除。旧实现与历史数据库 `home_service` 不应再与新后端混用；需要追溯时可查看 `v0.9.0` 及更早的 Git 历史。

---

## 2. 技术栈

### 2.1 后端

| 组成 | 选型 |
| --- | --- |
| 语言与构建 | Java 21、Maven |
| 框架 | Spring Boot `4.1.3`、Spring MVC |
| 持久层 | Spring Data JPA、Hibernate |
| 数据库 | MySQL 8 |
| 数据库迁移 | Flyway，当前 33 个版本脚本（V1–V33） |
| 安全 | Spring Security、JJWT `0.12.6`、BCrypt 权限点鉴权 |
| 校验与异常 | Jakarta Validation、统一响应和异常处理 |
| 辅助与测试 | Lombok、JUnit 5、MockMvc、JaCoCo |

### 2.2 前端

| 组成 | 选型 |
| --- | --- |
| 框架 | Vue 3 组合式 API |
| 构建 | Vite 7 |
| UI | Element Plus 2.9 |
| 状态与路由 | Pinia 3、Vue Router 4 |
| 请求 | Axios 1.7 |

---

## 3. 目录与代码规模

```text
home-service/
├─ backend/
│  ├─ pom.xml
│  ├─ db/                              # 手工参考脚本，不作为启动入口
│  └─ src/
│     ├─ main/java/com/homeservice/
│     │  ├─ controller/                # 37 个控制器
│     │  ├─ service/                   # 35 个业务服务
│     │  ├─ repository/                # 数据访问接口
│     │  ├─ entity/                    # 实体与枚举
│     │  ├─ security/ config/ common/ dto/
│     ├─ main/resources/
│     │  ├─ application*.yml
│     │  └─ db/migration/V1...V33.sql  # Flyway 完整迁移链
│     └─ test/java/com/homeservice/    # 38 个测试套件
├─ frontend/
│  ├─ vite.config.js                   # /api、/uploads → 8081
│  └─ src/
│     ├─ api/                          # 18 个接口模块
│     ├─ router/ stores/ layouts/
│     ├─ components/ composables/
│     └─ views/                        # 42 个 Vue 页面
├─ deploy/                             # Compose、Nginx、部署脚本
├─ docs/
├─ CHANGELOG.md
└─ RULES.md
```

---

## 4. 已实现能力

| 范围 | 主要能力 |
| --- | --- |
| 账号与权限 | 注册登录、JWT、登录失败锁定、角色隔离、43 个权限点、管理员逐项授权、审计日志 |
| 服务浏览 | 分类、服务项目、公开人员列表与详情、服务人员评价、项目审核工作流 |
| 预约与下单 | 地址簿、预约登记、预约转订单、排班与可约时段、下单校验、订单状态机 |
| 支付与售后 | 模拟支付网关、支付回调、取消试算、自动退款、投诉工单、评价与举报 |
| 履约 | 接单、拒单、改约、改派、开始服务照片、完成服务、订单轨迹 |
| 人员治理 | 入驻申请、审核、批量处理、认证档案、五维排名、防刷与等级 |
| 运营结算 | 人员排班、收入明细、T+1 结算记录、平台参数、统计看板 |
| 通知 | 站内通知、未读、全部已读、单条已读、订单/申请/投诉/项目业务跳转 |
| 数据查看与导出 | 管理员和超级管理员按 11 类业务数据筛选、排序、分页、自定义列，支持导出 Excel / CSV（单次最多 10 万条）并记录导出审计 |
| 管理端 | 用户与权限、项目、人员、订单、投诉、结算、配置、排名、数据查看导出和日志管理 |

数据库当前有 29 张业务表，由 33 个 Flyway 迁移脚本管理。`dev` 启动会幂等写入 27 个账号、10 个分类、50 个服务项目、20 笔演示订单、5 个服务人员及排班和排名数据。

---

## 5. 快速开始

### 5.1 环境要求

- JDK 21；请先执行 `java -version` 确认
- Maven 3.9+
- Node.js 20.19+ 或 22.12+；Vite 7 的最低版本要求
- MySQL 8.x，默认连接 `localhost:3306`

Windows 如果同时安装了 JDK 17 和 21，可在当前终端显式切换：

```powershell
$env:JAVA_HOME = "C:\Program Files\Java\jdk-21.0.12.1"
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
```

### 5.2 准备数据库

```sql
CREATE DATABASE IF NOT EXISTS home_service_test
  DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
```

复制 `.env.example` 为仓库根目录 `.env` 并填写本机数据库密码。`.env` 已被 Git 忽略，禁止提交真实密钥。表结构由 Flyway 管理，不要手工创建业务表，也不要与旧版 `home_service` 数据混用。

### 5.3 启动后端

```powershell
cd backend
mvn spring-boot:run
```

默认启用 `dev` profile 并自动读取仓库根目录或 `backend/` 下的 `.env`。验证：

```powershell
curl.exe http://localhost:8081/api/health
```

只验证应用健康检查且暂时不连接数据库时，可显式使用无数据库配置：

```powershell
mvn spring-boot:run "-Dspring-boot.run.profiles=standalone"
```

### 5.4 启动前端

```powershell
cd frontend
npm install
npm run dev
```

访问 <http://localhost:5174>。开发服务器把 `/api` 和 `/uploads` 代理到 `http://localhost:8081`。开发与生产环境的 `VITE_USE_MOCK` 当前均为 `false`，默认使用真实后端。

### 5.5 开发账号

`dev` profile 首次启动由 `DataSeeder` 幂等写入，统一密码为 **`Test@1234`**：

| 用户名 | 角色 | 说明 |
| --- | --- | --- |
| `admin01` | `ADMIN` | 运营管理员，种子数据授予 19 项运营权限 |
| `root01` | `SUPER_ADMIN` | 超级管理员，按角色拥有治理权限，交易类权限永久排除 |
| `2024001` ~ `2024020` | `USER` | 20 个客户测试账号 |
| `staff01` ~ `staff05` | `STAFF` | 5 个服务人员账号 |

也可使用手机号登录：`admin01` → `13800000091`，`root01` → `13800000092`，客户 `2024001` → `13800000001`，服务人员 `staff01` → `13800000101`。

### 5.6 Docker Compose 演示部署

课程演示 / 答辩推荐使用仓库内置的演示部署模式（MySQL 8.4 + Spring Boot + Nginx）：

```bash
cd deploy
cp .env.example .env   # 按注释生成并填写随机密码与密钥
chmod +x deploy.sh
./deploy.sh --demo
```

演示模式使用 `dev` 配置档，启用模拟支付、测试短信和演示账号；仅用于演示，不要用于真实业务。完整步骤、HTTPS 与备份说明见 [deploy/README.md](deploy/README.md)。

---

## 6. 配置

| 变量 | 默认值 | 说明 |
| --- | --- | --- |
| `MYSQL_HOST` | `localhost` | 数据库主机 |
| `MYSQL_PORT` | `3306` | 数据库端口 |
| `MYSQL_DATABASE` | `home_service` | 本地建议设为 `home_service_test` |
| `MYSQL_USERNAME` | `root` | 数据库账号 |
| `MYSQL_PASSWORD` | 空 | 数据库密码 |
| `JWT_SECRET` | 开发占位值 | 生产必须替换为至少 32 字节随机值 |
| `JWT_EXPIRATION_MINUTES` | `120` | 登录 Token 有效期 |
| `PAYMENT_CALLBACK_SECRET` | 开发占位值 | 支付回调验签密钥，生产必须替换 |
| `ID_CARD_ENCRYPTION_KEY` | 开发占位值 | 身份证号 AES-256-GCM 加密密钥，生产至少 32 字节随机值且写入后不要更换 |
| `TLS_TERMINATED` | `false` | 生产由 HTTPS 网关终结 TLS 时设为 `true` |
| `APP_PUBLIC_BASE_URL` | `http://localhost:8081` | 生产公网地址，必须为 `https://` 开头 |
| `DATA_EXPORT_MAX_ROWS` | `100000` | 管理端单次数据导出最大条数 |
| `UPLOAD_DIR` | `uploads` | 上传图片本地目录 |
| `SERVER_PORT` | `8081` | 后端监听端口；Docker Compose 内部固定为 `8080` |
| `SPRING_PROFILES_ACTIVE` | `dev` | 后端配置档 |

后端当前提供四个配置档：

- `dev`：默认配置档，连接 MySQL、执行 Flyway，并把 `show-sql` 打开。
- `test`：自动化测试使用，直接连接 `home_service_test` MySQL，启用 Flyway 和 JPA 校验。
- `standalone`：排除 DataSource、JPA 和 Flyway，只用于无数据库的健康检查。
- `prod`：容器生产配置，由 `ProductionReadinessValidator` 校验 HTTPS、真实支付/短信适配器与安全密钥；不满足时拒绝启动。演示部署通过 `docker-compose.demo.yml` 覆盖回 `dev`。

---

## 7. 接口与权限

- 统一响应：`{ "code": 0, "message": "ok", "data": {} }`
- 业务接口前缀：`/api/v1`
- 认证方式：`Authorization: Bearer <JWT>`
- 公开接口：健康检查、注册登录、上架项目与公开人员浏览、支付回调、上传图片读取
- 管理接口：`/api/v1/admin/**`，角色校验后继续校验权限点和资源归属

完整接口见 [docs/05-接口清单.md](docs/05-接口清单.md)，公开白名单见 [docs/api-permissions.md](docs/api-permissions.md)，权限模型见 [docs/04-权限.md](docs/04-权限.md)。

---

## 8. 页面与路由

### 8.1 公开端

`/`、`/login`、`/register`、`/items`、`/items/:id`、`/staffs`、`/staffs/:id`、`/403` 和 404。

### 8.2 用户端与 STAFF

`/dashboard`、`/orders`、`/orders/new`、`/orders/:id`、`/orders/:id/edit`、`/my-items`、`/my-credit`、`/my-incomes`、`/my-complaints`、`/my-schedule`、`/appointments`、`/addresses`、`/apply`、`/my-application`、`/notifications` 等。

### 8.3 管理端

`/admin`、`/admin/orders`、`/admin/complaints`、`/admin/item-reviews`、`/admin/applications`、`/admin/statistics`、`/admin/incomes`、`/admin/data`、`/admin/logs`、`/admin/platform-configs`、`/admin/items`、`/admin/staffs`、`/admin/staff-schedules` 等。

管理员路由与菜单会按账号权限点收敛；超级管理员可见全部管理模块。前端守卫只负责页面体验，后端仍独立完成角色、权限点、资源归属和业务状态校验。

---

## 9. 测试与验证

后端（要求 JDK 21）：

```powershell
cd backend
mvn test
```

前端生产构建：

```powershell
cd frontend
npm run build
```

2026-12-21 回归结果：

- 后端：38 个测试套件、298 条测试，`0` 失败、`0` 错误、`0` 跳过。
- 前端：`vite build` 成功。
- Flyway：MySQL 8.4 上 33 个迁移全部校验通过。
- 管理端数据查看与导出：管理员、超级管理员浏览器回归通过，普通用户接口与路由均被 403 拦截；CSV / XLSX 导出、筛选排序分页与 10 万条边界测试通过。

注意：当前测试配置直接使用本地 MySQL `home_service_test`，测试会写入和修改数据，并非隔离的内存数据库。不要把它指向重要数据库。

---

## 10. 当前边界

- `/api/health` 只表示应用进程可访问，不探测数据库连接与迁移状态。
- 支付使用 `MOCK` 网关；微信、支付宝、真实转账、提现和资质合规尚未接入。
- 上传文件保存在本地磁盘或 Docker 命名卷，尚未接入对象存储。
- 尚未配置跨域方案，本地依赖 Vite 代理，Docker 部署由 Nginx 同源反向代理。
- 前端目前只有构建脚本，自动化单元测试和端到端测试尚未纳入 `frontend/package.json`。

---

## 11. 文档索引

| 文档 | 用途 |
| --- | --- |
| [docs/00-全景图.md](docs/00-全景图.md) | 当前角色、架构、模块与数据全景 |
| [docs/01-需求.md](docs/01-需求.md) | 需求、状态流转与验收口径 |
| [docs/02-架构.md](docs/02-架构.md) | 当前架构与工程约定 |
| [docs/03-数据库.md](docs/03-数据库.md) | Flyway 落地表结构与状态约束 |
| [docs/04-权限.md](docs/04-权限.md) | 角色、权限点与数据边界 |
| [docs/05-接口清单.md](docs/05-接口清单.md) | 接口、权限与业务规则 |
| [docs/06-测试报告.md](docs/06-测试报告.md) | 自动化测试与覆盖率报告 |
| [docs/08-订单接口文档.md](docs/08-订单接口文档.md) | 订单接口契约与状态机 |
| [docs/10-服务人员权重排名规则.md](docs/10-服务人员权重排名规则.md) | 排名模型与防刷规则 |
| [docs/12-全面测试报告.md](docs/12-全面测试报告.md) | 功能、接口、界面、性能与安全测试 |
| [docs/13-产品业务规则-v1.md](docs/13-产品业务规则-v1.md) | 已确认的计价、派单、支付、售后、实名、结算和第三方能力降级规则 |
| [docs/14-安全测试报告.md](docs/14-安全测试报告.md) | 业务规则改造后的认证、越权、隐私、支付与文件访问安全测试 |
| [docs/E2E_TEST_REPORT_2026-12-20.md](docs/E2E_TEST_REPORT_2026-12-20.md) | 端到端测试、安全专项验证与问题修复记录 |
| [docs/api-permissions.md](docs/api-permissions.md) | 当前公开接口白名单 |
| [docs/error-codes.md](docs/error-codes.md) | 错误码登记 |
| [deploy/README.md](deploy/README.md) | Docker Compose 部署说明 |
| [CHANGELOG.md](CHANGELOG.md) | 版本变更记录 |

以下文件仅作历史资料，不应作为当前实现依据：

- [docs/03-数据库设计.md](docs/03-数据库设计.md)：早期数据库设计稿。
- [docs/06-前端改造方案.md](docs/06-前端改造方案.md)：从 Thymeleaf 迁移到 Vue 3 时的实施计划。
- [docs/07-旧版页面与接口梳理.md](docs/07-旧版页面与接口梳理.md)：已删除旧单体的页面和接口对照。

---

## 12. 安全说明

- 密码只保存 BCrypt 哈希，日志不输出密码或哈希。
- 数据库密码、JWT 密钥、支付回调密钥和身份证号加密密钥通过环境变量注入。
- 身份证号使用 AES-256-GCM 加密后存储，历史明文在启动时自动迁移为密文。
- 受保护接口使用无状态 JWT；按 ID 访问资源时由服务层校验归属。
- 前端隐藏入口不构成权限控制，后端必须独立校验。
- 旧单体历史提交中可能包含失效的开发凭据；不要复用这些凭据。

---

## License

本项目暂未声明开源许可证。如需对外开源，请先补充 `LICENSE` 文件。
