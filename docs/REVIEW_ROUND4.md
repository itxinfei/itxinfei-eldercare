# 第四轮审查结果（新增模块 + SQL 注入审计 + 测试覆盖 + 控制器规范）

> 本轮重点：AI/视频/餐饮三大新增模块代码质量；MyBatis SQL 注入全量审计；单元测试覆盖情况；Controller 规范一致性。

---

## 一、新增模块审查（AI / 视频 / 餐饮）

### 1.1 AiChatServiceImpl（✅ 设计良好）

**文件**：`zzyl-service/src/main/java/com/zzyl/service/impl/AiChatServiceImpl.java`

**架构亮点**：
- **可配置 provider**：`mock`（默认，离线可用）/ `dashscope`（真实大模型）
- **优雅降级**：DashScope 调用失败自动降级为 mock，不阻断业务
- **简化版 RAG**：命中的知识库内容拼入 system prompt 上下文
- **输入清洗**：`StrUtil.trim(question)` 去除首尾空白
- **资源安全**：`try-with-resources` 确保 `HttpResponse` 关闭

**无问题发现**。

---

### 1.2 VideoDeviceServiceImpl（✅ 简洁清晰）

**文件**：`zzyl-service/src/main/java/com/zzyl/service/impl/VideoDeviceServiceImpl.java`

**亮点**：
- **IDOR 防护**：`update` 方法以路径参数 `id` 为准覆盖请求体 `id`（第 42-45 行注释说明）
- **默认值处理**：`defaultStatus` / `defaultOnlineStatus` 抽取为私有方法
- 纯委托 Mapper，无业务逻辑

**无问题发现**。

---

### 1.3 DishServiceImpl（✅ 规范）

**文件**：`zzyl-service/src/main/java/com\zzyl\service\impl\DishServiceImpl.java`

**亮点**：
- **IDOR 防护**：`update` 方法以路径参数 `id` 为准（第 42-45 行注释说明）
- 标准 CRUD + `listAllEnabled` 业务方法

**无问题发现**。

---

## 二、SQL 注入全量审计

### 2.1 审计范围

- `zzyl-service/src/main/resources/mapper/` — 33 个 XML 文件
- `zzyl-security/src/main/resources/mapper/` — 8 个 XML 文件

### 2.2 `${}` 使用情况

| 文件 | 行号 | 内容 | 风险 |
|---|---|---|---|
| `UserMapper.xml` | 82 | `and ${userDto.params.dataScope}` | **低** |
| `PostMapper.xml` | 134, 157 | `and ${postDto.params.dataScope}` | **低** |
| `LeaveMapper.xml` | 64 | `AND ${params.dataScope}` | **低** |
| `RetreatMapper.xml` | 100 | `and ${params.dataScope}` | **低** |

### 2.3 风险评估

**结论：无用户输入导致的 SQL 注入风险。**

**原因**：
1. `dataScope` 值由 `DataScopeAspect` 切面生成，来源是 `role.getDataScope()`（枚举值：0/1/2/3/4）
2. 切面根据枚举值拼接**固定的 SQL 片段**（如 `dept_no = 'xxx'`、`dept_no IN (...)`、`create_by = 123`）
3. 用户输入（如 `deviceName`、`elderName`、`title`）均使用 `#{}` 参数化
4. 所有 `${}` 均有 `<if test="... != null">` 包裹

### 2.4 其他安全观察

- ✅ 无字符串拼接 SQL
- ✅ 无 `ORDER BY ${userInput}` 动态排序
- ✅ 无 `LIMIT ${offset}, ${limit}`（使用 PageHelper）
- ✅ 动态表名/列名场景不存在

---

## 三、单元测试覆盖

### 3.1 测试文件清单

| 模块 | 测试类 | 覆盖内容 |
|---|---|---|
| `zzyl-common` | `JwtUtilTest` | JWT 创建/解析、错误密钥、篡改、过期 |
| `zzyl-common` | `BillAmountCalcTest` | 空值兜底、按月分摊、跨月边界、除零保护 |
| `zzyl-common` | `NursingTaskTimeCalcTest` | 护理任务时间计算 |
| `zzyl-common` | `BeanCopyNullSafeTest` | Bean 拷贝空值安全 |
| `zzyl-common` | `NoProcessingTest` | 编号处理工具 |
| `zzyl-common` | `SnowflakeIdWorkerTest` | 雪花 ID 生成 |
| `zzyl-common` | `StringUtilsTest` | 字符串工具 |
| `zzyl-common` | `CodeUtilTest` | 编码工具 |
| `zzyl-common` | `UserThreadLocalTest` | 用户线程上下文 |
| `zzyl-common` | `ObjectUtilTest` | 对象工具 |
| `zzyl-common` | `CareGradeTest` | 护理等级枚举 |
| `zzyl-service` | `OperatorEnumTest` | 操作符枚举 |
| `zzyl-service` | `OrderStatusTest` | 订单状态枚举 |
| `zzyl-service` | `StatusEnumsSmokeTest` | 状态枚举冒烟 |
| `zzyl-web` | `ActivitiDeploymentTest` | Activiti 部署（集成测试） |
| `zzyl-web` | `DeptServiceTest` | 部门服务（集成测试） |
| `zzyl-web` | `IoTDeviceTest` | IoT 设备（集成测试） |
| `zzyl-web` | `AppMainTest` | 应用启动测试 |
| `zzyl-web` | `UserThreadLocalTest` | 用户线程上下文 |

### 3.2 覆盖评估

**优势**：
- ✅ 安全关键路径有测试（JwtUtil）
- ✅ 金额计算有测试（BillAmountCalc）
- ✅ 工具类覆盖全面

**不足**：
- ⚠️ **Service 层无测试**：`BillServiceImpl`、`OrderServiceImpl`、`NursingTaskServiceImpl` 等核心业务逻辑无单元测试
- ⚠️ **Controller 层无测试**：31 个 Controller 均无测试
- ⚠️ **集成测试依赖环境**：`ActivitiDeploymentTest`、`DeptServiceTest`、`IoTDeviceTest` 需 DB/Redis/阿里云凭证

**建议**：
1. 为 `BillServiceImpl.createMonthBill` / `retreatClearingBill` 添加单元测试（使用 H2 内存数据库）
2. 为 `OrderServiceImpl.cancelOrder` 添加事务回滚测试
3. 为 Controller 添加 MockMvc 接口测试

---

## 四、Controller 规范一致性

### 4.1 审计标准

| 规范 | 要求 |
|---|---|
| 类注解 | `@RestController` + `@RequestMapping` + `@Validated` |
| 参数校验 | `@Valid @RequestBody` |
| 路径参数 | `@PathVariable` |
| 返回类型 | `ResponseResult<T>` / `PageResponse<T>` |
| 日志 | `@Slf4j` |
| 接口文档 | `@Api` + `@ApiOperation` |

### 4.2 新增 Controller 检查

| Controller | 类注解 | 参数校验 | 返回类型 | 日志 | 文档 |
|---|---|---|---|---|---|
| `AiChatController` | ✅ | ✅ `@Valid` | ✅ | ✅ | ✅ |
| `VideoDeviceController` | ✅ | ✅ `@Valid` | ✅ | ✅ | ✅ |
| `DishController` | ✅ | ✅ `@Valid` | ✅ | ✅ | ✅ |
| `MealPackageController` | ✅ | ✅ `@Valid` | ✅ | ✅ | ✅ |
| `DiningOrderController` | ✅ | ✅ `@Valid` | ✅ | ✅ | ✅ |

**结论**：新增模块 Controller 完全符合规范。

---

## 五、总结

| 级别 | 问题 | 文件 | 状态 |
|---|---|---|---|
| — | AiChatServiceImpl 设计良好，无问题 | `AiChatServiceImpl.java` | ✅ |
| — | VideoDeviceServiceImpl 有 IDOR 防护，无问题 | `VideoDeviceServiceImpl.java` | ✅ |
| — | DishServiceImpl 有 IDOR 防护，无问题 | `DishServiceImpl.java` | ✅ |
| — | SQL 注入审计通过（仅 4 处 `${}`，均为服务端枚举控制） | 4 个 Mapper XML | ✅ |
| — | 新增 Controller 规范一致 | 5 个 Controller | ✅ |
| P2 | Service 层核心业务逻辑无单元测试 | `BillServiceImpl` 等 | 待补充 |
| P2 | Controller 层无接口测试 | 31 个 Controller | 待补充 |

---

## 六、四轮审查累计汇总

### 严重级别分布

| 级别 | 数量 | 关键项 |
|---|---|---|
| **P0** | 0 | 无新增 |
| **P1** | 3 | smartBed WebSocket 泄漏、request 重试失效、JWT 密钥待验证 |
| **P2** | 12 | 前端 mock/wx.login、后端重复代码、BigDecimal 弃用、明文密钥、Dashboard 假数据、取消订单事务、测试缺失 |

### 已修复验证（8 项）

- ✅ 退款幂等校验
- ✅ 订单 IDOR 防护
- ✅ 护理任务状态机
- ✅ MiddleChart 图表内存泄漏
- ✅ 管理端权限闭环（permission.ts）
- ✅ PageHelper 分页泄漏
- ✅ 账单取消状态校验
- ✅ 退住清算负数截断保护

### 新增模块质量评估

| 模块 | 代码质量 | 安全性 | 测试 |
|---|---|---|---|
| AI 智能助手 | ⭐⭐⭐⭐⭐ | ⭐⭐⭐⭐⭐ | ⭐⭐⭐ |
| 视频监控 | ⭐⭐⭐⭐⭐ | ⭐⭐⭐⭐⭐ | ⭐⭐⭐ |
| 餐饮管理 | ⭐⭐⭐⭐⭐ | ⭐⭐⭐⭐⭐ | ⭐⭐⭐ |

---

_本轮审查方式：main agent 直接读取代码 + Grep 全量扫描 XML Mapper + 测试文件清单分析。_
