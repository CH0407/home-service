---
name: api-testing
description: 为 home-service 家政上门服务的 Spring Boot 后端接口编写 JUnit 5 + MockMvc 自动化测试。当用户要求为某个 Controller 或接口补充测试、生成接口用例清单、编写集成测试，或验证参数校验、登录鉴权、角色权限、资源归属与状态机约束时使用。适用于 backend/src/test 下的测试类新建与修改；不用于前端测试、纯手工接口调试或非接口层的单元测试。
---

# 接口自动化测试规范

## 一、适用场景

使用本技能：

- 为新增或修改的 Controller 接口补充自动化测试。
- 需要系统性覆盖正常、参数错误、未登录、无权限、状态不允许等情形。
- 需要生成可执行的 JUnit 5 + MockMvc 测试类并在本地运行验证。

不使用本技能：

- 前端页面或前端单元测试。
- 仅调试单个接口、不产出测试代码的临时验证。
- 与 HTTP 接口无关的纯工具类、纯算法测试。

## 二、测试环境与数据隔离（强制）

### 2.1 测试 Profile 与独立测试库

- 测试类必须激活 `test` Profile：`@ActiveProfiles("test")`。
- 测试配置固定读取 [application-test.yml](file:///c:/Users/33243/Documents/Trae-CN/home-service/backend/src/test/resources/application-test.yml)，连接独立测试库 `home_service_test`。
- 数据库连接信息只从环境变量读取：`MYSQL_HOST`、`MYSQL_PORT`、`MYSQL_DATABASE`、`MYSQL_USERNAME`、`MYSQL_PASSWORD`。
- 保持 `spring.jpa.hibernate.ddl-auto=validate` 与 `spring.flyway.enabled=true`，不得为了跑通测试改成 `create`、`create-drop` 或关闭 Flyway。
- 严禁把测试指向 `application-dev.yml`、开发库或生产库，严禁修改 `application-dev.yml` 来迁就测试。

### 2.2 每个测试的数据隔离

默认方案：**事务回滚**

- 测试类加 `@Transactional`，测试方法结束自动回滚。
- 每个用例的前置数据在 `@BeforeEach` 中创建，保证用例之间互不依赖、可任意顺序执行。
- 前置数据复用或扩展 [PermissionMockDataInitializer.java](file:///c:/Users/33243/Documents/Trae-CN/home-service/backend/src/test/java/com/homeservice/support/PermissionMockDataInitializer.java) 的模式：测试专用组件加 `@Profile("test")`，通过唯一后缀（如纳秒时间戳）生成手机号、名称，避免唯一索引冲突。

例外方案：**提交后仍需清理**

- 仅当业务依赖真实提交（异步、跨事务、需要绕过回滚观察结果）时，才不使用 `@Transactional`。
- 此时必须在 `@AfterEach` 或 `@Sql` 脚本中清理本用例创建的记录，只删除带唯一标记的数据，禁止 `TRUNCATE` 全表或清空他人数据。
- 无论采用哪种方案，用例结束后测试库必须恢复到执行前的状态。

## 三、用例设计要求（强制）

### 3.1 每个接口的最低覆盖

每个被测接口至少覆盖 4 类用例；涉及状态变化的接口必须增加第 5 类。

| 类别 | 必测内容 | 期望结果 |
| --- | --- | --- |
| 正常 | 合法入参 + 正确角色/资源归属 | 2xx，`code=0`，`message=ok`，断言关键 `data` 字段 |
| 参数错误 | 缺少必填字段、违反 `@Valid` 约束、类型不匹配、分页参数非法（`page<1`、`pageSize>50`） | 400，`code=10001`，`data=null` |
| 未登录 | 不带 Token、伪造 Token、过期 Token | 401，`data=null` |
| 无权限 | 已登录但角色不足，或用户 A 访问/修改用户 B 的资源 | 403，`data=null` |
| 状态不允许 | 对处于非法状态的记录执行变更，如取消已完成订单、审核非待审核申请、无支付记录退款 | 409（或接口约定的状态码），返回对应业务错误码，并断言数据库状态未改变 |

补充规则：

- 公开白名单接口（如登录、注册、公开商品查询）无法构造「未登录」和「无权限」场景时，可豁免对应类别，但必须在用例清单表格中注明豁免原因，并用「匿名可正常访问」替代验证。
- 错误码以 [error-codes.md](file:///c:/Users/33243/Documents/Trae-CN/home-service/docs/error-codes.md) 与实际实现为准。当前代码中 `RestAuthenticationEntryPoint` 返回 `1002`、`RestAccessDeniedHandler` 返回 `1003`，而文档登记为 `40100`、`40300`；发现不一致时必须在用例表中标注并向用户确认，不得擅自修改业务代码。
- 状态不允许类用例除断言响应外，还应重新查询数据库或调用详情接口，确认记录状态、金额等关键字段未被修改。

### 3.2 用例粒度与命名

- 一个测试方法只验证一个场景，禁止在一个方法里串联多个无关断言分支。
- 方法名使用 `接口方法_条件_期望`，如 `createOrder_missingAddress_shouldReturn10001`。
- 每个测试方法必须加中文 `@DisplayName`，直接写清场景和期望。

## 四、测试代码约定

- 位置：`backend/src/test/java/com/homeservice/` 下与生产代码对应的包，类名 `XxxControllerTest` 或 `XxxApiTest`。
- 基座：需要真实 Security 过滤链与数据库行为时，使用 `@SpringBootTest` + `@AutoConfigureMockMvc` + `@ActiveProfiles("test")` + `@Transactional`。仅在完全隔离 Controller 且不涉及鉴权、数据库时，才使用 `@WebMvcTest`。
- Boot 4 的 MockMvc 测试注解包路径为 `org.springframework.boot.webmvc.test.autoconfigure`，不要使用旧包名。
- 鉴权 Token 通过 `JwtService` 或测试夹具生成，密钥读取 `${app.jwt.secret}`，禁止硬编码密钥。
- 请求体优先用 Java 文本块构造，配合 `.formatted(...)` 注入夹具 ID，避免大段字符串拼接。
- 断言至少包含：HTTP 状态、`code`；失败场景追加 `data` 为 `null`；成功场景追加关键业务字段。
- 复用现有测试夹具与初始化器，不重复造数据；新增夹具时沿用 `@Profile("test")` 约定。

## 五、输出格式（必须遵守）

每次任务按以下顺序输出，不得跳过：

### 第一步：用例清单表格

先只输出表格，不写代码。列固定为：

| 编号 | 接口 | 用例类别 | 场景 | 前置数据 | 请求要点 | 期望 HTTP | 期望 code | 关键断言 |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |

要求：

- 每个接口的每一类用例单独一行，状态变化接口必须出现「状态不允许」行。
- 公开接口的豁免项单独标注原因。
- 文档与实现的错误码不一致时，在对应行标注待确认。

### 第二步：测试代码

表格确认后，编写完整可编译的测试类，包含包声明、导入、夹具准备、全部用例方法。代码中只保留必要注释。

### 第三步：运行测试

- 在 `backend` 目录执行：`mvn -Dtest=XxxTest test`；需要验证全部测试时执行 `mvn test`。
- 运行前确认 `home_service_test` 可连接、相关 `MYSQL_*` 环境变量已设置。
- 报告必须包含：执行的命令、通过/失败数量、失败用例的堆栈或断言差异。
- 只有实际执行通过才能声明「测试通过」。数据库不可用或环境缺失时，如实报告阻塞原因，不得伪造结果，也不得为了变绿而删除用例、加 `@Disabled` 或放宽断言。

## 六、禁止事项

- 禁止使用开发库、生产库或共享库运行测试。
- 禁止通过修改业务代码、关闭校验、跳过鉴权来让测试通过；测试暴露的缺陷先报告，由用户决定是否修复。
- 禁止只写正常路径，或用一个「万能」用例替代多类场景。
- 禁止用例之间共享可变状态、依赖执行顺序。
- 禁止提交临时脚本、测试数据文件或与本次测试无关的改动。
