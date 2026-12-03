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

说明：

- 上述接口由 `AuthApiController` 提供，路径已加入 `LoginInterceptor` 排除列表。
- 现有 Thymeleaf 页面入口 `/login`、`/register` 保持原有 Session 登录流程，不在本次 API 变更范围内。
