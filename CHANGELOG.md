# 变更记录

本项目所有重要变更均记录在此文件，格式参考 Keep a Changelog。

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
