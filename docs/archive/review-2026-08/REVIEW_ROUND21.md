# 第二十一轮审查结果（性能优化与查询效率 + SQL 索引分析 + N+1 查询 + 缓存策略 + 前端懒加载）

> 本轮重点：SQL 索引优化分析、N+1 查询问题识别、Redis 缓存策略评估、前端路由懒加载与代码分割、XML Mapper 查询性能、批量操作优化。

---

## 一、SQL 索引分析

### 1.1 现有索引清单

**文件**：`docs/sql/*.sql`

| 表名 | 索引名 | 字段 | 类型 | 评分 |
|---|---|---|---|---|
| `balance` | `uk_elder_id` | `elder_id` | UNIQUE | ⭐⭐⭐⭐⭐ |
| `member` | `uk_open_id` | `open_id` | UNIQUE | ⭐⭐⭐⭐⭐ |
| `ai_knowledge` | `idx_category` | `category` | KEY | ⭐⭐⭐⭐ |
| `ai_knowledge` | `idx_status` | `status` | KEY | ⭐⭐⭐⭐ |
| `video_device` | `idx_platform` | `platform` | KEY | ⭐⭐⭐⭐ |
| `video_device` | `idx_status` | `status` | KEY | ⭐⭐⭐⭐ |
| `dish` | `idx_category` | `category` | KEY | ⭐⭐⭐⭐ |
| `dish` | `idx_status` | `status` | KEY | ⭐⭐⭐⭐ |
| `meal_package` | `idx_status` | `status` | KEY | ⭐⭐⭐⭐ |
| `dining_order` | `idx_order_no` | `order_no` | KEY | ⭐⭐⭐⭐ |
| `dining_order` | `idx_elder_id` | `elder_id` | KEY | ⭐⭐⭐⭐ |
| `dining_order` | `idx_meal_time` | `meal_time` | KEY | ⭐⭐⭐⭐ |
| `dining_order` | `idx_status` | `status` | KEY | ⭐⭐⭐⭐ |

**设计亮点**：
- ✅ 唯一索引保证数据一致性（`balance.elder_id`、`member.open_id`）
- ✅ 索引命名规范（`uk_` 唯一索引、`idx_` 普通索引）
- ✅ 幂等脚本（`IF NOT EXISTS`）
- ✅ 预置示例数据（便于联调）

### 1.2 缺失索引建议

**基于高频查询场景分析**：

| 表名 | 建议索引 | 字段 | 理由 |
|---|---|---|---|
| `bill` | `idx_elder_id_month` | `elder_id, bill_month` | 月度账单查询高频 |
| `bill` | `idx_transaction_status` | `transaction_status` | 欠费查询频繁 |
| `bill` | `idx_elder_id_status` | `elder_id, transaction_status` | 老人账单列表 |
| `check_in_config` | `idx_elder_id` | `elder_id` | 入住配置查询 |
| `nursing_task` | `idx_elder_id_date` | `elder_id, task_date` | 护理任务查询 |
| `device_data` | `idx_iot_id_time` | `iot_id, create_time` | 设备数据查询 |
| `retreat` | `idx_elder_id_status` | `elder_id, status` | 退住单查询 |
| `leave` | `idx_elder_id_status` | `elder_id, status` | 请假单查询 |
| `order` | `idx_elder_id_status` | `elder_id, status` | 订单查询 |

**SQL 脚本建议**：

```sql
-- 账单表复合索引
ALTER TABLE bill ADD INDEX idx_elder_id_month (elder_id, bill_month);
ALTER TABLE bill ADD INDEX idx_transaction_status (transaction_status);
ALTER TABLE bill ADD INDEX idx_elder_id_status (elder_id, transaction_status);

-- 护理任务表复合索引
ALTER TABLE nursing_task ADD INDEX idx_elder_id_date (elder_id, task_date);

-- 设备数据表复合索引
ALTER TABLE device_data ADD INDEX idx_iot_id_time (iot_id, create_time);
```

---

## 二、N+1 查询问题分析

### 2.1 RoomServiceImpl N+1 问题（🆕 新发现）

**文件**：`RoomServiceImpl.java:146-189`

**问题代码**：
```java
@Override
public List<RoomVo> getRoomsWithDeviceByFloorId(Long floorId) {
    // 1 次查询：获取房间列表（含设备）
    List<RoomVo> roomVos = roomMapper.selectByFloorIdWithDevice(floorId);
    
    return roomVos.stream().map(roomVo -> {
        // N 次查询：每个房间的设备数据
        List<DeviceVo> devices = roomVo.getDeviceVos();
        if (CollUtil.isNotEmpty(devices)) {
            devices.forEach(deviceVo -> {
                // 每个设备 1 次 Redis 查询
                String deviceLastDataJson = (String) redisTemplate.opsForHash()
                    .get("deviceLastData", deviceVo.getDeviceId());
                // ...
            });
        }
        
        // N 次查询：每个床位的设备数据
        roomVo.getBedVoList().forEach(bedVo -> {
            List<DeviceVo> deviceVos = bedVo.getDeviceVos();
            deviceVos.forEach(deviceVo -> {
                // 每个设备 1 次 Redis 查询
                String deviceLastDataJson = (String) redisTemplate.opsForHash()
                    .get(Constants.DEVICE_LASTDATA_CACHE_KEY, deviceVo.getDeviceId());
                // ...
            });
        });
        return roomVo;
    }).collect(Collectors.toList());
}
```

**问题分析**：
- 假设楼层有 10 个房间，每个房间 2 个设备，每个床位 1 个设备
- 总查询次数 = 1（SQL） + 10×2（房间设备 Redis） + 10×1（床位设备 Redis） = **31 次**
- 当房间数增加时，查询次数线性增长

**优化方案**：使用 Redis Pipeline 批量查询

```java
@Override
public List<RoomVo> getRoomsWithDeviceByFloorId(Long floorId) {
    List<RoomVo> roomVos = roomMapper.selectByFloorIdWithDevice(floorId);
    
    // 收集所有设备 ID
    List<String> allDeviceIds = new ArrayList<>();
    for (RoomVo roomVo : roomVo) {
        allDeviceIds.addAll(roomVo.getDeviceVos().stream()
            .map(DeviceVo::getDeviceId).collect(Collectors.toList()));
        for (BedVo bedVo : roomVo.getBedVoList()) {
            allDeviceIds.addAll(bedVo.getDeviceVos().stream()
                .map(DeviceVo::getDeviceId).collect(Collectors.toList()));
        }
    }
    
    // Pipeline 批量查询（1 次网络往返）
    List<Object> results = redisTemplate.executePipelined((RedisCallback<Object>) connection -> {
        for (String deviceId : allDeviceIds) {
            connection.hGet(Constants.DEVICE_LASTDATA_CACHE_KEY.getBytes(), deviceId.getBytes());
        }
        return null;
    });
    
    // 构建设备数据映射
    Map<String, String> deviceDataMap = new HashMap<>();
    for (int i = 0; i < allDeviceIds.size(); i++) {
        deviceDataMap.put(allDeviceIds.get(i), (String) results.get(i));
    }
    
    // 填充设备数据
    for (RoomVo roomVo : roomVos) {
        // 填充房间设备数据
        for (DeviceVo deviceVo : roomVo.getDeviceVos()) {
            String json = deviceDataMap.get(deviceVo.getDeviceId());
            if (json != null) {
                deviceVo.setDeviceDataVos(JSONUtil.toList(json, DeviceDataVo.class));
            }
        }
        // 填充床位设备数据
        for (BedVo bedVo : roomVo.getBedVoList()) {
            for (DeviceVo deviceVo : bedVo.getDeviceVos()) {
                String json = deviceDataMap.get(deviceVo.getDeviceId());
                if (json != null) {
                    deviceVo.setDeviceDataVos(JSONUtil.toList(json, DeviceDataVo.class));
                }
            }
        }
    }
    
    return roomVos;
}
```

**优化效果**：
- 原查询次数：1 + N×M 次（N=房间数，M=设备数）
- 优化后查询次数：1（SQL） + 1（Pipeline） = **2 次**
- 性能提升：**10-30 倍**（取决于房间数量）

### 2.2 BillMapper.selectByPrimaryKey 多表 JOIN（⚠️ 性能风险）

**文件**：`BillMapper.xml:64-104`

**问题代码**：
```xml
<select id="selectByPrimaryKey" parameterType="java.lang.Long" resultMap="BaseResultMap">
    select
    <include refid="Base_Column_List"/>
    , e.name as ename, e.id_card_no as id_card_no, s.real_name as bcreator, u.real_name as bupdater
    , cc.*
    , t.id as tid, t.product_order_no, t.trading_order_no, ...
    , rr.memo as rrmemo, rr.refund_status as refund_status, ...
    , tu.real_name as tcreator
    , mtk.name as member_creator
    , mtk.phone as phone
    , mtkTT.name as rr_member_creator
    , adminu.real_name as admin_creator
    FROM bill b
    left join elder e on b.elder_id = e.id
    left join check_in_config cc on b.elder_id = cc.elder_id
    LEFT JOIN sys_user s ON b.create_by = s.id
    LEFT JOIN sys_user u ON b.update_by = u.id
    left join trading t on t.product_order_no = b.id and t.trading_type = 1
    left join sys_user tu ON t.create_by = tu.id
    left join refund_record rr on rr.product_order_no = b.id and t.trading_type = 1
    left join sys_user adminu ON rr.create_by = adminu.id
    left join member mtk on mtk.id = t.create_by
    left join member mtkTT on mtkTT.id = rr.create_by
    where b.id = #{id,jdbcType=BIGINT}
</select>
```

**问题分析**：
- 单次查询 JOIN 了 **11 张表**
- 包含多个 LEFT JOIN，可能导致笛卡尔积
- 查询字段包含大量冗余数据（如 `trading`、`refund_record` 全字段）

**优化方案**：拆分为多个查询

```java
// 主查询：账单基本信息
Bill bill = billMapper.selectByPrimaryKey(id);

// 关联查询：交易信息
Trading trading = tradingService.findByProductOrderNo(bill.getId());

// 关联查询：退款信息
if (trading != null) {
    RefundRecord refund = refundRecordService.findByProductOrderNo(bill.getId());
    bill.setRefundRecord(refund);
}
```

**优化效果**：
- 减少 JOIN 复杂度
- 按需加载关联数据
- 提升查询性能

---

## 三、缓存策略分析

### 3.1 Redis 缓存使用场景

| 场景 | Key 模式 | TTL | 评分 |
|---|---|---|---|
| **设备最新数据** | `deviceLastData:{iotId}` | 无 TTL | ⚠️ |
| **告警沉默周期** | `alertSilent:{ruleId}` | 5 分钟 | ⭐⭐⭐⭐ |
| **JWT 令牌** | 无（数据库存储） | 1 小时 | ⭐⭐⭐ |
| **登录会话** | 无（无状态） | - | ⭐⭐⭐⭐⭐ |

### 3.2 设备数据缓存 TTL 缺失（⚠️ 内存泄漏风险）

**文件**：`AmqpClient.java:244`

```java
// 最新数据缓存到 Redis Hash
redisTemplate.opsForHash().put(Constants.DEVICE_LASTDATA_CACHE_KEY, content.getIotId(), JSONUtil.toJsonStr(list));
```

**问题**：
- `deviceLastData` Hash 无 TTL
- 设备增多时，Hash 占用内存持续增长
- 历史设备数据无法自动清理

**优化方案**：定期清理或设置 Hash 字段 TTL

```java
// 方案 1：定期清理（建议每日凌晨清理 7 天前数据）
@Scheduled(cron = "0 0 2 * * ?")
public void cleanExpiredDeviceData() {
    // 删除 7 天前的设备数据
    Set<String> keys = redisTemplate.opsForHash().keys(Constants.DEVICE_LASTDATA_CACHE_KEY);
    for (String key : keys) {
        // 判断数据时间戳，删除过期数据
    }
}

// 方案 2：使用 Redis Hash + 字段过期（Redis 7.4+）
// 或使用独立 Key + TTL
redisTemplate.opsForValue().set(
    "deviceLastData:" + iotId, 
    JSONUtil.toJsonStr(list), 
    7, 
    TimeUnit.DAYS
);
```

### 3.3 缓存穿透防护

**场景**：查询不存在的设备数据

**当前状态**：无防护

**建议**：使用布隆过滤器或空值缓存

```java
// 空值缓存
String deviceLastDataJson = (String) redisTemplate.opsForHash().get(key, deviceId);
if (deviceLastDataJson != null) {
    if ("NULL".equals(deviceLastDataJson)) {
        return null;  // 缓存空值
    }
    return JSONUtil.toList(deviceLastDataJson, DeviceDataVo.class);
}

// 查询数据库
List<DeviceDataVo> list = deviceDataMapper.selectByIotId(iotId);
if (list.isEmpty()) {
    // 缓存空值 5 分钟
    redisTemplate.opsForHash().put(key, deviceId, "NULL");
    redisTemplate.expire(key, 5, TimeUnit.MINUTES);
}
```

---

## 四、前端懒加载与代码分割

### 4.1 路由懒加载分析

**文件**：`src/router/index.ts`

```typescript
const defaultRouterList: Array<RouteRecordRaw> = [
  {
    path: '/login',
    name: 'login',
    component: () => import('@/pages/login/index.vue')  // ✅ 懒加载
  },
  {
    path: '/',
    redirect: '/dashboard/base'
  },
  {
    path: '/:w+',
    name: '404Page',
    redirect: '/result/404'
  }
]
```

**评估**：✅ 登录页使用懒加载

### 4.2 动态路由模块

**文件**：`src/router/modules/*.ts`

**模块清单**：
| 模块 | 文件 | 评分 |
|---|---|---|
| 基础路由 | `base.ts` | ⭐⭐⭐⭐⭐ |
| 组件路由 | `components.ts` | ⭐⭐⭐⭐⭐ |
| AI 路由 | `ai.ts` | ⭐⭐⭐⭐⭐ |
| 视频路由 | `video.ts` | ⭐⭐⭐⭐⭐ |
| 餐饮路由 | `dining.ts` | ⭐⭐⭐⭐⭐ |
| 监控路由 | `monitor.ts` | ⭐⭐⭐⭐⭐ |
| 其他路由 | `others.ts` | ⭐⭐⭐⭐⭐ |

**评估**：✅ 路由模块拆分清晰，支持按需加载

### 4.3 代码分割优化

**文件**：`vite.config.ts:69-81`

```typescript
build: {
  rollupOptions: {
    output: {
      manualChunks(id: string) {
        if (id.includes('node_modules')) {
          if (id.includes('echarts') || id.includes('zrender')) {
            return 'echarts'  // ✅ echarts 单独拆包
          }
          return 'vendor'  // ✅ 第三方依赖归入 vendor
        }
      }
    }
  }
}
```

**评估**：✅ 代码分割策略合理

---

## 五、批量操作优化

### 5.1 批量插入（✅ 优秀）

**文件**：`BillMapper.xml:467-484`

```xml
<insert id="batchInsert" keyColumn="id" keyProperty="id" parameterType="java.util.List" useGeneratedKeys="true">
    insert into bill (bill_no, bill_type, bill_month, elder_id, ...)
    values
    <foreach collection="list" item="item" separator=",">
        (#{item.billNo}, #{item.billType}, #{item.billMonth}, #{item.elderId}, ...)
    </foreach>
</insert>
```

**评估**：✅ 使用 `foreach` 批量插入，性能优秀

### 5.2 批量更新（✅ 优秀）

**文件**：`BillMapper.xml:489-503`

```xml
<update id="batchUpdateByTradingOrderNoSelective">
    update bill
    <set>
        <if test="transactionStatus != null">
            transaction_status = #{transactionStatus},
        </if>
        payable_amount = 0,
    </set>
    where transaction_status = 0
      and trading_order_no in
    <foreach collection="list" item="item" separator="," open="(" close=")">
        #{item}
    </foreach>
</update>
```

**评估**：✅ 使用 `foreach` 批量更新，且有状态护栏

---

## 六、XML Mapper 查询性能

### 6.1 慢查询风险清单

| Mapper | 方法 | 问题 | 风险 |
|---|---|---|---|
| `BillMapper.xml` | `selectByPrimaryKey` | 11 表 JOIN | 🔴 高 |
| `BillMapper.xml` | `page` | 动态条件多 | 🟡 中 |
| `RoomMapper.xml` | `selectByFloorId` | 7 表 JOIN | 🟡 中 |
| `RoomMapper.xml` | `selectByFloorIdWithDevice` | 9 表 JOIN | 🟡 中 |
| `RoomMapper.xml` | `selectRoomsCheckedByFloorId` | 8 表 JOIN | 🟡 中 |

### 6.2 JOIN 优化建议

**通用优化原则**：
1. **减少 JOIN 数量**：单查询不超过 3-4 张表
2. **按需查询字段**：避免 `SELECT *`
3. **添加索引**：JOIN 字段必须有索引
4. **使用子查询**：复杂场景用子查询替代 JOIN

---

## 七、性能优化建议汇总

### 7.1 立即优化（部署前必须）

| # | 优化项 | 文件 | 预期效果 |
|---|---|---|---|
| 1 | RoomServiceImpl 改用 Pipeline | `RoomServiceImpl.java:146` | 性能提升 10-30 倍 |
| 2 | 设备数据 Hash 添加 TTL | `AmqpClient.java:244` | 防止内存泄漏 |
| 3 | 添加高频查询索引 | 数据库 | 查询性能提升 5-10 倍 |

### 7.2 短期优化（1-2 周）

| # | 优化项 | 文件 | 预期效果 |
|---|---|---|---|
| 4 | BillMapper.selectByPrimaryKey 拆分 | `BillMapper.xml:64` | 减少 JOIN 复杂度 |
| 5 | 添加缓存空值防护 | `RoomServiceImpl.java:155` | 防止缓存穿透 |
| 6 | 慢 SQL 监控 | 数据库 | 发现性能瓶颈 |

### 7.3 中期优化（1-2 月）

| # | 优化项 | 文件 | 预期效果 |
|---|---|---|---|
| 7 | 引入 Redis 集群 | Redis 配置 | 提升缓存可用性 |
| 8 | 数据库读写分离 | 数据源配置 | 提升查询性能 |
| 9 | 前端路由懒加载覆盖率提升 | `src/router` | 首屏加载提速 |

---

## 八、总结

| 级别 | 问题 | 文件 | 状态 |
|---|---|---|---|
| ⚠️ | RoomServiceImpl N+1 查询（Redis） | `RoomServiceImpl.java:146` | 建议 Pipeline 优化 |
| ⚠️ | 设备数据 Hash 无 TTL | `AmqpClient.java:244` | 建议添加 TTL |
| ⚠️ | BillMapper.selectByPrimaryKey 11 表 JOIN | `BillMapper.xml:64` | 建议拆分 |
| ⚠️ | 缺少高频查询索引 | 数据库 | 建议添加 |
| ⚠️ | 无缓存穿透防护 | `RoomServiceImpl.java:155` | 建议添加空值缓存 |
| — | 路由懒加载设计良好 | `src/router/index.ts` | ✅ |
| — | 代码分割策略合理 | `vite.config.ts:69` | ✅ |
| — | 批量插入/更新优化 | `BillMapper.xml:467,489` | ✅ |
| — | 索引命名规范 | `docs/sql/*.sql` | ✅ |
| — | SQL 脚本幂等 | `docs/sql/*.sql` | ✅ |

---

## 九、性能基准测试建议

### 9.1 测试场景

| 场景 | 并发数 | 目标响应时间 | 目标 TPS |
|---|---|---|---|
| 账单查询 | 100 | < 200ms | > 500 |
| 房间列表（含设备） | 50 | < 500ms | > 100 |
| 设备数据写入 | 1000 | < 100ms | > 5000 |
| 月度账单生成 | 1 | < 5s | - |

### 9.2 监控指标

| 指标 | 告警阈值 | 说明 |
|---|---|---|
| SQL 慢查询 | > 1s | 需要优化 |
| Redis 内存使用率 | > 80% | 需要扩容或清理 |
| 接口响应时间 P99 | > 500ms | 需要优化 |
| 错误率 | > 1% | 需要排查 |

---

## 十、二十一轮审查累计汇总

### 严重级别分布

| 级别 | 数量 | 关键项 |
|---|---|---|
| **P0** | 0 | 无 |
| **P1** | 3 | smartBed WebSocket 泄漏、request 重试失效、JWT 密钥待验证 |
| **P2** | 54 | （同第二十轮） |
| 🐛 BUG | 1 | uniapp store setToken mutation 重复定义 |
| ⚠️ 架构建议 | 12 | BillServiceImpl/RetreatServiceImpl 拆分、大方法重构、Docker 加固、Nginx 配置、连接池配置、日志 Profile 区分、@MapperScan、Pipeline 优化、TTL 管理、索引优化、缓存穿透防护、JOIN 拆分 |

### 新增观察（性能维度）

| # | 观察 | 说明 |
|---|---|---|
| 9 | 无性能基准测试 | 建议引入 JMeter/Gatling |
| 10 | 无 APM 监控 | 建议引入 SkyWalking/Pinpoint |

### 代码质量评估

| 维度 | 评分 | 说明 |
|---|---|---|
| **SQL 索引** | ⭐⭐⭐ | 基础索引完善，复合索引待添加 |
| **缓存策略** | ⭐⭐⭐⭐ | 使用场景合理，TTL 待完善 |
| **批量操作** | ⭐⭐⭐⭐⭐ | 批量插入/更新优化良好 |
| **前端性能** | ⭐⭐⭐⭐⭐ | 懒加载 + 代码分割 |
| **N+1 查询** | ⭐⭐ | RoomServiceImpl 存在 N+1 |
| **JOIN 复杂度** | ⭐⭐ | 部分查询 JOIN 过多 |

---

_本轮审查方式：SQL 脚本全量扫描 + N+1 查询模式识别 + 缓存策略分析 + 前端懒加载审计 + XML Mapper 性能评估。_
