# 公开接口白名单

> 更新日期：2026-12-19
> 代码依据：`com.homeservice.security.SecurityConfig`。白名单之外的接口默认需要有效 JWT。

| 方法 | 路径 | 公开理由 |
| --- | --- | --- |
| GET | `/api/health` | 应用存活检查，不返回业务数据，也不探测数据库 |
| POST | `/api/auth/register`、`/api/auth/login` | 兼容认证入口 |
| POST | `/api/v1/auth/register`、`/api/v1/auth/login` | 兼容认证入口 |
| POST | `/api/v1/auth/accounts` | 注册普通用户，只创建 `USER` |
| POST | `/api/v1/auth/tokens` | 登录并换取 JWT，失败响应避免账号枚举 |
| POST | `/api/v1/auth/phone-codes` | 发送注册手机号验证码；开发/测试使用明确标识的测试验证码 |
| GET | `/api/v1/service-categories` | 游客浏览启用的服务分类 |
| GET | `/api/v1/service-items`、`/api/v1/service-items/**` | 游客浏览上架服务项目和公开详情 |
| GET | `/api/v1/staff`、`/api/v1/staff/**` | 游客浏览公开人员、评价和可约时段；手机号等隐私字段已收敛 |
| POST | `/api/v1/payments/callback` | 第三方支付服务端回调；必须验签并保证幂等 |
| GET | `/uploads/**` | 图片标签无法附带 Authorization，用于读取已上传图片 |
| GET | `/api/v1/private-files/**` | 私有证件材料短时签名 URL；服务端校验 expires 与 HMAC，不是无保护公开文件 |

说明：

- 当前认证实现是 Spring Security + 无状态 JWT，不再使用旧版 Thymeleaf Session 拦截器。
- 公开路径不表示所有返回字段都公开；Service / DTO 必须继续移除手机号、内部账号 ID 等非公开字段。
- 支付回调接入真实渠道时必须校验收款渠道、金额、订单号和幂等键。
- 修改 `SecurityConfig` 白名单时应同步更新本文件。
