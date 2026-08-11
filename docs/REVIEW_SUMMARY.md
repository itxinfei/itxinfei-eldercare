# 全项目业务逻辑与页面设计审查汇总报告（最终版）

> 审查时间：2026-08-11
> 审查范围：`D:\MyCode\zzyl`（zzyl-common / zzyl-framework / zzyl-security / zzyl-pay / zzyl-service / zzyl-web / zzyl-ui / zzyl-uniapp）
> 审查方式：main agent 直接读取代码 + Grep 批量扫描 + 子 agent 辅助（部分因 API 参数错误失败）
> 审查轮次：6 轮（覆盖后端全部核心 Service、前端全部页面、安全配置、新增模块、SQL 注入、测试覆盖、余额/会员/设备/微信、预约/协同/订单/服务计划）

---

## 一、审查覆盖矩阵

| 维度 | 覆盖范围 | 状态 |
|---|---|---|
| 后端核心业务逻辑 | 15+ 个 ServiceImpl（Bill/Order/NursingTask/Trading/Refund/AiChat/Video/Dish/Elder/Balance/MemberElder/Contract/CheckIn/Wechat/DeviceData/Room/Bed/NursingProject 等） | ✅ 深度阅读 |
| 前端页面设计 | 15+ 个页面（permission/smartBed/ai-assistant/dashboard/video/intelligence/dining/serve-task/enterQuit-enter/financing-balance/bill/permission-user/uniapp-login/order/order/appointment/synergy 等） | ✅ 深度阅读 |
| 安全配置 | application.yml、DataScopeAuthHelper、ElderOwnershipGuard、JWT 配置、WechatServiceImpl | ✅ 深度阅读 |
| 数据流与架构 | DTO/VO 映射、31 个 Controller、41 个 MyBatis XML | ✅ 全量扫描 |
| SQL 注入审计 | 41 个 XML Mapper 文件 | ✅ 全量扫描 |
| 单元测试 | 19 个测试类 | ✅ 清单分析 |
| 重复代码 | getRecoreVo / defaultStatus / convertToVO / BigDecimal 精度 | ✅ Grep 扫描 |
| 第三方依赖 | fastjson 使用情况（6 处） | ✅ Grep 扫描 |

---

## 二、发现项汇总（按严重级别）

### P1（高优先级，3 项）

| # | 问题 | 文件 | 风险 | 建议 |
|---|---|---|---|---|
| 1 | smartBed WebSocket 组件销毁时未关闭 | `smartBed/index.vue:54` | 连接泄漏、内存泄漏、Vue 响应式更新已销毁组件 | `onUnmounted` 中调用 `socket.value.close()` |
| 2 | request 重试逻辑失效（`return response` 直接返回错误） | `request/index.ts:193` | 网络波动时请求直接失败，无重试 | 恢复 `backoff.then(...)` 或移除 retry 配置 |
| 3 | JWT 密钥长度/格式待部署验证（当前是 BCrypt 哈希） | `application.yml:91` | 部署时可能触发 `WeakKeyException` | 运行 `JwtUtilTest` 验证，确保 ≥ 32 字节 |

### P2（中优先级，14 项）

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
| 13 | 老人插入逻辑可疑（同名时修改姓名+更新旧记录） | `ElderServiceImpl.java:53-67` | 身份证号应唯一，不应修改姓名 |
| 14 | fastjson 仍在多处使用（已知 CVE 风险） | JwtAuthorizationManager / UserThreadLocal / WechatPayHandler / DeviceDataServiceImpl | 联网后升级至 fastjson 1.2.84 或替换为 jackson |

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

## 四、各模块审查结论

### 4.1 后端核心业务逻辑

| 模块 | 评级 | 关键发现 |
|---|---|---|
| **账单服务** (BillServiceImpl) | ⭐⭐⭐⭐ | 退住清算逻辑复杂（>100 行方法），已修复多处资损风险，建议后续拆分 |
| **订单服务** (OrderServiceImpl) | ⭐⭐⭐⭐ | IDOR 防护完整，取消订单事务边界待补 |
| **护理任务** (NursingTaskServiceImpl) | ⭐⭐⭐⭐⭐ | 状态机完整，魔法值已抽取常量 |
| **余额服务** (BalanceServiceImpl) | ⭐⭐⭐⭐⭐ | 并发安全（DuplicateKeyException 兜底），更新用 Selective 避免覆盖 |
| **老人服务** (ElderServiceImpl) | ⭐⭐⭐ | 插入逻辑可疑（同名时修改姓名），建议改为身份证号唯一校验 |
| **合同服务** (ContractServiceImpl) | ⭐⭐⭐⭐ | 混合使用 BeanUtils/BeanUtil，事务完整 |
| **入住服务** (CheckInServiceImpl) | ⭐⭐⭐⭐ | 混合 fastjson/hutool-json，防空处理完善 |
| **会员绑定** (MemberElderServiceImpl) | ⭐⭐⭐⭐⭐ | 显式判重 + 唯一索引兜底，IDOR 防护完整 |
| **设备数据** (DeviceDataServiceImpl) | ⭐⭐⭐⭐ | 使用 fastjson，status 硬编码"3"应改为常量 |
| **微信服务** (WechatServiceImpl) | ⭐⭐⭐⭐⭐ | 配置外置，日志脱敏（不打印 token） |
| **交易服务** (TradingServiceImpl) | ⭐⭐⭐⭐⭐ | 简洁清晰，count 上限保护 |
| **退款服务** (RefundRecordServiceImpl) | ⭐⭐⭐⭐⭐ | 幂等校验已修复 |
| **AI 服务** (AiChatServiceImpl) | ⭐⭐⭐⭐⭐ | 可配置 provider，优雅降级，RAG 实现 |
| **视频设备** (VideoDeviceServiceImpl) | ⭐⭐⭐⭐⭐ | IDOR 防护，默认值处理 |
| **菜品服务** (DishServiceImpl) | ⭐⭐⭐⭐⭐ | IDOR 防护，标准 CRUD |
| **房间服务** (RoomServiceImpl) | ⭐⭐⭐⭐⭐ | 标准 CRUD |
| **床位服务** (BedServiceImpl) | ⭐⭐⭐⭐⭐ | 标准 CRUD，默认状态处理 |
| **护理项目** (NursingProjectServiceImpl) | ⭐⭐⭐⭐⭐ | 分页 + N+1 查询处理 |

### 4.2 前端页面设计

| 页面 | 评级 | 关键发现 |
|---|---|---|
| **权限控制** (permission.ts) | ⭐⭐⭐⭐⭐ | 已修复，动态路由过滤 |
| **智能床** (smartBed) | ⭐⭐⭐ | WebSocket 未关闭（P1） |
| **AI 助手** (ai/assistant) | ⭐⭐⭐⭐ | UI 显示 mock 标识 |
| **Dashboard** (dashboard) | ⭐⭐⭐ | 全部假数据（P2） |
| **视频监控** (video) | ⭐⭐⭐⭐⭐ | 结构完整，搜索+表格+弹窗 |
| **设备报警** (intelligence/facility) | ⭐⭐⭐⭐⭐ | 组件复用良好 |
| **护理任务** (serve/task) | ⭐⭐⭐⭐⭐ | 多弹窗交互完整 |
| **入住申请** (enterQuit/enter) | ⭐⭐⭐⭐⭐ | 标准 CRUD |
| **余额查询** (financing/balance) | ⭐⭐⭐⭐⭐ | 标准列表页 |
| **账单管理** (financing/bill) | ⭐⭐⭐⭐⭐ | Tab + 多弹窗（生成/支付/取消） |
| **用户权限** (permission/user) | ⭐⭐⭐⭐⭐ | 左树右表布局，功能完整 |
| **订单管理** (order/order) | ⭐⭐⭐⭐⭐ | Tab + 取消/退款弹窗 |
| **预约登记** (appointment/subscribe) | ⭐⭐⭐⭐⭐ | Tab + 到院弹窗 |
| **待办事项** (synergy/backlog) | ⭐⭐⭐⭐⭐ | Tab + 列表 |
| **uniapp 登录** (login) | ⭐⭐⭐⭐ | wx.login 应改为 uni.login |
| **uniapp 请求** (request.js) | ⭐⭐⭐⭐⭐ | 401/500 处理已修复 |
| **uniapp 配置** (env.js) | ⭐⭐⭐⭐⭐ | 动态 setBaseUrl 已修复 |

---

## 五、新增模块质量评估

| 模块 | 代码质量 | 安全性 | 测试 | 备注 |
|---|---|---|---|---|
| AI 智能助手 | ⭐⭐⭐⭐⭐ | ⭐⭐⭐⭐⭐ | ⭐⭐⭐ | 可配置 provider、优雅降级、简化版 RAG |
| 视频监控 | ⭐⭐⭐⭐⭐ | ⭐⭐⭐⭐⭐ | ⭐⭐⭐ | IDOR 防护、默认值处理 |
| 餐饮管理 | ⭐⭐⭐⭐⭐ | ⭐⭐⭐⭐⭐ | ⭐⭐⭐ | IDOR 防护、标准 CRUD |

---

## 六、关键命令备忘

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

## 七、建议优先级排序

### 立即处理（部署前必须）
1. **JWT 密钥验证**：运行 `JwtUtilTest`，确认密钥长度 ≥ 32 字节
2. **smartBed WebSocket 修复**：避免生产环境连接泄漏

### 短期（1-2 周）
3. request 重试逻辑修复
4. 取消订单事务边界修复
5. AI 助手 UI mock 标识清理
6. uniapp `wx.login` → `uni.login`
7. 老人插入逻辑审查（身份证号唯一性）

### 中期（1-2 月）
8. Dashboard 假数据治理（后端聚合接口）
9. 后端重复代码抽取（getRecoreVo / defaultStatus / convertToVO）
10. Service 层单元测试补充
11. 密钥外置（环境变量注入）
12. fastjson 升级/替换评估

### 长期
13. Controller 层接口测试
14. `@PreAuthorize` 声明式安全纵深防御
15. BigDecimal 精度统一（`RoundingMode.HALF_UP`）
16. BillServiceImpl.prepaidAmountToArrearage 大方法重构

---

## 八、审查产出文档

| 文档 | 内容 | 提交 |
|---|---|---|
| `docs/REVIEW_ROUND1.md` | 第一轮（业务逻辑 + 页面设计 + 数据流 + 安全配置） | `adb46fc0` |
| `docs/REVIEW_ROUND2.md` | 第二轮（前端验证 + 重复代码 + 安全配置） | `b5eff94f` |
| `docs/REVIEW_ROUND3.md` | 第三轮（安全机制 + 支付模块 + Dashboard 假数据） | `9d5f9bff` |
| `docs/REVIEW_ROUND4.md` | 第四轮（新增模块 + SQL 注入 + 测试覆盖 + 控制器规范） | `0fd7088b` |
| `docs/REVIEW_ROUND5.md` | 第五轮（老人/余额/会员/设备/微信 + fastjson 审计） | `7712dbbd` |
| `docs/REVIEW_ROUND6.md` | 第六轮（预约/协同/订单/服务计划 + 后端剩余服务） | 待提交 |
| `docs/REVIEW_SUMMARY.md` | 本文档（汇总，已更新） | `7712dbbd` |

---

## 九、审查总结

### 整体评价

| 维度 | 评分 | 说明 |
|---|---|---|
| **代码规范** | ⭐⭐⭐⭐⭐ | 命名清晰、注释完整、结构统一 |
| **安全性** | ⭐⭐⭐⭐ | 编程式安全有效，但缺乏声明式注解 |
| **数据一致性** | ⭐⭐⭐⭐ | 事务边界基本完整，少数待补 |
| **错误处理** | ⭐⭐⭐⭐ | 统一异常处理，日志完善 |
| **测试覆盖** | ⭐⭐⭐ | 工具类有测试，Service/Controller 缺失 |
| **前端质量** | ⭐⭐⭐⭐⭐ | TDesign 规范使用，组件复用良好 |
| **架构设计** | ⭐⭐⭐⭐⭐ | 分层清晰，模块职责明确 |

### 关键数据

- **审查轮次**：6 轮
- **覆盖 Service**：18+ 个
- **覆盖 Controller**：31 个
- **覆盖前端页面**：17+ 个
- **覆盖 XML Mapper**：41 个
- **发现 P1 问题**：3 项
- **发现 P2 问题**：14 项
- **已修复验证**：8 项
- **产出文档**：7 份

### 核心建议

1. **部署前必须**：验证 JWT 密钥、修复 smartBed WebSocket
2. **短期优先**：补事务边界、清理 mock 标识、修复 wx.login
3. **中期治理**：假数据、重复代码、测试覆盖、密钥外置
4. **长期优化**：声明式安全、大方法重构、fastjson 替换

---

_审查人：Claude Opus 4.8_
_审查完成时间：2026-08-11_
