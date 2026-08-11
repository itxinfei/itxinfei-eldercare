# 第九轮审查结果（全局异常处理 + 数据库设计 + 缓存策略 + DTO/VO 映射 + Pinia Store）

> 本轮重点：全局异常处理器安全性、数据库表结构与索引规范、Redis 缓存策略、DTO/VO 映射一致性、前端状态管理。

---

## 一、GlobalExceptionHandler 返回完整堆栈（P2，安全）

### 1.1 问题描述

**文件**：`zzyl-common/src/main/java/com/zzyl/exception/GlobalExceptionHandler.java:128`

```java
@ExceptionHandler(Exception.class)
public ResponseEntity<Object> handleUnknownException(Exception exception) {
    if (ObjectUtil.isNotEmpty(exception.getCause())) {
        log.error("其他未知异常 -> ", exception);
    }

    return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
            .body(MapUtil.<String, Object>builder()
                    .put("code", HttpStatus.INTERNAL_SERVER_ERROR.value())
                    .put("msg", ExceptionUtil.stacktraceToString(exception))  // ← 泄露堆栈
                    .build());
}
```

### 1.2 风险

- **信息泄露**：返回完整堆栈给前端，暴露：
  - 类名、方法名、内部架构
  - 数据库连接信息（如果异常涉及 JDBC）
  - 框架版本（Spring、MyBatis）
  - 文件路径
- **攻击者利用**：根据堆栈信息定向攻击已知漏洞

### 1.3 修复建议

```java
@ExceptionHandler(Exception.class)
public ResponseEntity<Object> handleUnknownException(Exception exception) {
    log.error("系统异常 -> ", exception);  // 堆栈仅记录到日志

    String msg = "系统繁忙，请稍后再试";
    // 开发环境可返回详细信息（通过配置文件控制）
    // if (isDevMode) {
    //     msg = exception.getMessage();
    // }

    return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
            .body(MapUtil.<String, Object>builder()
                    .put("code", HttpStatus.INTERNAL_SERVER_ERROR.value())
                    .put("msg", msg)
                    .build());
}
```

---

## 二、GlobalExceptionHandler HTTP 状态码不一致（P2）

### 2.1 问题描述

| 方法 | HTTP 状态码 | body code | 问题 |
|---|---|---|---|
| `handleFileNotFoundException` | 500 | 400 | 状态码与 body 不一致 |
| `handleDuplicateKeyException` | 200 | 500 | 数据重复应返回 409 或 400 |
| `handleAccessDeniedException` | 401 | 401 | ✅ 正确 |

### 2.2 典型问题代码

**handleFileNotFoundException**（第 145 行）：
```java
return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)  // ← HTTP 500
        .body(MapUtil.<String, Object>builder()
                .put("code", HttpStatus.BAD_REQUEST.value())     // ← body 400
                .put("msg", exception.getMessage())
                .build());
```

**handleDuplicateKeyException**（第 206 行）：
```java
return ResponseEntity.status(HttpStatus.OK)  // ← HTTP 200（错误！业务失败）
        .body(MapUtil.<String, Object>builder()
                .put("code", HttpStatus.INTERNAL_SERVER_ERROR.value())  // ← body 500
                .put("msg", "操作失败，数据重复")
                .build());
```

### 2.3 修复建议

```java
@ExceptionHandler(FileNotFoundException.class)
public ResponseEntity<Object> handleFileNotFoundException(FileNotFoundException exception) {
    log.error("文件不存在 -> ", exception);
    return ResponseEntity.status(HttpStatus.BAD_REQUEST)  // ← 统一为 400
            .body(MapUtil.<String, Object>builder()
                    .put("code", HttpStatus.BAD_REQUEST.value())
                    .put("msg", exception.getMessage())
                    .build());
}

@ExceptionHandler(DuplicateKeyException.class)
public ResponseEntity<Object> handleDuplicateKeyException(DuplicateKeyException exception) {
    log.error("数据重复 -> ", exception);
    return ResponseEntity.status(HttpStatus.CONFLICT)  // ← 409 Conflict
            .body(MapUtil.<String, Object>builder()
                    .put("code", HttpStatus.CONFLICT.value())
                    .put("msg", "操作失败，数据重复")
                    .build());
}
```

---

## 三、日志对象重复定义（P2）

### 3.1 问题描述

**文件**：`GlobalExceptionHandler.java:22-28`

```java
@Slf4j  // ← Lombok 自动生成 log
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);  // ← 手动定义
```

### 3.2 风险

- 重复定义，`@Slf4j` 生成的 `log` 和手动定义的 `log` 冲突
- 可读性差，维护者不知道用哪个

### 3.3 修复建议

删除手动定义，保留 `@Slf4j`：

```java
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {
    // 删除 private static final Logger log = ...
}
```

---

## 四、数据库设计规范（✅ 良好）

### 4.1 SQL 脚本清单

| 文件 | 用途 | 评分 |
|---|---|---|
| `docs/sql/balance_elder_id_unique_index.sql` | 余额表唯一索引 + 去重 | ⭐⭐⭐⭐⭐ |
| `docs/sql/member_open_id_unique_index.sql` | 会员表唯一索引 + 去重 | ⭐⭐⭐⭐⭐ |
| `docs/sql/ai_knowledge.sql` | AI 知识库表 + 预设数据 | ⭐⭐⭐⭐⭐ |
| `docs/sql/video_device.sql` | 视频设备表 | 待确认 |
| `docs/sql/dining.sql` | 餐饮表 | 待确认 |
| `zzyl-service/src/main/resources/sql/leave.sql` | 请假表 | ⭐⭐⭐⭐⭐ |

### 4.2 良好实践

**幂等设计**：
```sql
-- 索引：先检查是否存在，避免重复执行报错
SET @idx_exists = (
    SELECT COUNT(*)
    FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = 'zhyl-auth'
      AND TABLE_NAME   = 'balance'
      AND INDEX_NAME   = 'uk_elder_id'
);
SET @sql = IF(@idx_exists = 0,
    'ALTER TABLE balance ADD UNIQUE KEY uk_elder_id (elder_id);',
    'SELECT ''uk_elder_id already exists, skip'' AS msg;');
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;
```

**数据备份 + 去重**：
```sql
-- 先备份
CREATE TABLE balance_dup_backup_20260810 LIKE balance;
INSERT INTO balance_dup_backup_20260810
SELECT b.* FROM balance b
JOIN (
    SELECT elder_id FROM balance GROUP BY elder_id HAVING COUNT(*) > 1
) d ON b.elder_id = d.elder_id;

-- 再去重（保留最新）
DELETE b FROM balance b
JOIN (
    SELECT elder_id, MAX(id) AS keep_id
    FROM balance
    GROUP BY elder_id
    HAVING COUNT(*) > 1
) k ON b.elder_id = k.elder_id AND b.id <> k.keep_id;
```

**预设数据幂等插入**：
```sql
INSERT INTO `ai_knowledge` (`title`, `content`, `category`, `keywords`, `status`, `create_time`)
SELECT '入住流程说明', '办理入住需携带老人身份证...', '入住', '入住,办理入住,入住流程', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM `ai_knowledge` WHERE `title` = '入住流程说明');
```

**完整注释**：
```sql
`id`          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
`title`       VARCHAR(100) NOT NULL COMMENT '知识标题',
`status`      TINYINT      NOT NULL DEFAULT 1 COMMENT '状态：0 停用，1 启用',
```

### 4.3 表设计规范

| 规范 | 状态 | 说明 |
|---|---|---|
| 主键自增 | ✅ | `BIGINT AUTO_INCREMENT` |
| 字段注释 | ✅ | 所有字段都有 COMMENT |
| 表注释 | ✅ | `COMMENT = 'xxx'` |
| 默认值 | ✅ | `DEFAULT NULL` / `DEFAULT 1` |
| 唯一索引 | ✅ | `UNIQUE KEY` |
| 普通索引 | ✅ | `KEY idx_category (category)` |
| 字符集 | ✅ | `utf8mb4` |
| 存储引擎 | ✅ | `InnoDB` |

---

## 五、DTO/VO 映射一致性（✅ 良好）

### 5.1 映射方式统计

| 方式 | 使用次数 | 文件示例 |
|---|---|---|
| `BeanUtil.toBean`（hutool） | 50+ | BillServiceImpl、OrderServiceImpl、CheckInServiceImpl |
| `BeanUtils.copyProperties`（Spring） | 3 | ContractServiceImpl |

### 5.2 典型用法

```java
// DTO → Entity
CheckIn checkIn = BeanUtil.toBean(checkInDto, CheckIn.class);

// Entity → VO
CheckInVo checkInVo = BeanUtil.toBean(checkIn, CheckInVo.class);

// Entity → DTO
BedDto bedDto = BeanUtil.toBean(bedById, BedDto.class);
```

### 5.3 评估

- ✅ 统一使用 hutool `BeanUtil.toBean`
- ✅ 无 MapStruct（项目规模适中，手动映射可接受）
- ⚠️ 少数地方使用 Spring `BeanUtils.copyProperties`（ContractServiceImpl），建议统一

---

## 六、Redis 缓存策略（✅ 良好）

### 6.1 缓存使用场景

| 场景 | Key 模式 | 数据结构 | 过期策略 |
|---|---|---|---|
| 设备最新数据 | `deviceLastData` | Hash | 无（常驻） |
| 告警静默期 | `silent:{ruleId}:{deviceId}` | String | 动态（分钟） |
| 告警聚合计数 | `aggCount:{ruleId}:{deviceId}` | String | 动态（分钟） |
| 告警聚合时间 | `aggTime:{ruleId}:{deviceId}` | String | 动态（分钟） |
| 用户会话 | `user:token:{username}` | String | 登录时设置 |

### 6.2 AmqpClient 缓存设计（✅ 良好）

**文件**：`AmqpClient.java:224`

```java
// 设备数据缓存（Hash：iotId → List<DeviceDataVo> JSON）
redisTemplate.opsForHash().put(
    Constants.DEVICE_LASTDATA_CACHE_KEY,
    c.getIotId(),
    JSONUtil.toJsonStr(list)
);
```

**告警静默机制**：
```java
// 静默期：同一设备同一规则在 N 分钟内不重复告警
redisTemplate.opsForValue().set(
    silentCacheKey,
    value.getValue() + "",
    alertRule.getDataAggregationPeriod() * alertRule.getDuration(),
    TimeUnit.MINUTES
);
```

**消息确认机制**：
```java
// 业务处理成功后手动确认；异常则不确认，触发重投
redisTemplate.opsForHash().put(...);
message.acknowledge();
```

### 6.3 评估

- ✅ 缓存 Key 使用常量（`Constants.DEVICE_LASTDATA_CACHE_KEY`）
- ✅ 过期时间合理（告警静默期动态计算）
- ✅ 消息手动 ACK（保证至少一次投递）
- ⚠️ 设备数据 Hash 无过期时间（长期占用内存，建议定期清理或设置 TTL）

---

## 七、前端 Pinia Store 设计（✅ 良好）

### 7.1 Store 模块清单

| Store | 职责 | 持久化 | 评分 |
|---|---|---|---|
| `user.ts` | 用户登录态、Token | ✅ | ⭐⭐⭐⭐⭐ |
| `permission.ts` | 菜单权限、动态路由 | ✅ | ⭐⭐⭐⭐⭐ |
| `tabs-router.ts` | 多标签页路由 | ✅ | ⭐⭐⭐⭐⭐ |
| `setting.ts` | 系统设置（主题等） | ✅ | ⭐⭐⭐⭐ |
| `notification.ts` | 消息通知 | ❌ | ⭐⭐⭐⭐ |

### 7.2 tabs-router Store 设计亮点

**多标签页管理**：
- 支持新增、关闭当前、关闭左侧、右侧、其他
- 固定首页（Dashboard）
- 刷新机制（`toggleTabRouterAlive`）
- 缓存控制（`ignoreCacheRoutes`）

**持久化**：
```typescript
export const useTabsRouterStore = defineStore('tabsRouter', {
  state: () => state,
  // ...
  persist: true  // 刷新页面后保留标签页
})
```

### 7.3 缺失：无 composables 目录

**问题**：项目中没有 `src/composables/` 目录，导致：
- 可复用逻辑（如表格查询、表单提交）散落在各页面
- 无法跨页面共享状态逻辑

**建议**：抽取通用 composable

```typescript
// src/composables/useTableList.ts
import { ref, reactive } from 'vue'

export function useTableList(apiFn: Function, defaultParams = {}) {
  const listData = ref<any[]>([])
  const total = ref(0)
  const loading = ref(false)
  const pagination = reactive({ pageNum: 1, pageSize: 10, ...defaultParams })

  const getList = async () => {
    loading.value = true
    try {
      const res = await apiFn(pagination)
      listData.value = res.data?.list || []
      total.value = res.data?.total || 0
    } catch (error) {
      console.error('获取列表失败:', error)
    } finally {
      loading.value = false
    }
  }

  const handlePageChange = (page: number, size: number) => {
    pagination.pageNum = page
    pagination.pageSize = size
    getList()
  }

  const resetSearch = () => {
    pagination.pageNum = 1
    Object.assign(pagination, defaultParams)
    getList()
  }

  return {
    listData,
    total,
    loading,
    pagination,
    getList,
    handlePageChange,
    resetSearch
  }
}
```

**使用示例**：
```typescript
import { useTableList } from '@/composables/useTableList'
import { getOrderList } from '@/api/order'

const { listData, total, loading, pagination, getList } = useTableList(getOrderList)
```

---

## 八、总结

| 级别 | 问题 | 文件 | 状态 |
|---|---|---|---|
| P2 | GlobalExceptionHandler 返回完整堆栈 | `GlobalExceptionHandler.java:128` | 新发现 |
| P2 | HTTP 状态码与 body code 不一致 | `GlobalExceptionHandler.java:145,206` | 新发现 |
| P2 | 日志对象重复定义（@Slf4j + 手动） | `GlobalExceptionHandler.java:22,28` | 新发现 |
| P2 | 前端无 composables 目录（缺少逻辑复用层） | `src/` | 新发现 |
| — | SQL 脚本设计规范（幂等、备份、去重） | `docs/sql/*.sql` | ✅ |
| — | DTO/VO 映射统一（hutool BeanUtil） | 50+ 处 | ✅ |
| — | Redis 缓存策略合理 | `AmqpClient.java` | ✅ |
| — | Pinia Store 设计良好 | `src/store/modules/*.ts` | ✅ |

---

## 九、九轮审查累计汇总

### 严重级别分布

| 级别 | 数量 | 关键项 |
|---|---|---|
| **P0** | 0 | 无 |
| **P1** | 3 | smartBed WebSocket 泄漏、request 重试失效、JWT 密钥待验证 |
| **P2** | 26 | 前端 mock/wx.login、后端重复代码、BigDecimal 弃用、明文密钥、Dashboard 假数据、取消订单事务、测试缺失、URL 未编码、组件重复、错误处理不一致、redis keys、CheckIn 校验、WS 广播、死代码、异常堆栈泄露、状态码不一致、日志重复、无 composables |

### 已修复验证（8 项）

- ✅ 退款幂等校验
- ✅ 订单 IDOR 防护
- ✅ 护理任务状态机
- ✅ MiddleChart 图表内存泄漏
- ✅ 管理端权限闭环（permission.ts）
- ✅ PageHelper 分页泄漏
- ✅ 账单取消状态校验
- ✅ 退住清算负数截断保护

---

_本轮审查方式：main agent 直接读取代码 + Grep 批量扫描异常处理、DTO/VO、缓存使用。_
