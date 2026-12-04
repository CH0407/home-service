---
name: api-development
description: 在 home-service 家政服务预约平台（Spring Boot 4.1.1 + Java 21 + MySQL 8）中新增或修改后端接口时使用。当用户要求「实现某个接口」「新增接口」「修改接口」时使用。
---

# 接口开发流程

## 开始前（必须先读）
1. RULES.md
2. docs/05-接口清单.md 中该接口的定义
3. docs/04-权限.md 中该接口需要的权限点和数据权限规则
4. 涉及状态变化时，读 docs/01-需求.md 的状态流转表（4.2 服务人员状态、4.3 订单状态）与第五部分「异常情况的处理决定」
5. 涉及表结构、枚举、索引时，读 docs/03-数据库.md 对应表与第五节「状态枚举与 CHECK 约束」
6. docs/02-架构.md 的分层约定与包结构

## 实现顺序
1. entity / dto：定义实体与请求/响应 DTO（带 Jakarta Validation 注解，放 dto/request、dto/response）
2. repository：继承 JpaRepository 写查询方法；严禁拼接 SQL
3. service：写业务规则、状态机配置表流转（ServiceOrderStatusMachine 等）、数据权限校验、多步写入加 @Transactional(rollbackFor = Exception.class)
4. controller：挂载 @PreAuthorize 与 @Valid，调用 service，用 ApiResponse.ok() 返回；路径统一 /api/v1 前缀
5. 如接口定义有变化，同步更新 docs/05-接口清单.md；新增错误码补登 docs/error-codes.md

## 禁止
- 不得在 controller 里写业务判断
- 不得拼接原生 SQL 字符串
- 不得直接返回包含 passwordHash 的 Entity（User 等）
- 不得绕过状态机配置表直接 setStatus()（订单、服务人员、服务项目状态）
- 不得跳过归属校验，按 ID 直接读写他人的订单、服务项目或评价

## 完成后必须输出
1. 改动了哪些文件
2. 替我运行对应 MockMvc 测试并汇报结果
3. 可能的风险和未覆盖的边界情况
