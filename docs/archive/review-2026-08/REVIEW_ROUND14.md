# 第十四轮审查结果（数据库设计与索引优化 + API 文档规范 + 配置管理策略 + 缓存失效模式 + 前端数据字典）

> 本轮重点：数据库表结构与索引规范、SQL 注入风险复核、Swagger API 文档完整性、配置环境变量注入、Redis 缓存失效策略、前端常量与数据字典管理。

---

## 一、数据库设计规范（✅ 良好）

### 1.1 表设计清单

| 表名 | 文件 | 用途 | 评分 |
|---|---|---|---|
| **video_device** | `video_device.sql` | 视频监控设备 | ⭐⭐⭐⭐⭐ |
| **dish** | `dining.sql` | 菜品档案 | ⭐⭐⭐⭐ |
| **meal_package** | `dining.sql` | 餐饮套餐 | ⭐⭐⭐ |
| **dining_order** | `dining.sql` | 点餐记录 | ⭐⭐⭐⭐ |
| **ai_knowledge** | `ai_knowledge.sql` | AI 知识库 | ⭐⭐⭐⭐⭐ |
| **balance** | `balance_elder_id_unique_index.sql` | 余额表 | ⭐⭐⭐⭐⭐ |

### 1.2 良好实践

**video_device.sql（规范设计）**
```sql
CREATE TABLE IF NOT EXISTS `video_device` (
    `id`            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    `device_name`   VARCHAR(100) NOT NULL COMMENT '设备名称',
    `location`      VARCHAR(100) DEFAULT NULL COMMENT '安装位置',
    `platform`      VARCHAR(20)  DEFAULT 'none' COMMENT '视频平台类型：none/rtsp/hls/ezviz',
    `stream_url`    VARCHAR(500) DEFAULT NULL COMMENT '播放地址',
    `online_status` TINYINT      NOT NULL DEFAULT 0 COMMENT '在线状态：0 离线，1 在线',
    `status`        TINYINT      NOT NULL DEFAULT 1 COMMENT '启用状态：0 停用，1 启用',
    `create_time`   DATETIME     DEFAULT NULL COMMENT '创建时间',
    `update_time`   DATETIME     DEFAULT NULL COMMENT '更新时间',
    `create_by`     BIGINT       DEFAULT NULL COMMENT '创建人',
    `update_by`     BIGINT       DEFAULT NULL COMMENT '更新人',
    `remark`        VARCHAR(500) DEFAULT NULL COMMENT '备注',
    PRIMARY KEY (`id`),
    KEY `idx_platform` (`platform`),
    KEY `idx_status` (`status`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '视频监控设备台账';
```

**设计亮点**：
- ✅ `IF NOT EXISTS` 幂等
- ✅ 所有字段都有 COMMENT
- ✅ 默认值合理
- ✅ 索引命名规范
- ✅ 预设数据使用 `WHERE NOT EXISTS`

### 1.3 发现的问题

**问题 1：meal_package 使用 VARCHAR 存储 dish_ids（P2）**

```sql
`dish_ids` VARCHAR(500) DEFAULT NULL COMMENT '包含菜品ID，多个以英文逗号分隔'
```

**风险**：
- 违反第一范式（1NF），字段应原子性
- 无法建立外键约束
- 查询效率低（无法使用索引）
- 数据完整性无法保证

**修复建议**：拆分为关联表

```sql
-- 套餐菜品关联表
CREATE TABLE IF NOT EXISTS `meal_package_dish` (
    `id`          BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    `package_id`  BIGINT NOT NULL COMMENT '套餐ID',
    `dish_id`     BIGINT NOT NULL COMMENT '菜品ID',
    `quantity`    INT    NOT NULL DEFAULT 1 COMMENT '数量',
    PRIMARY KEY (`id`),
    KEY `idx_package_id` (`package_id`),
    KEY `idx_dish_id` (`dish_id`),
    UNIQUE KEY `uk_package_dish` (`package_id`, `dish_id`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT '套餐菜品关联';
```

**问题 2：dining_order 冗余存储 elder_name（P2）**

```sql
`elder_name` VARCHAR(50) NOT NULL COMMENT '老人姓名'
```

**风险**：
- 老人改名后，历史订单姓名不一致
- 数据冗余

**修复建议**：查询时关联 elder 表获取姓名

---

## 二、SQL 注入风险复核（✅ 低风险）

### 2.1 ${} 使用情况

**搜索结果**：仅 2 处使用 `${}`

| 文件 | 行号 | 用途 | 风险 |
|---|---|---|---|
| `LeaveMapper.xml` | 64 | `${params.dataScope}` | 低（DataScope 枚举控制） |
| `RetreatMapper.xml` | 100 | `and ${params.dataScope}` | 低（DataScope 枚举控制） |

### 2.2 评估

- ✅ 仅用于 DataScope 数据权限过滤
- ✅ 值来自服务端枚举，非用户输入
- ✅ 已做 `<if>` 包裹

---

## 三、Swagger API 文档（✅ 良好）

### 3.1 文档覆盖统计

| Controller | @Api | @ApiOperation | @Valid | 评分 |
|---|---|---|---|---|
| **AiChatController** | ✅ | ✅ | ✅ | ⭐⭐⭐⭐⭐ |
| **BillController** | ✅ | ✅ | ✅ | ⭐⭐⭐⭐⭐ |
| **OrderController** | ✅ | ✅ | ✅ | ⭐⭐⭐⭐⭐ |
| **CheckInController** | ✅ | ✅ | 部分 | ⭐⭐⭐⭐ |
| **CommonController** | ✅ | ✅ | ✅ | ⭐⭐⭐⭐⭐ |

### 3.2 AiChatController 文档示例

```java
@Api(tags = "AI 智能助手")
@RestController
@Validated
@RequestMapping("/ai")
public class AiChatController {

    @ApiOperation(value = "智能对话")
    @PostMapping("/chat")
    public ResponseResult<AiChatVo> chat(@Valid @RequestBody AiChatDto aiChatDto) {
        return ResponseResult.success(aiChatService.chat(aiChatDto));
    }
}
```

**文档亮点**：
- ✅ `@Api(tags)` 分组清晰
- ✅ `@ApiOperation` 描述完整
- ✅ `@Valid` 触发参数校验
- ✅ 类注释说明 mock/dashscope 切换逻辑

### 3.3 配置

**文件**：`application-example.yml:78-81`

```yaml
knife4j:
  enable: true
zzyl:
  swagger:
    swagger-path: com.zzyl.controller
    title: 智慧养老服务
```

---

## 四、配置管理策略（✅ 优秀）

### 4.1 环境变量注入

**文件**：`application-example.yml`

| 配置项 | 环境变量 | 默认值 | 评分 |
|---|---|---|---|
| **数据库密码** | `${MYSQL_PASSWORD:}` | 空 | ⭐⭐⭐⭐⭐ |
| **Redis 密码** | `${REDIS_PASSWORD:}` | 空 | ⭐⭐⭐⭐⭐ |
| **JWT 密钥** | `${JWT_SECRET_KEY:}` | 空 | ⭐⭐⭐⭐⭐ |
| **OSS 密钥** | `${ALIYUN_OSS_AK:}` / `${ALIYUN_OSS_SK:}` | 空 | ⭐⭐⭐⭐⭐ |
| **微信密钥** | `${WECHAT_APP_ID:}` / `${WECHAT_APP_SECRET:}` | 空 | ⭐⭐⭐⭐⭐ |
| **AI 配置** | `${AI_PROVIDER:mock}` / `${AI_API_KEY:}` | mock/空 | ⭐⭐⭐⭐⭐ |

### 4.2 .gitignore 保护

**文件**：`.gitignore`

```
zzyl-web/src/main/resources/application.yml
```

- ✅ `application.yml` 已被 `.gitignore` 排除
- ✅ 仅 `application-example.yml` 入库作为模板
- ✅ README 明确说明禁止提交真实密钥

### 4.3 AI 配置设计

```yaml
ai:
  enabled: ${AI_ENABLED:true}
  provider: ${AI_PROVIDER:mock}
  apiKey: ${AI_API_KEY:}
  baseUrl: ${AI_BASE_URL:https://dashscope.aliyuncs.com/compatible-mode/v1}
  model: ${AI_MODEL:qwen-turbo}
  maxTokens: 512
  temperature: 0.7
```

**设计亮点**：
- ✅ 默认 mock 模式，无需凭证即可运行
- ✅ 配置 dashscope api-key 后自动切换真实大模型
- ✅ 模型、token 数、温度均可配置

---

## 五、Redis 缓存失效策略（✅ 良好）

### 5.1 缓存使用场景

| 场景 | Key 模式 | 数据结构 | 过期策略 | 评分 |
|---|---|---|---|---|
| **设备最新数据** | `deviceLastData` | Hash | 无（常驻） | ⭐⭐⭐ |
| **告警静默期** | `silent:{ruleId}:{deviceId}` | String | 动态（分钟） | ⭐⭐⭐⭐⭐ |
| **告警聚合计数** | `aggCount:{ruleId}:{deviceId}` | String | 动态（分钟） | ⭐⭐⭐⭐⭐ |
| **用户会话** | `user:token:{username}` | String | 登录时设置 | ⭐⭐⭐⭐ |

### 5.2 告警静默机制（✅ 优秀）

**文件**：`AmqpClient.java:350-355`

```java
// 静默期：同一设备同一规则在 N 分钟内不重复告警
redisTemplate.opsForValue().set(
    silentCacheKey,
    value.getValue() + "",
    alertRule.getDataAggregationPeriod() * alertRule.getDuration(),
    TimeUnit.MINUTES
);
```

**设计亮点**：
- ✅ 动态过期时间（聚合周期 × 持续时间）
- ✅ 防止告警风暴
- ✅ Key 包含 ruleId + deviceId，精确控制

### 5.3 潜在问题

**问题**：设备数据 Hash 无过期时间

```java
redisTemplate.opsForHash().put(
    Constants.DEVICE_LASTDATA_CACHE_KEY,
    c.getIotId(),
    JSONUtil.toJsonStr(list)
);
```

**风险**：
- 长期占用内存
- 设备下线后数据不清理

**修复建议**：定期清理或设置 Hash 级别 TTL

---

## 六、前端数据字典（✅ 良好）

### 6.1 常量定义

**文件**：`src/constants/index.ts`

```typescript
// 合同状态枚举
export const CONTRACT_STATUS = {
  FAIL: 0,
  AUDIT_PENDING: 1,
  EXEC_PENDING: 2,
  EXECUTING: 3,
  FINISH: 4
}

export const CONTRACT_STATUS_OPTIONS = [
  { value: CONTRACT_STATUS.FAIL, label: '审核失败' },
  { value: CONTRACT_STATUS.AUDIT_PENDING, label: '待审核' },
  { value: CONTRACT_STATUS.EXEC_PENDING, label: '待履行' },
  { value: CONTRACT_STATUS.EXECUTING, label: '审核成功' },
  { value: CONTRACT_STATUS.FINISH, label: '已完成' }
]
```

### 6.2 数据字典清单

**文件**：`src/utils/commonData.ts`

| 字典 | 用途 | 条目数 |
|---|---|---|
| `statusData` | 启用/禁用 | 2 |
| `subscribeTabData` | 预约类型 | 3 |
| `contractStatus` | 合同状态 | 4 |
| `orderStatusData` | 订单状态 | 7 |
| `billTabData` | 账单状态 | 4 |
| `sexData` | 性别 | 2 |
| `relationData` | 关系 | 6 |
| `cancelCauseData` | 取消原因 | 6 |
| `quitCauseData` | 退住原因 | 7 |

### 6.3 评估

- ✅ 常量集中管理
- ✅ 命名清晰
- ⚠️ 部分字典使用 `as any[]` 类型断言（可优化）
- ⚠️ 部分字典结构不一致（id/value vs label/value）

---

## 七、总结

| 级别 | 问题 | 文件 | 状态 |
|---|---|---|---|
| P2 | meal_package 使用 VARCHAR 存储 dish_ids（违反 1NF） | `dining.sql:31` | 新发现 |
| P2 | dining_order 冗余存储 elder_name | `dining.sql:46` | 新发现 |
| P2 | 设备数据 Hash 无过期时间 | `AmqpClient.java:224` | 新发现 |
| P2 | 前端字典结构不一致（id/value vs label/value） | `commonData.ts` | 新发现 |
| ✅ | video_device 表设计规范 | `video_device.sql` | ✅ |
| ✅ | ai_knowledge 表设计规范 | `ai_knowledge.sql` | ✅ |
| ✅ | SQL 注入风险低（仅 DataScope） | `LeaveMapper.xml` / `RetreatMapper.xml` | ✅ |
| ✅ | Swagger API 文档完整 | 39 个 Controller | ✅ |
| ✅ | 配置环境变量注入完善 | `application-example.yml` | ✅ |
| ✅ | .gitignore 保护 application.yml | `.gitignore` | ✅ |
| ✅ | 告警静默机制设计优秀 | `AmqpClient.java` | ✅ |
| ✅ | AI 配置可切换 mock/dashscope | `application-example.yml` | ✅ |

---

## 八、十四轮审查累计汇总

### 严重级别分布

| 级别 | 数量 | 关键项 |
|---|---|---|
| **P0** | 0 | 无 |
| **P1** | 3 | smartBed WebSocket 泄漏、request 重试失效、JWT 密钥待验证 |
| **P2** | 45 | 前端 mock/wx.login、后端重复代码、BigDecimal 弃用、明文密钥、Dashboard 假数据、取消订单事务、测试缺失、URL 未编码、组件重复、错误处理不一致、redis keys、CheckIn 校验、WS 广播、死代码、异常堆栈泄露、状态码不一致、日志重复、无 composables、RoomService N+1、老人状态魔法数字、请假时间冲突、事务 rollbackFor、cancelOrder 补偿、setBucketAcl、new BigDecimal(0)、枚举风格不一致、orderCancel 参数编码、定时任务框架混用、前端组件重复、错误处理模式不一致、try/finally 无 catch、表单无校验、dish_ids 违反 1NF、elder_name 冗余、设备数据 Hash 无 TTL、前端字典结构不一致 |

### 已修复验证（8 项）

- ✅ 退款幂等校验
- ✅ 订单 IDOR 防护
- ✅ 护理任务状态机
- ✅ MiddleChart 图表内存泄漏
- ✅ 管理端权限闭环（permission.ts）
- ✅ PageHelper 分页泄漏
- ✅ 账单取消状态校验
- ✅ 退住清算负数截断保护

### 数据库设计评估

| 维度 | 评分 | 说明 |
|---|---|---|
| **表结构** | ⭐⭐⭐⭐ | 整体规范，dish_ids 需拆分 |
| **索引设计** | ⭐⭐⭐⭐⭐ | 索引覆盖查询场景 |
| **字段注释** | ⭐⭐⭐⭐⭐ | 所有字段都有 COMMENT |
| **幂等设计** | ⭐⭐⭐⭐⭐ | IF NOT EXISTS + WHERE NOT EXISTS |
| **预设数据** | ⭐⭐⭐⭐⭐ | 示例数据便于测试 |

### 配置管理评估

| 维度 | 评分 | 说明 |
|---|---|---|
| **密钥外置** | ⭐⭐⭐⭐⭐ | 全部使用环境变量注入 |
| **模板文件** | ⭐⭐⭐⭐⭐ | application-example.yml 入库 |
| **Git 保护** | ⭐⭐⭐⭐⭐ | .gitignore 排除 application.yml |
| **AI 配置** | ⭐⭐⭐⭐⭐ | mock/dashscope 可切换 |

---

_本轮审查方式：main agent 直接读取代码 + Grep 批量扫描 SQL 文件、API 注解、配置项、缓存使用、前端常量。_
