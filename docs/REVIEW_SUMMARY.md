# 全项目业务逻辑与页面设计审查汇总报告

> 审查时间：2026-08-11
> 审查范围：`D:\MyCode\zzyl`（zzyl-common / zzyl-framework / zzyl-security / zzyl-pay / zzyl-service / zzyl-web / zzyl-ui / zzyl-uniapp）
> 审查方式：main agent 直接读取代码 + Grep 批量扫描 + 子 agent 辅助（部分因 API 参数错误失败）
> 审查轮次：4 轮（覆盖后端核心 Service、前端页面、安全配置、新增模块、SQL 注入、测试覆盖）

---

## 一、审查覆盖矩阵

| 维度 | 覆盖范围 | 状态 |
|---|---|---|
| 后端核心业务逻辑 | BillServiceImpl、OrderServiceImpl、NursingTaskServiceImpl、TradingServiceImpl、RefundRecordServiceImpl、AiChatServiceImpl、VideoDeviceServiceImpl、DishServiceImpl | ✅ 深度阅读 |
| 前端页面设计 | permission.ts、smartBed、ai/assistant、dashboard、video、intelligence、dining、uniapp login/env/request | ✅ 深度阅读 |
| 安全配置 | application.yml、DataScopeAuthHelper、ElderOwnershipGuard、JWT 配置 | ✅ 深度阅读 |
| 数据流与架构 | DTO/VO 映射、Controller 规范、MyBatis XML | ✅ 全量扫描 |
| SQL 注入审计 | 41 个 XML Mapper 文件 | ✅ 全量扫描 |
| 单元测试 | 19 个测试类 | ✅ 清单分析 |
| 重复代码 | getRecoreVo / defaultStatus / convertToVO / BigDecimal 精度 | ✅ Grep 扫描 |

---

## 二、发现项汇总（按严重级别）

### P1（高优先级，3 项）

| # | 问题 | 文件 | 风险 | 建议 |
|---|---|---|---|---|
| 1 | smartBed WebSocket 组件销毁时未关闭 | `smartBed/index.vue:54` | 连接泄漏、内存泄漏、Vue 响应式更新已销毁组件 | `onUnmounted` 中调用 `socket.value.close()` |
| 2 | request 重试逻辑失效（`return response` 直接返回错误） | `request/index.ts:193` | 网络波动时请求直接失败，无重试 | 恢复 `backoff.then(...)` 或移除 retry 配置 |
| 3 | JWT 密钥长度/格式待部署验证（当前是 BCrypt 哈希） | `application.yml:91` | 部署时可能触发 `WeakKeyException` | 运行 `JwtUtilTest` 验证，确保 ≥ 32 字节 |

### P2（中优先级，12 项）

| # | 问题 | 文件 | 建议 |
|---|---|---|---|
| 1 | AI 助手 UI 仍显示"mock"模式 | `ai/assistant/index.vue:75` | 动态显示实际来源或移除 mock 标识 |
| 2 | uniapp `wx.login` 应改为 `uni.login` | `login/index.vue:75` | 改为 `uni.login({ provider: 'weixin', ... })` |
| 3 | `getRecoreVo` 重复 2 处 | RetreatServiceImpl / LeaveServiceImpl | 抽取 `RecoreVoFactory.create()` |
| 4 | `defaultStatus` 重复 2 处 | VideoDeviceServiceImpl / AiKnowledgeServiceImpl | 抽取 `StatusDefaultUtil.defaultStatus()` |
| 5 | `convertToVO` 重复 3+ 处 | Visit / RoomType / Reservation | 使用 `BeanUtil.toBean` + 统一 `VoConverter` |
| 6 | `BigDecimal.ROUND_HALF_UP` 已弃用 | BillServiceImpl / WechatCommonPayHandler | 改为 `RoundingMode.HALF_UP` |
| 7 | `application.yml` 明文密钥（OSS/微信/阿里云） | `application.yml:91-106` | 环境变量注入 + 密钥轮换 |
| 8 | Dashboard 首页全部假数据（643 老人、812 床位写死） | `constants.ts:17-60` | 后端新增聚合接口或标注"演示数据" |
| 9 | 取消订单未加 `@Transactional` | `OrderServiceImpl.java:161` | 补事务 + 外部调用补偿机制 |
| 10 | Service 层核心业务逻辑无单元测试 | BillServiceImpl 等 | 添加 H2 内存数据库测试 |
| 11 | Controller 层无接口测试 | 31 个 Controller | 添加 MockMvc 测试 |
| 12 | `transformRequestHook` 中 500 返回 data 而非抛错 | `request/index.ts:48` | 改为抛错或统一错误结构 |

### 架构级观察（非缺陷，2 项）

| # | 观察 | 说明 |
|---|---|---|
| 1 | 无 `@PreAuthorize` 注解 | 采用编程式安全（DataScopeAuthHelper + ElderOwnershipGuard），功能等效但分散 |
| 2 | DataScope `${}` 注入风险低 | 服务端枚举控制，非用户输入，已做 `<if>` 包裹 |

---

## 三、已修复验证（8 项）

以下问题已在 `457a4244`（全项目审查修复批）中修复，代码可验证：

| # | 修复项 | 文件 |
|---|---|---|
| 1 | 退款幂等校验（`findRefundRecordByProductOrderNoAndSending`） | RefundRecordServiceImpl |
| 2 | 订单 IDOR 防护（`assertOwnedByCurrentMember`） | OrderServiceImpl |
| 3 | 护理任务状态机校验（cancelTask/rescheduleTask/executeTask） | NursingTaskServiceImpl |
| 4 | MiddleChart 图表内存泄漏（`monitorChart?.dispose()`） | MiddleChart.vue |
| 5 | 管理端权限闭环（`permission.ts` 去除 `roles=['all']`） | permission.ts |
| 6 | PageHelper 分页泄漏（`startPage` 移到查询前） | BillServiceImpl |
| 7 | 账单取消状态校验（仅 UN_PAY 可取消） | BillServiceImpl |
| 8 | 退住清算负数截断保护（`refundAmount` / `subtract` 负数归零） | BillServiceImpl |

---

## 四、新增模块质量评估

| 模块 | 代码质量 | 安全性 | 测试 | 备注 |
|---|---|---|---|---|
| AI 智能助手 | ⭐⭐⭐⭐⭐ | ⭐⭐⭐⭐⭐ | ⭐⭐⭐ | 可配置 provider、优雅降级、简化版 RAG |
| 视频监控 | ⭐⭐⭐⭐⭐ | ⭐⭐⭐⭐⭐ | ⭐⭐⭐ | IDOR 防护、默认值处理 |
| 餐饮管理 | ⭐⭐⭐⭐⭐ | ⭐⭐⭐⭐⭐ | ⭐⭐⭐ | IDOR 防护、标准 CRUD |

---

## 五、关键命令备忘

```bash
# 全量编译
export JAVA_HOME="/d/Program Files/Java/jdk-17.0.19"
mvn -o -s "D:/devops/apache-maven-3.9.1/conf/settings.xml" \
  -pl zzyl-common,zzyl-framework,zzyl-security,zzyl-pay,zzyl-service,zzyl-web \
  clean install -DskipTests

# 单测（纯逻辑）
mvn -o -s "D:/devops/apache-maven-3.9.1/conf/settings.xml" \
  -pl zzyl-common,zzyl-service test -DskipTests=false

# 前端类型检查
cd zzyl-ui/project-zhyl-admin-vue3-java && npx vue-tsc --noEmit
```

---

## 六、建议优先级排序

### 立即处理（部署前必须）
1. **JWT 密钥验证**：运行 `JwtUtilTest`，确认密钥长度 ≥ 32 字节
2. **smartBed WebSocket 修复**：避免生产环境连接泄漏

### 短期（1-2 周）
3. request 重试逻辑修复
4. 取消订单事务边界修复
5. AI 助手 UI mock 标识清理
6. uniapp `wx.login` → `uni.login`

### 中期（1-2 月）
7. Dashboard 假数据治理（后端聚合接口）
8. 后端重复代码抽取（getRecoreVo / defaultStatus / convertToVO）
9. Service 层单元测试补充
10. 密钥外置（环境变量注入）

### 长期
11. Controller 层接口测试
12. `@PreAuthorize` 声明式安全纵深防御
13. BigDecimal 精度统一（`RoundingMode.HALF_UP`）

---

_审查产出文档：_
- _`docs/REVIEW_ROUND1.md` — 第一轮（业务逻辑 + 页面设计 + 数据流 + 安全配置）_
- _`docs/REVIEW_ROUND2.md` — 第二轮（前端验证 + 重复代码 + 安全配置）_
- _`docs/REVIEW_ROUND3.md` — 第三轮（安全机制 + 支付模块 + Dashboard 假数据）_
- _`docs/REVIEW_ROUND4.md` — 第四轮（新增模块 + SQL 注入 + 测试覆盖 + 控制器规范）_
- _`docs/REVIEW_SUMMARY.md` — 本文档（汇总）_
