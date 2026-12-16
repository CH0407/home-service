# 公开接口白名单

> 依据 `home-service/RULES.md` 5.4：可匿名访问的接口必须显式登记，白名单之外默认需要登录。
> 本文件与 `docs/04-权限.md` 第八节「公开接口登记」保持同步。

| 方法 | 路径 | 公开理由 | 负责人 |
| --- | --- | --- | --- |
| POST | `/api/auth/register` | 新用户注册必须匿名可访问；只创建 USER 角色，不涉及已有数据 | 项目负责人（待确认） |
| POST | `/api/auth/login` | 用户登录换取 Token 必须匿名可访问；失败统一提示，避免账号枚举 | 项目负责人（待确认） |
| POST | `/api/v1/auth/register` | 与 `/api/auth/register` 等价，沿用 RULES 的统一前缀 | 项目负责人（待确认） |
| POST | `/api/v1/auth/login` | 与 `/api/auth/login` 等价，沿用 RULES 的统一前缀 | 项目负责人（待确认） |
| POST | `/api/v1/auth/accounts` | 兼容旧路径，等价于注册 | 项目负责人（待确认） |
| POST | `/api/v1/auth/tokens` | 兼容旧路径，等价于登录 | 项目负责人（待确认） |
| GET | `/api/v1/service-categories` | 游客浏览服务分类，只读启用分类 | 项目负责人（待确认） |
| GET | `/api/v1/service-items` | 游客浏览上架服务项目，只读且仅返回展示字段 | 项目负责人（待确认） |
| GET | `/api/v1/service-items/{id}` | 游客查看上架服务项目详情；下架项目返回 404 | 项目负责人（待确认） |
| GET | `/api/v1/staff` | 游客浏览已审核公开的服务人员 | 项目负责人（待确认） |
| GET | `/api/v1/staff/{id}` | 游客查看公开服务人员详情 | 项目负责人（待确认） |
| GET | `/api/v1/staff/{id}/evaluations` | 游客查看公开评价，不含隐私字段 | 项目负责人（待确认） |
| GET | `/api/v1/staff/{id}/slots` | 游客查看该人员某天的可约时段（仅时间与占用标记），用于下单选时段 | 项目负责人（待确认） |
| POST | `/api/v1/payments/callback` | 第三方支付渠道服务端回调，必须验签且幂等（EX-04） | 项目负责人（待确认） |

说明：

- 上述接口由 `AuthApiController` 提供，路径已加入 `LoginInterceptor` 排除列表。
- 现有 Thymeleaf 页面入口 `/login`、`/register` 保持原有 Session 登录流程，不在本次 API 变更范围内。
