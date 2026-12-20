# 家政服务平台端到端测试报告

- **测试日期**：2026-12-20（整改后复测版本，替代初次测试结论）
- **测试对象**：home-service 后端服务（Spring Boot 4.1.3 / Java 21 / MySQL 8.4）+ 前端 Vue 3 应用
- **测试环境**：本地后端 `http://localhost:8081`（PID 25584，Flyway schema V33），数据库 `home_service_test`
- **测试类型**：实时接口端到端复测、全角色权限矩阵测试、数据安全专项验证、自动化回归（后端 292 项单元/集成测试 + 前端生产构建）
- **执行方式**：以真实 HTTP 请求驱动完整业务链路（注册新客户/新服务人员 → 管理员审核 → 发布项目 → 下单/接单/支付/服务/完成/评价/举报 → 取消/退款/投诉 → 预约转单），并配合 MySQL 只读核验关键落库数据与后端日志排障。
- **测试数据标识**：本次实时测试客户手机号尾号 `5132`，主链路订单 ID `7349`、取消订单 ID `7350`、项目 ID `22039`、服务人员 ID `12257`、投诉 ID `171`。

## 1. 总体结论

> **结论：通过上线质量门槛（代码与接口复测通过）；生产上线前需在部署环境启用 HTTPS 网关配置。**
>
> 核心业务主链路（注册 → 入驻审核 → 发布项目 → 下单 → 接单 → 支付 → 服务 → 完成 → 评价 → 举报 → 取消退款 → 投诉补偿 → 预约转单）全部走通，数据流转、金额计算、状态机分支与关键异常路径均符合预期；全角色权限边界清晰，未发现越权访问。
>
> 初次测试发现的 5 项问题已完成整改并通过回归验证：
>
> 1. **ISSUE-01（P1，已修复）**：`StaffScoreService` 增加 JSON null/空明细防护，V33 清理历史脏数据；BIZ-21 与新增空 detailJson/历史脏数据回归用例通过。
> 2. **ISSUE-02（P1，已修复）**：私有材料上传按文件头魔数校验并与扩展名匹配，按真实类型存储；读取二次校验并返回 `CSP: default-src 'none'; sandbox`、`nosniff`、`no-store`；新上传 HTML 伪装被 400/10001 拒绝，历史伪造文件 docId=12 读取返回 400/10001。
> 3. **ISSUE-03（P1，已修复）**：身份证号改为 AES-256-GCM 加密存储（`enc:v1:`），V33 扩列，启动迁移任务将历史明文加密（当前库中 4 条均已加密），接口保持 `idCardMasked` 脱敏；SEC-14 通过。
> 4. **ISSUE-04（P1 部署前提，已提供配置与启动校验）**：本地开发仍使用 HTTP（SEC-02 记为 WARN）；已新增 `deploy/nginx-https.conf.example` 与部署环境变量示例，`ProductionReadinessValidator` 在 prod 环境强制校验 `TLS_TERMINATED=true`、`APP_PUBLIC_BASE_URL=https://...` 与 `ID_CARD_ENCRYPTION_KEY`，部署时启用 HTTPS 网关即可。
> 5. **ISSUE-05（P2，已修复）**：匿名访问 `/api/v1/service-items/mine` 已统一返回 401 + 1002；PERM-11 通过。
> 6. **ISSUE-06（P2，本轮确认暂缓）**：前端 Token 仍存于 localStorage；建议后续迁移 HttpOnly Cookie 或短时效内存 Token + 刷新机制。
>
> 回归基线：后端 `mvn clean test` 35 个测试类 / 292 项全部通过；实时 E2E 66 项：**65 通过 / 0 失败 / 1 警告**（唯一警告为本地环境未启用 TLS）。

## 2. 测试覆盖范围与统计

### 2.1 实时端到端接口测试（本次核心）

| 测试分组 | 用例数 | 通过 | 失败 | 警告 |
|---|---:|---:|---:|---:|
| 1. 认证与账号 | 9 | 9 | 0 | 0 |
| 2. 核心业务全流程 | 21 | 21 | 0 | 0 |
| 3. 全角色权限与越权 | 20 | 20 | 0 | 0 |
| 4. 数据安全专项 | 16 | 15 | 0 | 1 |
| **合计** | **66** | **65** | **0** | **1** |

### 2.2 自动化回归基线

| 项目 | 命令/方式 | 结果 |
|---|---|---|
| 后端全量测试 | `mvn clean test`（JDK 21） | 35 个测试类、292 项测试全部通过（0 失败 / 0 错误 / 0 跳过） |
| 前端构建 | `npm run build`（Vite） | 构建成功，无编译/类型错误 |
| 数据库迁移 | Flyway（启动时） | 已校验 33 个迁移脚本，schema 版本 V33；V32 业务修复与 V33 安全数据修复均核验通过 |

### 2.3 测试覆盖功能节点

- **认证与账号**：健康检查、四类角色登录、手机验证码频控/错误码、注册角色注入防护、BCrypt 密码存储、重复手机号、登录失败锁定、JWT 登出黑名单、签名篡改/无 Token 拦截。
- **核心业务全链路**：地址簿 CRUD；入驻申请（私有证件上传 → 提交 → 管理员审核 → 角色升级）；服务人员排班；服务项目草稿 → 提交审核 → 管理员上架；可约时段；下单/重复下单拦截；确认接单；MOCK 支付；上传现场照片并开始服务；提交完成/客户确认；评价及防重复；评价举报与管理员判定；取消试算（10% 取消费）/退款；已支付取消订单投诉/优惠券落库；拒单；改约/取消；预约与转单；管理端看板/统计/收入/排行/审计；手工调分与冻结规则；排名配置权重校验。
- **全角色权限**：匿名、USER、STAFF、全权 ADMIN、仅 `order:view_all` 受限 ADMIN、SUPER_ADMIN 六种身份对 13 组接口的访问矩阵；平台参数修改/停用参数、结算打款/手工调分、权重配置等敏感操作权限；订单/支付/退款/地址/私有证件/评价举报/通知等 IDOR 越权验证。
- **数据安全**：安全响应头、TLS 传输、SQL 注入、存储型 XSS、敏感字段脱敏、公开图片与私有证件上传校验、签名 URL 篡改/过期/目录穿越、支付回调验签、CORS/CSRF、JWT 载荷最小化、密码与身份证存储检查。

## 3. 问题清单、整改状态与优先级

### 3.1 整改状态与复验结果

| 编号 | 优先级 | 问题 | 整改措施 | 复验结果 |
|---|---|---|---|---|
| ISSUE-01 | P1 高 | 手工调分 detailJson 为空导致 `/me/score` 500 | `StaffScoreService.update` 忽略 NullNode/空值并统一写入空对象；`parseDetail` 兼容 `null` 并返回空 Map；`numberValue` 空值防御；V33 清理历史 JSON null | **已修复**：BIZ-21 通过；`MeScoreApiTest` 新增手工调分空明细与历史 JSON null 用例通过 |
| ISSUE-02 | P1 高 | 私有材料伪造图片导致存储型 XSS | 上传校验文件头魔数（JPEG/PNG/WEBP）并匹配扩展名，MIME 取检测结果；读取二次校验，响应增加 CSP sandbox/nosniff/no-store，文件名安全化 | **已修复**：SEC-09 伪装 HTML 上传返回 400/10001；SEC-08 有效文件返回真实 image 类型 + 隔离 CSP；历史伪造文件读取返回 400/10001 |
| ISSUE-03 | P1 高 | `staff_application.id_card` 明文存储 | 新增 `IdCardCrypto`（AES-256-GCM，随机 IV，`enc:v1:` 前缀）；V33 扩展列长度；`IdCardEncryptionMigrator` 启动迁移历史明文；接口仍仅返回脱敏值 | **已修复**：SEC-14 通过（密文长度 71、前缀 enc:v1:，接口脱敏 1101**********1234）；历史 4 条申请均已加密 |
| ISSUE-04 | P1 高（部署） | 后端仅 HTTP，无 TLS/HSTS | 新增 `deploy/nginx-https.conf.example` 与 `.env.example` HTTPS 变量；`ProductionReadinessValidator` 在 prod 环境强制校验 `TLS_TERMINATED=true`、`APP_PUBLIC_BASE_URL=https://...` | **已提供配置与启动校验**：SEC-02 本地仍为 WARN；部署时按模板启用 443/TLS/HSTS 并配置环境变量后满足上线要求 |
| ISSUE-05 | P2 中 | 匿名访问方法级受保护接口返回 403 | `SecurityConfig` 在公开通配规则前将 `GET /api/v1/service-items/mine` 设为 authenticated，匿名统一由 EntryPoint 返回 401 | **已修复**：PERM-11 匿名返回 401，USER 等其他角色仍 403 |
| ISSUE-06 | P2 中 | 前端 Token 存于 localStorage | 本轮确认暂缓，未改造 Cookie/CSRF 链路；依赖 XSS 修复与严格 CSP 降低风险 | **暂缓（建议后续排期）** |

### 3.2 初次发现问题记录（归档）

| 编号 | 优先级 | 类别 | 问题摘要 | 证据/影响 | 修复建议 |
|---|---|---|---|---|---|
| ISSUE-01 | **P1 高** | 功能缺陷 | 手工调分 detailJson 为空导致 `staff_scores.detail_json` 为 JSON null，`/me/score` 持续 500 | 实时用例 BIZ-21：HTTP 500/50001；后端日志 `NullPointerException: Cannot invoke "java.util.Map.get(Object)" because "detail" is null at StaffScoreService.numberValue:131`，调用链 `myScore:73`；数据库 user_id=31763（初次测试记录）detail_json 为 JSON null。因 frozen=true，自动重算跳过，故障不会自愈。 | `StaffScoreService.update` 对 `request.detailJson()` 增加 `!isNull()` 判断；`parseDetail` 对 Jackson 读出 null 返回 `Map.of()`；`numberValue` 增加空 Map 防御；补充单测覆盖 detailJson=null 与历史脏数据。 |
| ISSUE-02 | **P1 高** | 数据安全（存储型 XSS） | 私有证件上传仅按后缀/大小校验，未校验文件头；HTML 伪装 .png 成功上传并以内联 text/html 返回 | 实时用例 SEC-09：HTML 内容伪造成 `fake-id.png` 上传返回 200（docId=12），签名 URL 返回 `Content-Type: text/html` 且响应体包含 `<script>`。前端 Token 存于 localStorage，若生产前后端同域部署，管理员预览该文件可被窃取会话。 | 上传时按魔数白名单校验 PNG/JPEG/PDF（ImageIO/文件头），拒绝不符文件；按真实检测类型返回并强制 `Content-Disposition: attachment` 或独立下载域名；私有文件响应增加 `Content-Security-Policy: sandbox`；禁止在前端 iframe 内联预览不可信文件。 |
| ISSUE-03 | **P1 高** | 数据安全（存储加密） | `staff_application.id_card` 明文存储完整身份证号 | 实时用例 SEC-14：数据库查询返回完整 18 位身份证号；接口返回已通过 `idCardMasked` 脱敏，无直接接口泄露，但不满足敏感数据存储加密/脱敏要求。 | 应用层使用 AES-GCM 加密存储（密钥放 KMS/环境变量并支持轮换）；展示统一脱敏；如需精确查询增加不可逆带盐哈希列；同步评估备份与日志脱敏。 |
| ISSUE-04 | **P1 高（部署）** | 传输加密 | 当前后端仅监听明文 HTTP 8081，未配置 TLS/HTTPS，HSTS 不生效 | 实时用例 SEC-02：`http://localhost:8081` 可访问、`https://localhost:8081` 不可用；SEC-01 显示 HTTP 下未下发 HSTS。仅影响生产安全合规，本地开发可接受。 | 生产环境在网关/Nginx/负载均衡层强制 HTTPS（TLS1.2+），HTTP 301 跳转 HTTPS，开启 HSTS；后端可仅监听内网回源流量；证书与密钥纳入运维配置。 |
| ISSUE-05 | **P2 中** | 权限一致性 | 匿名访问部分 `@PreAuthorize` 方法级受保护接口返回 403 而非 401 | 实时用例 PERM-11：匿名请求 `GET /api/v1/service-items/mine` 返回 403；同组其他受保护接口匿名返回 401（如 /me/score、/orders）。不存在越权，但接口鉴权语义不一致，前端难以统一处理登录态。 | 在 SecurityConfig 中将这些路径统一设为 authenticated，或让匿名访问统一由 AuthenticationEntryPoint 返回 401；保留 403 仅用于已登录但无权限场景。 |
| ISSUE-06 | **P2 中** | 安全加固建议 | 前端 JWT/用户信息存储在 localStorage，叠加 XSS 风险可导致会话窃取 | 前端 `src/stores/auth.js` 使用 localStorage 保存 token/user；前端未使用 `v-html`，常规输出经 Vue 转义，本次 API XSS 存储测试通过。 | 修复 ISSUE-02 后风险显著降低；建议进一步采用 HttpOnly+Secure+SameSite Cookie 或内存态短 Token + 刷新机制，并持续启用严格 CSP。 |

## 4. 核心业务全流程结果

主链路完整状态流转（实测订单 ID 7349）：

`PENDING_CONFIRM` →（服务人员确认）`CONFIRMED` →（客户 MOCK 支付成功）已支付 →（上传现场照片并开始服务）`IN_SERVICE` →（服务人员提交完成）`COMPLETION_PENDING` →（客户确认完成）`COMPLETED` → 客户 5 星评价 → 服务人员举报评价 → 管理员判定 VALID → 排名分自动重算（53.3，IMPROVING）。

取消退款链路：已确认并支付 12000 分 → 取消试算取消费 1200 分、可退 10800 分 → 取消成功生成退款单 10800 分（MOCK SUCCESS）→ 对取消订单发起投诉 → 管理员结案并选择优惠券补偿 3000 分 → `user_coupon` 幂等落库 1 条。

### 4.1 核心业务用例明细

| 编号 | 用例 | 结果 | 关键证据 |
|---|---|---|---|
| BIZ-01 | 客户地址簿新增、编辑、设默认与列表查询 | 通过 | addressId=211 |
| BIZ-02 | 新用户注册→上传私有证件→提交入驻申请（PENDING） | 通过 | applicationId=5, docId=16, status=PENDING |
| BIZ-03 | 管理员审核入驻申请通过，账号角色升级为 STAFF | 通过 | staffUserId=33653, staffId=12257, role=STAFF |
| BIZ-04 | 服务人员排班并发布服务项目→提交审核→管理员审核上架 | 通过 | scheduleId=35725, itemId=22039, DRAFT→PENDING_REVIEW→ON_SALE |
| BIZ-05 | 公开可约时段接口返回可选时段 | 通过 | day=2026-12-21, slots=17 |
| BIZ-06 | 客户下单创建 PENDING_CONFIRM 订单，金额与快照正确 | 通过 | orderId=7349, orderNo=HS202612201516478371, totalAmountFen=12000, staffPhone=null |
| BIZ-07 | 同一客户对同一项目存在进行中订单时禁止重复下单 | 通过 | 重复下单返回 409/80002 |
| BIZ-08 | 服务人员确认接单 PENDING_CONFIRM→CONFIRMED | 通过 | status=CONFIRMED, acceptedAt=2026-12-20 15:16:47 |
| BIZ-09 | 客户 MOCK 渠道支付成功，订单支付状态已同步 | 通过 | paymentId=555, paymentNo=PAY202612201516477698, SUCCESS, amountFen=12000 |
| BIZ-10 | 服务人员上传现场照片并开始服务 IN_SERVICE | 通过 | photo=/uploads/42c7dc55afd44018ac8f6be858424f37.png, status=IN_SERVICE |
| BIZ-11 | 服务人员提交完成→客户确认完成 COMPLETION_PENDING→COMPLETED | 通过 | COMPLETION_PENDING→COMPLETED, completedAt=2026-12-20 15:16:47 |
| BIZ-12 | 客户创建评价成功且不可重复评价，公开列表可见 | 通过 | evaluationId=3562 |
| BIZ-13 | 服务人员举报评价→管理员标记举报成立→排名分重算 | 通过 | reportId=141, score={"userId":33653,"staffName":"端到端服务人员E","score":53.3,"level":"IMPROVING","detailJson":"{\"rawScore\": 53.33, \"reportRate\": 1.0, \"bayesRating\": 3.5, \"ratingS |
| BIZ-14 | 取消费试算（不足 24h 按 10%）、取消并生成退款单 | 通过 | orderId=7350, fee=1200, refund=10800/SUCCESS |
| BIZ-15 | 已支付取消订单提交投诉→管理员优惠券补偿→优惠券落库 | 通过 | complaintId=171, user_coupon=1 |
| BIZ-16 | 服务人员拒绝待确认订单 REJECTED，不产生扣款 | 通过 | orderId=7351, status=REJECTED |
| BIZ-17 | 待确认订单改约成功，随后免费取消 | 通过 | orderId=7352, 14:00→15:00, CANCELLED |
| BIZ-18 | 在线预约创建并转为待确认订单 | 通过 | appointmentId=222, orderId=7353, CONVERTED |
| BIZ-19 | 管理员订单/看板/统计/收入/排行/审计等查询接口数据一致 | 通过 | orderCount=66, revenueFen=85800 |
| BIZ-20 | 手工调分默认冻结，且排名配置权重单键修改被拒绝 | 通过 | score=88.5 frozen=true；单键修改 weight_rating 返回 10001 |
| BIZ-21 | 管理员手工调分（detailJson 为空）后，服务人员 /me/score 仍应正常返回五维详情 | 通过 | score=88.5, dimensions=5 |

## 5. 全角色权限与功能入口

### 5.1 后端权限矩阵（实测结果）

| 编号 | 权限边界场景 | 匿名 | USER | STAFF | ADMIN(全权) | ADMIN(受限) | SUPER_ADMIN | 结果 |
|---|---|---:|---:|---:|---:|---:|---:|---|
| PERM-02 | 公开浏览 /service-categories | 200 | 200 | 200 | 200 | 200 | 200 | 通过 |
| PERM-03 | 客户订单 /orders | 401 | 200 | 200 | 200 | 200 | 200 | 通过 |
| PERM-04 | 工作台 /dashboard | 401 | 200 | 200 | 200 | 200 | 200 | 通过 |
| PERM-05 | 经营统计 /statistics/overview | 401 | 403 | 403 | 200 | 200 | 200 | 通过 |
| PERM-06 | 管理端订单 /admin/orders | 401 | 403 | 403 | 200 | 200 | 200 | 通过 |
| PERM-07 | 账号管理 /admin/accounts | 401 | 403 | 403 | 403 | 403 | 200 | 通过 |
| PERM-08 | 审计日志 /admin/audit-logs | 401 | 403 | 403 | 403 | 403 | 200 | 通过 |
| PERM-09 | 平台参数查看 /admin/platform-configs | 401 | 403 | 403 | 200 | 200 | 200 | 通过 |
| PERM-10 | 信用详情 /me/score（STAFF 专属） | 401 | 403 | 200 | 403 | 403 | 403 | 通过 |
| PERM-11 | 我的项目 /service-items/mine（STAFF 专属） | 401 | 403 | 200 | 403 | 403 | 403 | 通过 |
| PERM-12 | 结算查看 /admin/staff-incomes（settlement:view） | 401 | 403 | 403 | 200 | 403 | 200 | 通过 |
| PERM-13 | 入驻审核 /admin/staff-applications（staff_application:view） | 401 | 403 | 403 | 200 | 403 | 200 | 通过 |
| PERM-14 | 投诉列表 /admin/complaints（complaint:view） | 401 | 403 | 403 | 200 | 403 | 200 | 通过 |

> 说明：受限管理员为由超级管理员创建、仅授予 `order:view_all` 的测试账号（ID 33654），实测仅能访问订单列表类接口，结算、入驻审核、投诉、打款、手工调分、平台参数修改等均被拒绝。

### 5.2 敏感操作与越权验证

| 编号 | 场景 | 结果 | 证据 |
|---|---|---|---|
| PERM-01 | 超级管理员创建仅含 order:view_all 的管理员账号 | 通过 | admin2 userId=33654, permissions=["order:view_all"] |
| PERM-15 | 平台参数修改：有 platform:config 可改，受限管理员 403，停用参数拒绝 | 通过 | ADMIN 200；ADMIN_LIMITED 403；USER 403；停用参数 10001 |
| PERM-16 | 处罚/结算操作权限：受限管理员不可登记打款与手工调分 | 通过 | 受限管理员打款/调分均 403；全权管理员通过鉴权进入业务校验 |
| PERM-17 | 排名权重配置：仅 ranking:config（超管）可改，普通管理员 403 | 通过 | admin01 403；root01 200（保持原权重） |
| PERM-18 | 越权：另一客户不能查看/取消/查询他人订单与退款 | 通过 | 他人订单 GET=403, 取消=403, 退款=403, 支付=403 |
| PERM-19 | 越权：非指派人员不能确认/操作他人订单，其他客户不能操作他人地址 | 通过 | 他人确认=403, 他人查看订单=403, 他人改址=404, 删除地址=404 |
| PERM-20 | 越权：非本人不能访问私有证件签名地址，非本单服务人员不能举报评价 | 通过 | 他人访问私有材料=404, 管理员可访问=200, 其他人员举报=403, 客户举报=403 |

### 5.3 前端功能入口可见性核对

通过核对前端路由元信息（`frontend/src/router/index.js`）、管理端菜单过滤逻辑（`frontend/src/layouts/AdminLayout.vue`）、用户端导航与认证状态（`frontend/src/stores/auth.js`），并与登录接口返回的 `role`/`permissions` 对照，确认入口收敛规则如下：

| 角色 | 可见入口范围 | 与后端权限一致性 |
|---|---|---|
| 游客 | 首页、服务项目、服务人员、登录、注册；不可见工作台/订单/管理后台 | 一致（受保护路由守卫跳转登录） |
| USER（客户） | 工作台、预约管理/登记、新建/编辑/订单详情、地址簿、我的投诉、消息通知、入驻申请/我的入驻申请；不显示 STAFF 专属“我的服务项目/我的信用/我的收入/我的排班”，不进入 /admin | 一致（路由 `roles:['STAFF']` 与 `userOnly` 守卫） |
| STAFF（服务人员） | 工作台、我的服务项目、我的信用、我的收入、我的排班、订单管理、我的投诉、消息通知等；不进入 /admin | 一致（路由 roles 限制 STAFF） |
| ADMIN（管理员） | 后台首页、订单审核(需 order:view_all)、投诉工单(complaint:view)、入驻申请(staff_application:view)、服务项目审核/管理、服务人员/排班(staff:manage)、结算明细(settlement:view)、平台参数；菜单按权限点过滤，无 `ranking:config`/`account:view_all` 等治理权限时隐藏权限配置/用户管理/排名配置/审计日志 | 一致（与本次接口矩阵结果一致） |
| SUPER_ADMIN（超管） | 全部后台入口，含用户管理、权限配置、排名配置、审核操作日志、平台参数；不显示个人端 STAFF/USER 业务入口 | 一致（治理权限全集，业务接口按角色隔离） |

> 范围说明：本轮“功能入口可见性”基于前端路由/菜单权限配置核对 + 生产构建通过 + 登录角色/权限接口数据一致性验证，未执行多浏览器人工 UI/视觉回归与跨浏览器兼容性测试；上线前建议补充桌面/移动端主流浏览器冒烟。

## 6. 数据安全专项结果

| 编号 | 安全检查项 | 结果 | 说明 |
|---|---|---|---|
| SEC-01 | 安全响应头：CSP、X-Frame-Options、X-Content-Type-Options、Referrer-Policy 已配置 | 通过 | CSP/FrameOptions/nosniff/ReferrerPolicy 均存在；HSTS=HTTP 环境不输出（配置已声明，HTTPS 生效） |
| SEC-02 | 传输加密检查：当前后端为明文 HTTP，无 TLS 配置 | 警告 | 当前服务仅监听 HTTP 8081，未配置 TLS/HTTPS，生产环境需由网关强制 HTTPS 并启用证书 |
| SEC-03 | SQL 注入防护：登录/查询参数注入载荷不执行、不返回 500 | 通过 | 登录注入=401/20001；关键字注入=200/0；路径注入=400 |
| SEC-04 | XSS 防护：存储型脚本载荷按 JSON 原样返回，响应为 application/json | 通过 | JSON Content-Type=application/json；响应头 nosniff=nosniff |
| SEC-05 | 公开人员接口敏感字段脱敏，不泄露手机号/证件/内部账号 | 通过 | 公开列表与详情手机号脱敏（如 138****0101） |
| SEC-06 | 订单敏感信息按角色最小化：待确认订单不向客户展示完整服务人员手机号 | 通过 | 待确认订单客户视角 staffPhone=null；管理员可查看 |
| SEC-07 | 图片上传校验：伪装 HTML 的 jpg 被拒绝，合法 PNG 上传成功且可访问 | 通过 | 伪造 jpg 被拒（400/10001），合法 PNG=/uploads/e600935325a242f9851e7eabb9ea6aff.png |
| SEC-08 | 私有证件短时签名 URL：有效签名 200，篡改签名/过期均 401，目录穿越被拦截 | 通过 | 有效=200（image/png，CSP sandbox），篡改签名=401，过期=401，穿越=400 |
| SEC-09 | 私有证件上传校验文件头魔数，拒绝伪装成图片的 HTML（防存储型 XSS） | 通过 | 已拒绝: 400/10001 |
| SEC-10 | 越权/身份伪造：普通用户调用管理端与内部角色升级接口均被拒绝 | 通过 | 普通用户访问管理端=403；管理员越权授权=403 |
| SEC-11 | 支付回调验签：缺失签名/伪造签名返回 400 验签失败 | 通过 | 空签名=400/10001，伪造签名=400/150004 |
| SEC-12 | 金额篡改防护：支付金额与订单金额不一致时拒绝支付 | 通过 | 按服务端订单金额计算，已取消订单支付被拒: 409/80002 |
| SEC-13 | 通知/私密资源访问控制：他人不能标记已读，匿名不可访问私有业务接口 | 通过 | 他人通知越权=已拦截；匿名通知/地址=401 |
| SEC-14 | 敏感数据存储加密与脱敏：身份证号密文存储且接口脱敏 | 通过 | id_card 前缀=enc:v1:, 长度=71, 接口脱敏=1101**********1234 |
| SEC-15 | CORS 与 CSRF：未配置跨域放行，认证使用请求头 Bearer Token（无跨站 Cookie） | 通过 | 非法 Origin 无 ACAO 放行；登录响应无 Set-Cookie |
| SEC-16 | JWT 载荷最小化：仅含身份标识与有效期，不含密码/手机号/证件等敏感信息 | 通过 | claims=jti,sub,username,role,iat,exp |

### 6.1 安全项核验结论

- **传输过程加密**：本地开发环境为 HTTP（SEC-02 记为 WARN）；生产端已提供 Nginx HTTPS/TLS 终止模板、HSTS 配置示例，并由 `ProductionReadinessValidator` 在 prod profile 强制校验 `TLS_TERMINATED=true` 与 `https://` 公网地址，未配置时拒绝启动（ISSUE-04 已交付配置与校验）。
- **存储加密与脱敏**：密码使用 BCrypt（`$2a$10$`）哈希存储，JWT 无敏感载荷；身份证号已改为 AES-256-GCM 加密存储（`enc:v1:` 前缀，随机 IV），历史明文已由启动任务迁移加密，接口统一以 `idCardMasked` 脱敏返回（ISSUE-03 已修复）。
- **接口鉴权**：受保护接口无 Token/篡改 Token 返回 401，注销后旧 Token 因黑名单立即失效；匿名访问受保护接口统一返回 401；客户/服务人员/管理员越权访问订单、支付、退款、地址、私有证件、评价举报、通知均被 403/404 拦截；支付回调、金额均由服务端校验。
- **注入与 XSS**：登录/查询/路径注入载荷全部被参数化查询与类型校验安全处理，无 500 或数据泄露；JSON 响应 + 前端 Vue 转义，常规输入未出现反射/存储 XSS；私有证件上传已增加魔数校验与扩展名匹配，历史伪装文件读取被拒绝（ISSUE-02 已修复）。
- **文件与签名 URL**：公开图片上传按魔数校验（伪装 jpg 被 400/10001 拒绝）；私有文件上传校验真实图片类型并按检测结果返回 `image/*`，响应附加 `CSP sandbox`、`nosniff`、`no-store`；签名 URL 有效可读、篡改/过期返回 401、静态目录穿越返回 400。
- **其他**：CORS 未放行非法 Origin，登录不下发 Cookie（无 CSRF Cookie 面），安全响应头 CSP/X-Frame-Options/nosniff/Referrer-Policy 已配置；登录失败 5 次锁定 10 分钟、验证码 60 秒频控生效。

## 7. 全量测试用例执行明细

### 1. 认证与账号

| 编号 | 测试项 | 结果 | 优先级 | 证据/说明 |
|---|---|---|---|---|
| AUTH-01 | 健康检查公开可访问且返回正常 | 通过 | P2 中 | {"code":0,"message":"ok","data":{"status":"up","time":"2026-12-20T15:16:45.223802+08:00"}} |
| AUTH-02 | 固定种子账号 admin01/root01/客户/服务人员登录成功 | 通过 | P2 中 | admin01=ADMIN, root01=SUPER_ADMIN, 2024001=USER, staff01=STAFF |
| AUTH-03 | 手机号验证码发送（测试模式返回测试码）并触发 60 秒频控 | 通过 | P2 中 | 首次发送成功，60 秒内重复发送返回 429/40111 |
| AUTH-04 | 错误验证码注册被拒绝（40110） | 通过 | P2 中 | 错误验证码返回 400/40110 |
| AUTH-05 | 注册新客户成功、角色固定为 USER、密码库内为 BCrypt 哈希 | 通过 | P2 中 | userId=33651, role=USER, hash=$2a$10$... |
| AUTH-06 | 重复手机号注册被拒绝（40002）且不影响原账号 | 通过 | P2 中 | 返回 409/40002 |
| AUTH-07 | 错误密码 5 次后账号锁定 10 分钟 | 通过 | P2 中 | 第 6 次正确密码仍被锁定；locked_until=2026-12-20 15:26:47 |
| AUTH-08 | JWT 登出后旧 Token 立即失效（黑名单） | 通过 | P2 中 | 登出后旧 Token 访问 /auth/me 返回 401/40100 |
| AUTH-09 | 篡改 JWT 签名与无 Token 访问均返回 401 | 通过 | P2 中 | 篡改签名/缺失 Token 均 401 |

### 2. 核心业务全流程

| 编号 | 测试项 | 结果 | 优先级 | 证据/说明 |
|---|---|---|---|---|
| BIZ-01 | 客户地址簿新增、编辑、设默认与列表查询 | 通过 | P2 中 | addressId=211 |
| BIZ-02 | 新用户注册→上传私有证件→提交入驻申请（PENDING） | 通过 | P2 中 | applicationId=5, docId=16, status=PENDING |
| BIZ-03 | 管理员审核入驻申请通过，账号角色升级为 STAFF | 通过 | P2 中 | staffUserId=33653, staffId=12257, role=STAFF |
| BIZ-04 | 服务人员排班并发布服务项目→提交审核→管理员审核上架 | 通过 | P2 中 | scheduleId=35725, itemId=22039, DRAFT→PENDING_REVIEW→ON_SALE |
| BIZ-05 | 公开可约时段接口返回可选时段 | 通过 | P2 中 | day=2026-12-21, slots=17 |
| BIZ-06 | 客户下单创建 PENDING_CONFIRM 订单，金额与快照正确 | 通过 | P2 中 | orderId=7349, orderNo=HS202612201516478371, totalAmountFen=12000, staffPhone=null |
| BIZ-07 | 同一客户对同一项目存在进行中订单时禁止重复下单 | 通过 | P2 中 | 重复下单返回 409/80002 |
| BIZ-08 | 服务人员确认接单 PENDING_CONFIRM→CONFIRMED | 通过 | P2 中 | status=CONFIRMED, acceptedAt=2026-12-20 15:16:47 |
| BIZ-09 | 客户 MOCK 渠道支付成功，订单支付状态已同步 | 通过 | P2 中 | paymentId=555, paymentNo=PAY202612201516477698, SUCCESS, amountFen=12000 |
| BIZ-10 | 服务人员上传现场照片并开始服务 IN_SERVICE | 通过 | P2 中 | photo=/uploads/42c7dc55afd44018ac8f6be858424f37.png, status=IN_SERVICE |
| BIZ-11 | 服务人员提交完成→客户确认完成 COMPLETION_PENDING→COMPLETED | 通过 | P2 中 | COMPLETION_PENDING→COMPLETED, completedAt=2026-12-20 15:16:47 |
| BIZ-12 | 客户创建评价成功且不可重复评价，公开列表可见 | 通过 | P2 中 | evaluationId=3562 |
| BIZ-13 | 服务人员举报评价→管理员标记举报成立→排名分重算 | 通过 | P2 中 | reportId=141, score={"userId":33653,"staffName":"端到端服务人员E","score":53.3,"level":"IMPROVING","detailJson":"{\"rawScore\": 53.33, \"reportRate\": 1.0, \"bayesRating\": 3.5, \"ratingS |
| BIZ-14 | 取消费试算（不足 24h 按 10%）、取消并生成退款单 | 通过 | P2 中 | orderId=7350, fee=1200, refund=10800/SUCCESS |
| BIZ-15 | 已支付取消订单提交投诉→管理员优惠券补偿→优惠券落库 | 通过 | P2 中 | complaintId=171, user_coupon=1 |
| BIZ-16 | 服务人员拒绝待确认订单 REJECTED，不产生扣款 | 通过 | P2 中 | orderId=7351, status=REJECTED |
| BIZ-17 | 待确认订单改约成功，随后免费取消 | 通过 | P2 中 | orderId=7352, 14:00→15:00, CANCELLED |
| BIZ-18 | 在线预约创建并转为待确认订单 | 通过 | P2 中 | appointmentId=222, orderId=7353, CONVERTED |
| BIZ-19 | 管理员订单/看板/统计/收入/排行/审计等查询接口数据一致 | 通过 | P2 中 | orderCount=66, revenueFen=85800 |
| BIZ-20 | 手工调分默认冻结，且排名配置权重单键修改被拒绝 | 通过 | P2 中 | score=88.5 frozen=true；单键修改 weight_rating 返回 10001 |
| BIZ-21 | 管理员手工调分（detailJson 为空）后，服务人员 /me/score 仍应正常返回五维详情 | 通过 | P1 高 | score=88.5, dimensions=5 |

### 3. 全角色权限与越权

| 编号 | 测试项 | 结果 | 优先级 | 证据/说明 |
|---|---|---|---|---|
| PERM-01 | 超级管理员创建仅含 order:view_all 的管理员账号 | 通过 | P2 中 | admin2 userId=33654, permissions=["order:view_all"] |
| PERM-02 | 公开浏览接口：游客/全角色均可访问 | 通过 | P2 中 | anon=200, USER=200, STAFF=200, ADMIN_FULL=200, ADMIN_LIMITED=200, ROOT=200 |
| PERM-03 | 客户订单接口：游客 401，登录角色 200 | 通过 | P2 中 | anon=401, USER=200, STAFF=200, ADMIN_FULL=200, ADMIN_LIMITED=200, ROOT=200 |
| PERM-04 | 工作台接口：游客 401，登录角色 200 | 通过 | P2 中 | anon=401, USER=200, STAFF=200, ADMIN_FULL=200, ADMIN_LIMITED=200, ROOT=200 |
| PERM-05 | 经营统计：仅 ADMIN/SUPER_ADMIN 角色可访问 | 通过 | P2 中 | anon=401, USER=403, STAFF=403, ADMIN_FULL=200, ADMIN_LIMITED=200, ROOT=200 |
| PERM-06 | 管理端订单列表：普通用户/STAFF 403，有权限管理员可访问 | 通过 | P2 中 | anon=401, USER=403, STAFF=403, ADMIN_FULL=200, ADMIN_LIMITED=200, ROOT=200 |
| PERM-07 | 管理端账号管理与审计日志：仅超级管理员可访问 | 通过 | P2 中 | anon=401, USER=403, STAFF=403, ADMIN_FULL=403, ADMIN_LIMITED=403, ROOT=200 |
| PERM-08 | 审计日志：仅超级管理员可访问 | 通过 | P2 中 | anon=401, USER=403, STAFF=403, ADMIN_FULL=403, ADMIN_LIMITED=403, ROOT=200 |
| PERM-09 | 平台参数查看：仅管理员角色 | 通过 | P2 中 | anon=401, USER=403, STAFF=403, ADMIN_FULL=200, ADMIN_LIMITED=200, ROOT=200 |
| PERM-10 | 服务人员专属接口 /me/score 与 /me/incomes：仅 STAFF | 通过 | P2 中 | anon=401, USER=403, STAFF=200, ADMIN_FULL=403, ADMIN_LIMITED=403, ROOT=403 |
| PERM-11 | 服务人员专属接口 /service-items/mine：游客/非 STAFF 均拒绝，仅 STAFF 可访问 | 通过 | P2 中 | anon=401, USER=403, STAFF=200, ADMIN_FULL=403, ADMIN_LIMITED=403, ROOT=403 |
| PERM-12 | 管理端结算查看：需 settlement:view 权限 | 通过 | P2 中 | anon=401, USER=403, STAFF=403, ADMIN_FULL=200, ADMIN_LIMITED=403, ROOT=200 |
| PERM-13 | 管理端入驻审核：需 staff_application:view 权限 | 通过 | P2 中 | anon=401, USER=403, STAFF=403, ADMIN_FULL=200, ADMIN_LIMITED=403, ROOT=200 |
| PERM-14 | 管理端投诉列表：需 complaint:view 权限 | 通过 | P2 中 | anon=401, USER=403, STAFF=403, ADMIN_FULL=200, ADMIN_LIMITED=403, ROOT=200 |
| PERM-15 | 平台参数修改：有 platform:config 可改，受限管理员 403，停用参数拒绝 | 通过 | P2 中 | ADMIN 200；ADMIN_LIMITED 403；USER 403；停用参数 10001 |
| PERM-16 | 处罚/结算操作权限：受限管理员不可登记打款与手工调分 | 通过 | P2 中 | 受限管理员打款/调分均 403；全权管理员通过鉴权进入业务校验 |
| PERM-17 | 排名权重配置：仅 ranking:config（超管）可改，普通管理员 403 | 通过 | P2 中 | admin01 403；root01 200（保持原权重） |
| PERM-18 | 越权：另一客户不能查看/取消/查询他人订单与退款 | 通过 | P2 中 | 他人订单 GET=403, 取消=403, 退款=403, 支付=403 |
| PERM-19 | 越权：非指派人员不能确认/操作他人订单，其他客户不能操作他人地址 | 通过 | P2 中 | 他人确认=403, 他人查看订单=403, 他人改址=404, 删除地址=404 |
| PERM-20 | 越权：非本人不能访问私有证件签名地址，非本单服务人员不能举报评价 | 通过 | P2 中 | 他人访问私有材料=404, 管理员可访问=200, 其他人员举报=403, 客户举报=403 |

### 4. 数据安全专项

| 编号 | 测试项 | 结果 | 优先级 | 证据/说明 |
|---|---|---|---|---|
| SEC-01 | 安全响应头：CSP、X-Frame-Options、X-Content-Type-Options、Referrer-Policy 已配置 | 通过 | P1 高 | CSP/FrameOptions/nosniff/ReferrerPolicy 均存在；HSTS=HTTP 环境不输出（配置已声明，HTTPS 生效） |
| SEC-02 | 传输加密检查：当前后端为明文 HTTP，无 TLS 配置 | 警告 | P1 高 | 当前服务仅监听 HTTP 8081，未配置 TLS/HTTPS，生产环境需由网关强制 HTTPS 并启用证书 |
| SEC-03 | SQL 注入防护：登录/查询参数注入载荷不执行、不返回 500 | 通过 | P1 高 | 登录注入=401/20001；关键字注入=200/0；路径注入=400 |
| SEC-04 | XSS 防护：存储型脚本载荷按 JSON 原样返回，响应为 application/json | 通过 | P2 中 | JSON Content-Type=application/json；响应头 nosniff=nosniff |
| SEC-05 | 公开人员接口敏感字段脱敏，不泄露手机号/证件/内部账号 | 通过 | P2 中 | 公开列表与详情手机号脱敏（如 138****0101） |
| SEC-06 | 订单敏感信息按角色最小化：待确认订单不向客户展示完整服务人员手机号 | 通过 | P2 中 | 待确认订单客户视角 staffPhone=null；管理员可查看 |
| SEC-07 | 图片上传校验：伪装 HTML 的 jpg 被拒绝，合法 PNG 上传成功且可访问 | 通过 | P1 高 | 伪造 jpg 被拒（400/10001），合法 PNG=/uploads/e600935325a242f9851e7eabb9ea6aff.png |
| SEC-08 | 私有证件短时签名 URL：有效签名 200，篡改签名/过期均 401，目录穿越被拦截 | 通过 | P1 高 | 有效=200（image/png，CSP sandbox），篡改签名=401，过期=401，穿越=400 |
| SEC-09 | 私有证件上传校验文件头魔数，拒绝伪装成图片的 HTML（防存储型 XSS） | 通过 | P1 高 | 已拒绝: 400/10001 |
| SEC-10 | 越权/身份伪造：普通用户调用管理端与内部角色升级接口均被拒绝 | 通过 | P2 中 | 普通用户访问管理端=403；管理员越权授权=403 |
| SEC-11 | 支付回调验签：缺失签名/伪造签名返回 400 验签失败 | 通过 | P1 高 | 空签名=400/10001，伪造签名=400/150004 |
| SEC-12 | 金额篡改防护：支付金额与订单金额不一致时拒绝支付 | 通过 | P2 中 | 按服务端订单金额计算，已取消订单支付被拒: 409/80002 |
| SEC-13 | 通知/私密资源访问控制：他人不能标记已读，匿名不可访问私有业务接口 | 通过 | P2 中 | 他人通知越权=已拦截；匿名通知/地址=401 |
| SEC-14 | 敏感数据存储加密与脱敏：身份证号密文存储且接口脱敏 | 通过 | P1 高 | id_card 前缀=enc:v1:, 长度=71, 接口脱敏=1101**********1234 |
| SEC-15 | CORS 与 CSRF：未配置跨域放行，认证使用请求头 Bearer Token（无跨站 Cookie） | 通过 | P2 中 | 非法 Origin 无 ACAO 放行；登录响应无 Set-Cookie |
| SEC-16 | JWT 载荷最小化：仅含身份标识与有效期，不含密码/手机号/证件等敏感信息 | 通过 | P1 高 | claims=jti,sub,username,role,iat,exp |

## 8. 上线前剩余事项与建议

1. **已完成整改（本次复测通过）**
   - ISSUE-01：手工调分空 detailJson 防护与历史脏数据清理，`/me/score` 正常返回五维详情。
   - ISSUE-02：私有材料魔数校验、真实类型响应、CSP 隔离与历史伪造文件拦截。
   - ISSUE-03：身份证号 AES-256-GCM 加密存储、V33 扩列与历史明文迁移。
   - ISSUE-04：已提供 Nginx HTTPS 模板、环境变量示例与 prod 启动强制校验。
   - ISSUE-05：`/service-items/mine` 等受保护接口匿名访问统一 401。
2. **部署阶段必须执行**
   - 按 `deploy/nginx-https.conf.example` 配置 443 证书、TLS 1.2/1.3、HTTP→HTTPS 301 与 HSTS；后端设置 `TLS_TERMINATED=true`、`APP_PUBLIC_BASE_URL=https://域名`。
   - 生成至少 32 字节随机 `ID_CARD_ENCRYPTION_KEY` 并妥善托管/备份（密钥丢失将无法解密历史身份证号）；如轮换密钥需配套重加密脚本。
   - 生产模式关闭 MOCK 支付并配置真实支付/短信适配器与真实密钥（`ProductionReadinessValidator` 会 fail-closed 拦截不完整配置）。
3. **后续建议（非阻塞）**
   - ISSUE-06：评估将 Token 从 localStorage 迁移至 HttpOnly+Secure+SameSite Cookie 或短时效内存 Token + 刷新机制。
   - 补充前端浏览器 UI 自动化与跨浏览器回归（登录、菜单入口、订单全流程点击）。

## 附录：执行环境与测试数据

- 后端服务地址：`http://localhost:8081`
- 后端自动化：35 个测试类 / 292 项，全部通过（`mvn clean test`，JDK 21；Spring Boot 4.1.3；Flyway V33）
- 前端构建：`npm run build` 通过
- 实时测试执行时间：2026-12-20T07:16:50.083Z
- 本次实时测试数据（测试库）：主订单 `7349`、取消费/投诉订单 `7350`、项目 `22039`、服务人员 `12257`（userId `33653`）、入驻申请 `5`、投诉 `171`、受限管理员 userId `33654`。
- 说明：实时测试数据均带时间戳标识，未清理测试库表；如后续需要保持演示库整洁，可按上述 ID 及手机号尾号 `5132` 清理。
