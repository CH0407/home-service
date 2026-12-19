# 变更记录

本项目所有重要变更均记录在此文件，格式参考 Keep a Changelog。

## [Unreleased] - 产品业务规则 v1 落地

### Added

- 结构化服务计价：固定套餐、按小时、按面积、按件和询价项目共享价格与时长计算。
- 注册手机号验证码基础设施：dev/test 使用明确标识的测试短信，生产缺少真实提供方时拒绝启动。
- 投诉工单 24 小时首次响应 SLA、12 小时提醒、超时升级和首次响应字段。
- 管理员线下打款登记接口与页面，记录打款方式、流水号与审计日志。
- 入驻申请必须上传证件或资质材料，管理员可查看脱敏身份信息和材料有效期。

### Fixed

- 未支付订单不能再开始或完成服务；支付渠道未配置时明确拒绝，不生成虚假待支付单。
- 退款只有测试渠道可完成模拟成功；真实支付渠道未接入退款适配器时禁止直接标记成功。
- 服务完成收入进入 7 天冻结期，只对支付成功、冻结期满且无未结投诉的净实收结算。
- 营收统计改为成功支付减退款后的净实收。
- 接单后 30 分钟未支付自动取消并释放人员；接单邀请 30 分钟未确认自动失效。
- 服务开始前的已确认订单允许管理员改派；改约、改派和排班变更通知受影响人员。
- 有在途订单的排班禁止删除。
- 接单并支付后向订单双方开放电话，完成或取消后隐藏对方号码。
- 取消真实支付渠道禁止伪造退款成功；Mock 渠道明确显示“测试退款”。
- 生产 Docker 部署启用 prod profile，缺少真实支付、短信适配器或安全密钥时拒绝启动。

## [v0.10.0] - 2026-12-19

> 正式 Git 发布标签。本版本累计包含 `v0.9.0` 之后尚未打标签的开发阶段改动；下方 `0.9.1`–`0.11.1` 是过程记录，不代表已发布过同号 Git 标签。

### Added

- 订单详情页与服务人员公开详情页，完善订单、人员、项目之间的统一跳转。
- 站内通知关联订单、入驻申请、投诉和服务项目；新增单条已读接口与前端业务跳转。
- 管理端菜单和路由按管理员权限点收敛，普通管理员只看到已授权模块。
- 预约与订单表单复用地址草稿逻辑，改善地址选择、回填和移动端操作。

### Changed

- 完成通知、项目审核、投诉、订单和人员申请之间的业务联动，关联对象统一写入通知。
- 更新管理端看板、列表、状态卡和公共组件样式，统一用户端与管理端的页面反馈。
- 文档全面切换到前后端分离口径，并明确标注数据库设计与前端迁移方案的历史边界。
- Docker Compose 显式设置后端容器监听 `8080`，与 Nginx 反向代理和容器暴露端口保持一致。

### Removed

- 删除根目录旧 Thymeleaf 单体源码、模板、静态资源与根 `pom.xml`。

### Database

- 新增 `V21__notification_business_link.sql`，为通知增加逻辑业务关联字段。
- 新增 `V22__notification_service_item_link.sql`，关联类型增加 `SERVICE_ITEM`。
- 数据库迁移链更新至 V22，共 25 张业务表。

### Tests

- 后端 30 个测试套件、257 条用例全部通过。
- 前端 `npm run build` 通过。
- MySQL 8.4 上 22 个 Flyway 迁移校验通过。

## [0.11.1] - 2026-12-16

### Fixed
- 管理员退款现在会在同一事务内写入审计日志（`ORDER / REFUND / SERVICE_ORDER`，记录退款金额与原因），并补充单测与实时接口回归。
- 客户端 / 服务人员端桌面侧边栏「退出登录」补充成功提示并立即跳转登录页，清除 Token 后不再停留受保护页面。
- 管理员直接访问用户端首页 `/` 自动重定向 `/admin`；公开项目与服务人员列表的管理入口保持可用。
- 公开服务人员列表 / 详情手机号脱敏为 `138****0104`，公开页面隐藏电话列与电话搜索提示；管理端接口仍返回完整手机号，补充脱敏接口测试。
- 预约创建 / 修改校验服务日期不得早于当天且不超过未来 14 天；新增过去日期、超 14 天与第 14 天边界的单测及接口测试。
- 管理端布局在 ≤768px 宽度下将侧栏收缩为图标栏并隐藏顶部次要信息，管理端首页在 390px / 360px 宽度下不再横向溢出。

### Tests
- 后端 30 个测试类 / 257 条用例全绿（新增 6 条预约日期与退款审计用例）；前端 `npm run build` 通过；实时接口与 Playwright 复测通过。

## [0.11.0] - 2026-12-16

### Added
- 客户地址簿接口：`GET/POST /api/v1/addresses`、`PUT/DELETE /api/v1/addresses/{id}`、`PATCH /api/v1/addresses/{id}/default`；第一条自动默认、默认地址唯一、删除默认后自动提升、最多 20 条、仅本人可操作。
- 预约转订单接口 `POST /api/v1/appointments/{id}/convert`：支持补选服务项目（`itemId`）、可选指派人员（`staffId`）、精确上门时间（`serviceStartAt`，按预约时段起点预填可调整），复用正常下单全部校验。
- 前端新增「地址簿」页（增删改、设为默认），下单表单与预约表单均可从地址簿选择并自动填充（下单同时关联 `addressId`）。
- 预约列表新增「转订单」弹窗（补选项目 / 可选人员 / 上门时间预填），已转订单的预约显示「已转订单」状态与「查看订单」入口。
- 错误码 `130002`：当前预约状态不允许该操作（已转订单 / 已完成 / 已取消 / 重复转换 / 改删已转订单预约）；`160001`：地址已被订单引用，无法删除。

### Changed
- 预约状态新增 `CONVERTED`（已转订单，终态）；`AppointmentResponse` 增加 `orderId`；已转订单的预约禁止修改与删除。
- 预约转订单生成 `PENDING_CONFIRM` 订单，预约与订单通过 `order_id` 唯一关联；补选项目时同步回写预约项目与快照。

### Database
- 新增 `V20__address_book_and_appointment_convert.sql`（纯增量，不修改 V1–V19）：`appointment` 增 `order_id` 唯一索引与外键，重建预约状态 CHECK 纳入 `CONVERTED`。
- 测试库已迁移至 v20；后端测试 30 个测试类 / 251 条全绿。

## [内部阶段 0.10.0] - 2026-12-16

### Added
- 投诉工单（V18）：`complaints` 表记录投诉类型、内容、证据图片、处理状态、解决方案与补偿方式（`RED_PACKET` 线上现金红包 / `COUPON` 优惠券 + 金额）。
- 客户接口 `POST /api/v1/orders/{id}/complaints`、`GET /api/v1/me/complaints`：仅本人「已完成」或「已取消且已支付」订单可投诉，同一订单未结投诉不可重复提交，证据图片 ≤3 张且必须是 `/uploads/` 地址。
- 管理端接口 `GET /api/v1/admin/complaints`、`POST /api/v1/admin/complaints/{id}/handling`：解决方案必填，红包/优惠券补偿金额必须 >0，处理动作写审计并通知客户。
- 新增权限点 `complaint:view` / `complaint:handle`，随管理员授权清单下发。
- 开始服务节点（V19）：`service_order` 新增 `started_at`、`service_photos`；新增 `IN_SERVICE`（服务中）状态与 `START` 轨迹动作。
- 接口 `POST /api/v1/orders/{id}/start`：被指派人员或管理员上传 1-3 张现场照片后「已确认 → 服务中」，缺图返回 10001。
- 前端：订单列表「开始服务」弹窗（照片上传）、客户「投诉」弹窗与「我的投诉」页、管理端「投诉工单」页（筛选 + 处理弹窗）。

### Changed
- 状态机改为「已确认 → 服务中 → 已完成」，已确认订单不能直接完成（80002）；完成仅允许 `IN_SERVICE → COMPLETED`。
- 订单进入服务中后不可取消（试算直接返回不可取消并提示走投诉），`ACTIVE_STATUSES` 与排班时段占用同步纳入 `IN_SERVICE`。
- 管理端订单列表：已完成订单只展示「售后走投诉」提示；已确认不再显示完成按钮，服务中才显示完成。
- 前端开发代理新增 `/uploads` 转发，保证现场照片与证据图片可直接预览。

### Database
- 新增 `V18__complaint_tickets.sql`、`V19__order_started_service_photos.sql`（纯增量，不修改 V1–V17）；V19 重建订单状态与轨迹动作 CHECK 约束以纳入 `IN_SERVICE` / `START`。
- 测试库已迁移至 v19；后端测试 235 条全绿。

## [0.9.2] - 2026-12-16

### Added
- 取消费阶梯规则（V17）：`order.cancel_free_hours=24`、`order.cancel_fee_rate=0.10`、`order.cancel_fee_cap_fen=5000`，旧参数 `order.cancel_fee_fen` 停用。
- 取消已支付订单时同事务生成 `order_refund` 退款单并回写 `service_order.refunded_fen`；通知文案带上退款金额。
- 预约时限参数：`booking.min_lead_minutes=120`（下单最晚提前量）、`booking.reschedule_min_minutes=240`（自助改约截止）。
- 客户退款记录接口 `GET /api/v1/orders/{id}/refunds`（本人或管理员，非本人 80005）。
- 新增测试 `OrderCancelRefundApiTest`（8 条）与 `RefundServiceTest` 已完成订单拒退用例。

### Changed
- 取消试算与取消接口统一按「免费窗 + 违约金比例、单笔上限」计算：待确认免费；已确认未开始且距开始 ≥24 小时全额退实付，不足 24 小时扣 `min(实付×10%, 50 元)`；未支付订单不产生退款。
- 已完成订单拒绝退款（含部分退款），返回 80002「已完成订单不支持退款，请通过客服投诉处理」；管理端订单列表移除已完成订单的退款入口，改为提示走投诉。
- 下单校验最晚提前量与可提前预约天数；改约校验「距开始不足 4 小时不可自助改约」，新时间同样受提前量与 14 天限制。
- `GET /staff/{id}/slots` 与下单口径对齐：超出预约天数的日期返回空列表，不足提前量的时段标记不可约。
- 客户订单列表新增「退款」列，取消前弹出服务端试算结果（取消费、可退金额、规则说明）。

### Database
- 新增 `V17__order_cancel_refund_rules.sql`（纯增量，不修改 V1–V16）。


## [0.9.1] - 2026-12-16

### Added
- 管理端「平台参数」页 `/admin/platform-configs`：逐行编辑抽成比例、结算周期、时段粒度、订单超时等参数并保存；无 `platform:config` 的账号只读。
- 管理端「结算明细」页 `/admin/incomes`：按人员/结算日/状态筛选，顶部汇总订单金额、平台抽成、人员净收入与条数；新增 `GET /admin/staff-incomes/summary`。
- 管理端「排班管理」页 `/admin/staff-schedules`：查看并代服务人员新增/删除排班。
- 服务人员「我的收入」页 `/my-incomes`：展示每单金额、抽成、净收入、结算日与出款状态，并提供本页净收入合计。
- 结算汇总接口与汇总测试（`StaffIncomeServiceTest` 增加汇总用例）。

### Changed
- 管理端侧栏新增「结算明细」「排班管理」「平台参数」，服务人员侧栏新增「我的收入」。
- 微信/支付宝、微信商家转账、提现与资质合规项继续只保留接口与参数位，未接入真实渠道。

### Database
- 无新增迁移；沿用 V14–V16。


## [0.9.0] - 2026-12-16

### Added
- 平台参数中心 `platform_configs`（V14）：抽成 5%、T+1、时段粒度 30 分钟、48 小时确认超时、取消费、在途上限等统一落库；`GET/PUT /api/v1/admin/platform-configs`，修改按类型校验并写审计，新增权限点 `platform:config`。
- 服务人员排班 `staff_schedules`（V15）：本人排班增删查、管理端代排班、公开可约时段 `GET /api/v1/staff/{id}/slots`（按项目时长过滤，已被订单占用的时段标记不可约）。
- 收入与结算 `staff_income_records`（V16）：订单完成后按抽成比例拆分，`settle_date = 完成日 + 1`，每日 02:00 由 `SettlementScheduler` 生成，一单一条、重复执行不重复计费；新增 `/me/incomes`、`/admin/staff-incomes`。
- 支付网关抽象 `PaymentGateway`，`MOCK` 渠道改为网关实现；微信/支付宝待资质到位后新增实现类即可，订单支付流程不变。
- 服务人员端新增「我的排班」页面；客户下单选人后展示可约时段并据此提交上门时间。
- 新增测试：`PlatformConfigApiTest`、`StaffScheduleApiTest`、`StaffIncomeServiceTest`，全量 211 条。

### Changed
- 下单、改约、改派接入时段校验：人员已排班时服务区间必须落在可约窗口内，人员时段冲突返回 409/80002。
- 服务人员「订单管理」改为服务人员视角（`side=staff`），仅展示指派给自己的订单；订单行内操作按钮按角色收敛（客户：改约/支付/评价/取消，服务人员：确认接单/拒单/完成）。
- 登录跳转修正：客户不会再被 `redirect=/admin` 带到 403 页。
- 管理端「用户管理」收敛为超级管理员专属（菜单 + 路由），避免管理员进入后出现 403 与未捕获异常。
- 移动端适配（≤768px）：导航改为横向可滚动、侧栏改为顶部横向分组、表单标签上下堆叠、弹窗宽度自适应，客户端/服务人员端可直接用手机访问；管理端保持 PC。

### Database
- 新增 `V14__platform_configs.sql`、`V15__staff_schedules.sql`、`V16__staff_income_records.sql`；未修改 V1–V13。
- 开发种子数据为服务人员补齐未来 7 天排班（09:00–12:00、13:00–18:00），并给 admin01 追加 `platform:config` 授权。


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
