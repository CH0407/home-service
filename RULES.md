# RULES

## 一、工作方式

1. 先读 docs 再动手。
2. 一次只做一件事。
3. 修改前先列出要改的文件。
4. 如需运行终端命令，请替我执行并解释作用。

## 二、技术栈（不得擅自更换）

- 后端：Java 21 + Spring Boot 4.1.11 + Maven + MySQL 8 + Spring Data JPA + Flyway + Spring Security + JWT + Jakarta Validation。
- 前端：Vue 3 + Vite + Element Plus + Pinia + Vue Router + Axios。
- 测试：JUnit 5 + MockMvc + JaCoCo。
- 新增依赖或更换版本，须先在 `docs/02-架构.md` 登记并说明理由；未登记不得引入。

## 三、后端分层规则

- 依赖方向单向：`controller → service → repository → entity`，禁止反向依赖或跨层直调。
- `controller`：只接收参数、调 service、封装 `ApiResponse`；不写业务、不直接调 repository。
- `service`：业务规则与事务边界在此层，`@Transactional` 只加在这一层；不返回视图。
- `repository`：只做数据访问；复杂查询用 JPQL，禁止在 controller 拼接 SQL。
- `entity`：只映射表结构，不放业务方法；对外契约用 `dto/request`、`dto/response`，禁止直接暴露 entity。
- `security/config`：只做装配，不放业务代码。

## 四、接口约定

- 统一返回 `ApiResponse { code, message, data }`：成功 `code=0`、`message=ok`；失败 `data=null`。
- 路径前缀 `/api/v1`，资源用复数名词；GET 查询、POST 创建、PUT 更新、DELETE 删除。
- 分页参数 `page` 默认 1、`pageSize` 默认 20、最大 50；非法返回 `10001`。
- 错误码先登记到 `docs/error-codes.md` 再使用，只增不改、不复用。
- 公开接口必须在 `docs/api-permissions.md` 登记，白名单外默认需登录。

## 五、安全红线（不可触碰）

- 密码必须 BCrypt 哈希存储，禁止明文或可逆加密；日志不得输出密码与哈希。
- JWT 过期时间 2 小时，密钥只从环境变量读取，禁止提交仓库。
- 所有入参用 `@Valid` + 约束注解校验；失败走统一异常处理返回 `10001`。
- 按 ID 访问或修改的接口必须校验资源归属，禁止只靠前端隐藏入口。
- 异常信息不得含堆栈、SQL、表名、类名或第三方原文；未预期异常统一 `50001`。
- 数据库账号、JWT 密钥等敏感项不得写死仓库，一律走环境变量。

## 六、命名与提交规范

- 后端包名 `com.homeservice`；类名 UpperCamelCase，方法与变量 lowerCamelCase，常量 UPPER_SNAKE_CASE。
- 数据库表用 snake_case、字段小写下划线；实体与表一一对应。
- 前端组件 PascalCase 且文件名与组件名一致；变量与函数 lowerCamelCase。
- 提交信息格式 `type(scope): 描述`，type 取 feat / fix / docs / style / refactor / test / chore，中文一句话说清做了什么。
- 一次提交只做一件事；提交前必须用 `git status` 确认无 `.env`、`target/`、`node_modules/` 等不该提交的文件。
