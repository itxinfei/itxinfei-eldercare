# 第六十轮审查结果（AI智能助手+微信服务+看板统计+知识库服务+前端AI助手/看板/护理任务详情页面深度审计）

> 本轮重点：AI智能助手服务（AiChatServiceImpl 209 行）、微信服务（WechatServiceImpl 118 行）、看板统计服务（DashboardServiceImpl 165 行）、知识库服务（AiKnowledgeServiceImpl 58 行）、前端AI助手对话页（ai/assistant/index.vue）、前端看板首页（dashboard/base/index.vue + constants.ts）、前端护理任务详情页（serve/task/details.vue）。

---

## 一、AI智能助手服务模块审计

### 1.1 AI智能助手服务概览

**文件**：`AiChatServiceImpl.java`（209行）

**核心方法**：
- `chat` - 智能问答入口（mock/dashscope 双模式 + 自动降级）
- `matchKnowledge` - 知识库关键词匹配（标题/内容/关键词任一命中）
- `isHit` - 单条知识命中判断
- `buildMockAnswer` - 组装 mock 回答（内容 + 相关条目引导）
- `callDashScope` - 调用通义千问 OpenAI 兼容接口（简化版 RAG）

### 1.2 设计亮点

- ✅ **双模式架构**：provider=mock/dashscope 灵活切换，mock 模式可离线联调
- ✅ **自动降级**：DashScope 调用失败自动降级为 mock 回答，不阻断业务
- ✅ **简化版 RAG**：dashscope 模式将命中的知识库内容拼入 system 上下文，优先依据知识库回答
- ✅ **兜底回答**：无知识命中时返回引导性兜底回答（建议咨询前台/护理人员 + 示例问题）
- ✅ **启用开关**：`aiConfigProperties.getEnabled()` 控制是否启用，未启用返回明确提示
- ✅ **超时控制**：DashScope 调用设置 30 秒超时
- ✅ **结果上限**：知识匹配最多返回 3 条，避免上下文过长

### 1.3 问题清单

| # | 问题 | 位置 | 风险 | 建议 |
|---|---|---|---|---|
| 1 | **`matchKnowledge` 全表扫描**：每次调用都 `aiKnowledgeMapper.selectAllEnabled()` 全表加载后流式过滤 | `AiChatServiceImpl.java:110` | 知识库条目多时性能问题 | 将关键词匹配下沉到 SQL（如 `WHERE title LIKE %?% OR content LIKE %?%`），或引入全文索引 |
| 2 | **`isHit` 逻辑包含"标题包含问题"误判**：`StrUtil.contains(knowledge.getTitle(), question)` 当标题比问题长时几乎不会命中，但当标题很短（如"入住"）时任何包含"入住"的长问题都会命中 | `AiChatServiceImpl.java:128-131` | 匹配精度下降 | 移除"标题包含问题"分支，仅保留"问题包含标题"分支 |
| 3 | **`buildMockAnswer` 重复拼接内容**：若多条知识命中，仅返回首条内容 + 提示"共匹配 N 条"，用户无法看到其他命中内容 | `AiChatServiceImpl.java:154-161` | 用户体验问题 | 考虑返回前 N 条内容的摘要或合并展示 |
| 4 | **`callDashScope` 返回内容未清洗**：`choices[0].message.content` 可能包含模型输出的前缀/后缀（如"根据知识库..."） | `AiChatServiceImpl.java:202` | 回答冗余 | 清洗模型输出，去除重复引用 |

---

## 二、微信服务模块审计

### 2.1 微信服务概览

**文件**：`WechatServiceImpl.java`（118行）

**核心方法**：
- `getOpenid` - 根据登录凭证 code 获取 openid + session_key
- `getToken` - 获取服务端调用凭证 access_token
- `getPhone` - 根据手机号凭证 code 获取手机号

### 2.2 设计亮点

- ✅ **禁止打印敏感响应**：jscode2session/access_token/手机号响应均不打印原始内容，仅记录错误
- ✅ **错误码防御**：`getInt("errcode")` 非空/非 0 时抛业务异常
- ✅ **日志脱敏**：仅记录 errmsg，不记录 openid/session_key/手机号

### 2.3 问题清单

| # | 问题 | 位置 | 风险 | 建议 |
|---|---|---|---|---|
| 5 | **`HttpUtil.get/post` 未配置超时**：使用 Hutool 默认超时（无超时），微信接口异常时线程阻塞 | `WechatServiceImpl.java:46,63,92` | 线程池耗尽、服务假死 | 配置超时：`HttpUtil.get(url, params, 5000)`、`HttpUtil.post(url, body, 5000)` |
| 6 | **`getOpenid` 返回完整 JSONObject**：包含 `session_key`（敏感凭证），调用方若日志打印则泄露 | `WeChatServiceImpl.java:53` | session_key 泄露风险 | 仅返回 openid 字符串，不返回完整 JSON |
| 7 | **`getOpenid` 错误码判断不完整**：`getInt("errcode") != null` 仅记录 warn，未抛异常（微信正常响应 errcode 字段不存在） | `WeChatServiceImpl.java:49-51` | 无法区分正常/异常响应 | 改为 `getInt("errcode") != null && getInt("errcode") != 0` 时抛异常 |
| 8 | **`getToken` 双重解析 JSON**：`JSONUtil.parseObj(result)` 解析两次（第 65 行和 70 行） | `WeChatServiceImpl.java:65-70` | 性能浪费 | 复用第一次解析结果 |

---

## 三、看板统计服务模块审计

### 3.1 看板统计服务概览

**文件**：`DashboardServiceImpl.java`（165行）

**核心方法**：
- `statistics` - 聚合今日/本周/本月三个时间窗的收益/入退/服务数据
- `buildIncomeData` / `buildEarningData` / `buildServeData` - 组装各类数据
- `fillPoints` - 按点位下标填充定长数组（缺失点位补 0）

### 3.2 设计亮点

- ✅ **三时间窗设计**：今日（24 小时点位）/本周（7 天点位）/本月（当月天数点位）
- ✅ **时间计算精确**：使用 `TemporalAdjusters.previousOrSame(MONDAY)` 计算周一、`withDayOfMonth(1)` 计算月初
- ✅ **fillPoints 定长填充**：缺失点位自动补 0，保证前端图表数据长度一致
- ✅ **LinkedHashMap 保序**：结果字段顺序固定，前端解析友好
- ✅ **null 防御**：`rows == null` 返回全零数组

### 3.3 问题清单

| # | 问题 | 位置 | 风险 | 建议 |
|---|---|---|---|---|
| 9 | **每次请求执行 9 次 DB 查询**：income（6 次）+ earning（6 次）+ serve（3 次）= 15 次查询（实际：income today/week/month 各 2 次、earning 同、serve 各 1 次，共 9 次） | `DashboardServiceImpl.java:50-81` | 性能问题 | 引入 Redis 缓存（TTL=1 分钟），或合并为单次聚合查询 |
| 10 | **`fillPoints` hour/day 解析可能越界**：若 DB 返回 hour>23 或 day>当月天数，`idx >= 0 && idx < points` 会跳过，但无日志告警 | `DashboardServiceImpl.java:155` | 数据静默丢失 | 越界时打印 warn 日志便于排查 |
| 11 | **月窗上界使用 `nextMonthStart`**：`selectIncomeByDay(monthStart, nextMonthStart)` 不含当月最后一天 24 点，语义正确但需注意 Mapper 是否使用 `<` 而非 `<=` | `DashboardServiceImpl.java:56-59` | 数据不一致 | 确认 Mapper SQL 使用 `< nextMonthStart` |

---

## 四、知识库服务模块审计

### 4.1 知识库服务概览

**文件**：`AiKnowledgeServiceImpl.java`（58行）

**核心方法**：
- `page` - 分页查询
- `insert` - 新增知识
- `update` - 更新知识（路径参数 id 覆盖请求体 id）
- `delete` - 删除知识
- `detail` - 查询详情

### 4.2 设计亮点

- ✅ **update 路径参数覆盖**：以路径参数 `id` 为准覆盖请求体 `id`，防止越权修改他人条目
- ✅ **status 默认值**：`DefaultValueUtil.defaultStatus` 处理空值

### 4.3 问题清单

| # | 问题 | 位置 | 风险 | 建议 |
|---|---|---|---|---|
| 12 | **`delete` 无 IDOR 防护**：任意登录用户可删除任意知识条目 | `AiKnowledgeServiceImpl.java:49-51` | 越权删除（低风险，公共数据） | 确认是否为管理员专属接口，否则添加操作日志 |
| 13 | **`detail` 可能返回 null NPE**：`aiKnowledgeMapper.selectById(id)` 返回 null 时，`BeanUtil.toBean(null, ...)` 可能 NPE | `AiKnowledgeServiceImpl.java:54-57` | 查询详情时 500 | 添加 null 判断，抛业务异常 |

---

## 五、前端AI助手对话页审计

### 5.1 AI助手对话页概览

**文件**：`src/pages/ai/assistant/index.vue`（273行）

### 5.2 设计亮点

- ✅ **对话区域自动滚动到底部**：`scrollToBottom` 使用 `nextTick` 确保 DOM 更新后滚动
- ✅ **快速提问 tips**：提供 4 个常用问题快捷入口
- ✅ **来源标识**：展示回答来源（大模型/机构知识库）
- ✅ **空值防御**：`data.answer || '抱歉，暂时无法...'` 兜底
- ✅ **loading 状态**：发送按钮 loading 状态 + 输入拦截

### 5.3 问题清单

| # | 问题 | 位置 | 风险 | 建议 |
|---|---|---|---|---|
| 14 | **`messages` 使用 `index` 作为 key**：`:key="index"` 在消息列表增删时 key 不稳定 | `ai/assistant/index.vue:29` | 动画/渲染异常 | 使用唯一 id（如 `item.id` 或基于时间戳） |
| 15 | **未限制发送频率（连点）**：`loading.value` 仅拦截发送中状态，但用户可在收到回复前快速点击多次发送按钮（每次点击都触发，因为 `loading` 在异步请求开始后才设为 true） | `ai/assistant/index.vue:87-113` | 重复发送 | 在 `handleSend` 开头立即 `loading.value = true` 或使用防抖 |
| 16 | **错误处理仅 MessagePlugin**：catch 仅展示错误提示，未将错误信息添加到对话流中 | `ai/assistant/index.vue:107-108` | 用户无法感知具体错误 | 添加一条助手消息显示错误详情 |
| 17 | **`sourceText` 初始值硬编码**：`ref('机构知识库（mock）')` 未从后端获取当前模式 | `ai/assistant/index.vue:75` | 模式切换后显示不一致 | 首次调用后根据返回 source 更新 |

---

## 六、前端看板首页审计

### 6.1 看板首页概览

**文件**：`src/pages/dashboard/base/index.vue`（61行）+ `constants.ts`（970行）

### 6.2 设计亮点

- ✅ **组件化拆分**：TopPanel + MiddleChart + RankList + OutputOverview 四个子组件
- ✅ **角色标签拼接**：`roleLabels.join(',')` 展示用户角色

### 6.3 问题清单

| # | 问题 | 位置 | 风险 | 建议 |
|---|---|---|---|---|
| 18 | **`roleLabels.forEach` 未做空值判断**：若 `baseData.roleLabels` 为 undefined，`forEach` 抛 NPE | `dashboard/base/index.vue:34` | 首页崩溃 | 使用 `baseData.value.roleLabels?.forEach` 或 `(baseData.value.roleLabels || [])` |
| 19 | **`constants.ts` 硬编码模拟数据**：OLDMAN_NUM_A/B/C、TODAY_NUM_A/B/C 等均为硬编码模拟数据，未从后端获取 | `dashboard/base/constants.ts:17-414` | 数据不真实 | 确认是否已对接 `DashboardServiceImpl.statistics()` 接口，若已对接则删除模拟数据 |
| 20 | **`constants.ts` 手机号明文**：`SUBSCRIBE_DATA` 中预约总览包含明文手机号 | `dashboard/base/constants.ts:486-887` | 敏感信息泄露（模拟数据） | 模拟数据中手机号脱敏（如 170****9244） |

---

## 七、前端护理任务详情页审计

### 7.1 护理任务详情页概览

**文件**：`src/pages/serve/task/details.vue`（79行）

### 7.2 设计亮点

- ✅ **组件化拆分**：BaseInfo + ServeProject + ExcuteAccord + CancelAccord 四个子组件
- ✅ **条件渲染**：执行记录仅在 `status === 2` 时展示，取消记录仅在 `cancelReason` 存在时展示
- ✅ **返回路径明确**：`/serve/arrange`

### 7.3 问题清单

| # | 问题 | 位置 | 风险 | 建议 |
|---|---|---|---|---|
| 21 | **`route.query.id as string` 类型断言不安全**：若 `query.id` 为 undefined 或 string[]，运行时报错 | `serve/task/details.vue:58` | 页面崩溃 | 添加空值判断与类型校验，或使用 `String(route.query.id)` |
| 22 | **未处理接口调用失败**：`getBaseData` 仅判断 `res.code === 200`，失败时无提示 | `serve/task/details.vue:63-68` | 用户看到空白页 | 添加 else 分支提示加载失败 |

---

## 八、总结

### 8.1 发现项汇总

| 级别 | 问题数 | 关键风险 |
|---|---|---|
| ⚠️ P2 | 22 项 | NPE、性能问题、敏感信息泄露、越权、前端异常 |

### 8.2 本轮重点发现

**严重程度最高（建议 1 周内修复）**：
1. **`HttpUtil` 未配置超时**（#5）：微信接口异常时线程阻塞，服务假死
2. **`getOpenid` 返回完整 JSONObject**（#6）：session_key 泄露风险
3. **`roleLabels.forEach` 未做空值判断**（#18）：首页崩溃
4. **`detail` 可能返回 null NPE**（#13）：查询详情时 500
5. **`route.query.id` 类型断言不安全**（#21）：页面崩溃

**中等优先级（1-2 周）**：
- `matchKnowledge` 全表扫描（#1）
- 看板统计每次请求 9 次 DB 查询（#9）
- `isHit` 误判问题（#2）
- `getOpenid` 错误码判断不完整（#7）
- `messages` 使用 index 作为 key（#14）
- 未限制发送频率（#15）

**低优先级（1 个月）**：
- `buildMockAnswer` 重复拼接内容（#3）
- `callDashScope` 返回内容未清洗（#4）
- `getToken` 双重解析 JSON（#8）
- `fillPoints` 越界无日志（#10）
- 月窗上界语义确认（#11）
- `delete` 无 IDOR 防护（#12）
- 错误处理仅 MessagePlugin（#16）
- `sourceText` 初始值硬编码（#17）
- `constants.ts` 硬编码模拟数据（#19）
- 模拟数据手机号明文（#20）
- 未处理接口调用失败（#22）

### 8.3 AI智能助手检查清单

| 测试项 | 结果 | 说明 |
|---|---|---|
| **双模式切换** | ✅ 通过 | mock/dashscope 灵活切换 |
| **自动降级** | ✅ 通过 | DashScope 失败自动降级 mock |
| **超时控制** | ✅ 通过 | 30 秒超时 |
| **兜底回答** | ✅ 通过 | 无知识命中返回引导性回答 |
| **知识匹配性能** | ⚠️ 部分 | 全表扫描，建议引入全文索引 |
| **匹配精度** | ⚠️ 部分 | "标题包含问题" 分支存在误判 |

### 8.4 微信服务检查清单

| 测试项 | 结果 | 说明 |
|---|---|---|
| **敏感信息日志** | ✅ 通过 | 禁止打印 session_key/access_token/手机号 |
| **错误码防御** | ⚠️ 部分 | getOpenid 未抛异常 |
| **超时配置** | ❌ 失败 | HttpUtil 未配置超时 |
| **返回值脱敏** | ❌ 失败 | getOpenid 返回完整 JSON 含 session_key |

### 8.5 看板统计检查清单

| 测试项 | 结果 | 说明 |
|---|---|---|
| **三时间窗** | ✅ 通过 | 今日/本周/本月 |
| **时间计算** | ✅ 通过 | TemporalAdjusters 计算周一/月初 |
| **定长填充** | ✅ 通过 | fillPoints 缺失点位补 0 |
| **性能** | ⚠️ 部分 | 每次请求 9 次 DB 查询，建议缓存 |

---

## 九、优化建议

### 9.1 立即（部署前必须）

- [ ] **配置 HttpUtil 超时**：`HttpUtil.get/post` 添加 5000ms 超时
- [ ] **getOpenid 仅返回 openid**：不返回完整 JSON，避免 session_key 泄露
- [ ] **修复 `roleLabels.forEach` NPE**：添加 `?.` 或 `|| []`
- [ ] **修复 `detail` null NPE**：添加 null 判断
- [ ] **修复 `route.query.id` 类型断言**：添加空值判断与类型校验

### 9.2 短期（1-2 周）

- [ ] **知识库匹配下沉 SQL**：将 `matchKnowledge` 改为 SQL LIKE 或全文索引
- [ ] **看板统计数据缓存**：引入 Redis 缓存（TTL=1 分钟）
- [ ] **移除 `isHit` "标题包含问题" 分支**：提高匹配精度
- [ ] **修复 `getOpenid` 错误码判断**：errcode != 0 时抛异常
- [ ] **messages 使用唯一 key**：使用时间戳或递增 id
- [ ] **限制发送频率**：`handleSend` 开头立即 `loading.value = true`

### 9.3 中期（1-2 月）

- [ ] **优化 `buildMockAnswer`**：返回多条命中内容摘要
- [ ] **清洗 DashScope 返回内容**：去除冗余前缀
- [ ] **复用 `getToken` JSON 解析结果**：避免双重解析
- [ ] **fillPoints 越界日志**：越界时打印 warn 日志
- [ ] **确认月窗上界语义**：确保 Mapper SQL 使用 `< nextMonthStart`
- [ ] **添加 `delete` IDOR 防护/操作日志**
- [ ] **错误处理添加到对话流**：显示错误详情
- [ ] **sourceText 动态更新**：根据后端返回 source 更新

### 9.4 长期（2-3 月）

- [ ] **引入全文检索引擎**：如 Elasticsearch 提升知识库匹配性能
- [ ] **看板统计预计算**：定时任务预聚合数据，减少实时查询
- [ ] **清理 `constants.ts` 模拟数据**：删除硬编码数据
- [ ] **模拟数据手机号脱敏**：170****9244 格式
- [ ] **AI 助手单元测试**：覆盖 mock/dashscope/降级各分支
- [ ] **微信服务集成测试**：模拟微信接口超时/异常

---

_本轮审查方式：AI智能助手服务全量审计（AiChatServiceImpl 209 行）、微信服务全量审计（WechatServiceImpl 118 行）、看板统计服务全量审计（DashboardServiceImpl 165 行）、知识库服务全量审计（AiKnowledgeServiceImpl 58 行）、前端AI助手对话页审计（ai/assistant/index.vue 273 行）、前端看板首页审计（dashboard/base/index.vue + constants.ts 970 行）、前端护理任务详情页审计（serve/task/details.vue 79 行）。_
