# 变更记录

本项目所有重要变更均记录在此文件，格式参考 Keep a Changelog。

## [0.8.0] - 2026-12-16

### Added
- 登录失败锁定：同一账号连续 5 次密码错误锁定 10 分钟（`V12__login_lockout.sql`，`sys_user.login_fail_count` / `locked_until`），成功登录清零。
- 安全响应头：`X-Content-Type-Options`、`X-Frame-Options`、`Content-Security-Policy`、`Referrer-Policy`、`HSTS`。
- `RequestSizeLimitFilter`：普通请求体限制 100KB（返回 413 / 10001），图片上传保留 2MB。
- `RequestIdFilter`：生成 `requestId` 写入 MDC 与响应头 `X-Request-Id`；新增 `logback-spring.xml` 统一日志格式。
- JaCoCo 覆盖率报告（`mvn clean test jacoco:report`），新增安全加固与 5 个 Service 单元测试，共 48 条。
- 新增 `docs/06-测试报告.md`。

### Changed
- 登录成功/失败、项目审核、订单确认/完成/拒绝/取消等关键操作补充结构化日志；越权访问记录 warn 日志。
- 管理员拒绝访问日志不包含敏感参数。

## [0.7.1] - 2026-12-16

### Added
- 服务人员公开列表 `GET /api/v1/staff` 支持 `sort=rank`（默认按排名降序）与 `sort=default`（id 倒序回退），响应增加 `level` / `levelLabel`，不返回原始分数。
- 防刷参数改为 `ranking_config` 可配置：`max_orders_per_customer`、`new_customer_days`、`new_customer_weight`（新增 `V11__ranking_config_more.sql` 增量迁移）。

### Changed
- `docs/10-服务人员权重排名规则.md` 收敛为 v1.1 五维模型，与实现保持一致；原 Q/R/A/P、快照、cohort、新人池、申诉、证书分级列为 P1。
- 前端服务人员列表支持按排名/默认排序切换，并展示等级徽章。

### Tests
- 新增 `StaffListRankingApiTest`（默认排序、default 回退、冻结处理、非法参数、详情展示）。
- `StaffRankingCheatIntegrationTest` 补充防刷参数可配置用例（共 6 条）。

## [Unreleased]

### Added
- 开发种子数据补充 5 个 STAFF 账号（`staff01`~`staff05`）、人员档案、认证档案与排名得分，覆盖优秀/良好/合格等级，人员排名与「我的信用」可直接演示。
- `DataSeeder` 增加历史乱码档案修复：姓名为纯问号的记录改写为中文姓名并改绑到独立 STAFF 账号。

### Changed
- 公开人员列表与详情不再返回内部账号 ID（`userId`），管理端接口保持不变。
- 前端登录失效处理改为 `utils/session.js` 事件桥接，移除 `api/request.js` 中的动态 import，消除 Vite 打包警告。

### Fixed
- 工作台 `/api/v1/dashboard`：非管理员仅返回本人订单、订单数与营收统计，修复返回他人订单联系方式与地址的隐私泄露。
- 管理端权限点：评价举报处理改为校验 `evaluation:report_handle`；新增 `staff:manage` 权限点并用于人员档案增删改；补齐权限目录可授予清单。
- 服务人员表单：补充 `userId` 关联账号并移除后端不支持的评分/入驻日期字段。
- 列表分页：前端下拉请求 `pageSize` 统一调整为 50，修复超过后端上限导致 400 的问题。
- 接单：服务人员已处于已预订状态时仍可确认其他时段订单（此前第二笔必报 2001）；已成交人员接单时先回流空闲再占用。
- 改约：`PATCH /orders/{id}/service-time` 补充与创建订单一致的时段冲突校验，与其他进行中订单重叠返回 80002。
- 退款：`RefundService.create` 对订单加悲观锁，避免并发退款超额；`service_order.refunded_fen` 改为 BIGINT（`V13__order_refunded_fen_bigint.sql`），去掉 int 强转溢风险。
- 服务项目表单：补回「项目卖点」与「封面图地址」字段，编辑保存不再清空原有卖点与封面。
- 管理端：普通管理员不再看到「审核操作日志」菜单，申请详情页在无 `audit:view` 时跳过日志请求，避免 403 打断详情加载。
- 预约：状态改由服务端控制，新建固定为待确认、编辑保持原状态，并移除表单中的状态下拉。

### Added
- 补齐项目骨架：`RULES.md`、`CHANGELOG.md`、`prompts/`、`skills/`。
- 服务人员五维度评分（服务评分、成交活跃、资质认证、取消控制、举报控制）与等级计算。
- 服务人员认证档案、当前得分、得分历史与排名参数配置（V7 迁移）。
- 评价举报流程：成立后对应评价不计入评分（V8 迁移）。
- 服务项目综合排序权重配置（V9 迁移）与五维排名权重配置（V10 迁移）。
- 公开服务项目列表支持 `comprehensive` / `latest` / `price_asc` 排序，并返回服务人员等级。
- 新增 `GET /api/v1/me/score` 我的信用分接口，返回总分、等级、五维度得分与改进建议。
- 防刷规则：互刷订单只计 3 单、自买自接返回 403、新客评价按半权计分、举报成立扣分。
- 前端新增「我的信用」页面、人员等级徽章与排名权重配置页。

## [0.1.0] - 2026-12-02

### Added
- 家政上门服务平台基线：Spring Boot + Thymeleaf + JPA + MySQL 的用户端与管理端完整功能。
- 架构全景图与需求、数据库、权限、错误码等文档（见 `docs/`）。
- 默认管理员账号初始化与统一异常处理。
