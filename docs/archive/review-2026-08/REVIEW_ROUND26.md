# 第二十六轮审查结果（缓存一致性与防护策略 + 缓存穿透/击穿/雪崩防护 + Redis 使用规范 + 本地缓存与分布式缓存一致性）

> 本轮重点：Redis 使用场景分析、缓存一致性问题识别、缓存穿透/击穿/雪崩防护缺失评估、N+1 查询问题、本地缓存与分布式缓存协同、缓存 Key 设计规范、TTL 管理策略。

---

## 一、缓存架构总览

### 1.1 缓存使用矩阵

| 缓存类型 | 使用场景 | 实现方式 | 评分 |
|---|---|---|---|
| **本地缓存（JVM）** | JWT 认证结果、菜单结果 | `LinkedHashMap` + TTL | ⭐⭐⭐⭐ |
| **Redis String** | 用户会话、JWT Token、告警沉默周期 | `StringRedisTemplate` | ⭐⭐⭐⭐ |
| **Redis Hash** | 设备最新数据 | `opsForHash()` | ⭐⭐ |
| **Redis 分布式锁** | 退款、支付、限流 | `RedissonClient` | ⭐⭐⭐⭐⭐ |
| **Spring @Cacheable** | 部门列表/树 | `RedisCacheManager` | ⭐⭐⭐ |

### 1.2 缓存 Key 常量清单

| 常量类 | Key 前缀 | 用途 |
|---|---|---|
| `UserCacheConstant` | `user:jwt-token:`、`user:user-token:` | JWT 认证、踢人校验 |
| `DeptCacheConstant` | `dept:list`、`dept:tree` | 部门列表/树 |
| `TradingCacheConstant` | `trading:lock:refund_pay` | 退款分布式锁 |
| `Constants` | `deviceLastData` | 设备最新数据 Hash |

---

## 二、Redis 使用场景深度分析

### 2.1 JWT 认证缓存（✅ 优秀）

**文件**：`JwtAuthorizationManager.java:51-87`

**设计亮点**：
- ✅ 本地缓存（`LinkedHashMap` + LRU 10000 上限）
- ✅ TTL 2秒（吸收高并发 Redis 压力）
- ✅ 访问有序（`accessOrder = true`）
- ✅ 缓存命中时跳过 2 次 Redis GET + JWT 解析 + UserVo 反序列化

**关键代码**：

```java
// JwtAuthorizationManager.java:51-63 - 本地缓存设计
private static final long AUTH_CACHE_TTL_MS = 2000L;

private final Map<String, AuthCacheEntry> localCache =
        Collections.synchronizedMap(new LinkedHashMap<String, AuthCacheEntry>(256, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<String, AuthCacheEntry> eldest) {
                return size() > 10000;  // LRU 上限
            }
        });
```

**潜在问题**：
- ⚠️ 本地缓存 TTL 2秒，踢人延迟最多 2秒（可接受）
- ⚠️ 多实例部署时，本地缓存不一致（踢人后其他实例最多延迟 2秒）

### 2.2 菜单结果缓存（✅ 优秀）

**文件**：`ResourceServiceImpl.java:261-289`

**设计亮点**：
- ✅ 本地缓存菜单结果（避免每次导航都查库）
- ✅ 仅缓存成功结果（避免把异常路径误缓存）
- ✅ TTL 控制（角色/资源变更后最多延迟生效）

**关键代码**：

```java
// ResourceServiceImpl.java:263-268 - 菜单缓存命中
if (mgtUserId != null) {
    MenuCacheEntry cached = menuCache.get(mgtUserId);
    if (cached != null && cached.expireAt > System.currentTimeMillis()) {
        return new ArrayList<>(cached.value);
    }
}
```

### 2.3 设备最新数据 Hash（🔴 高风险）

**文件**：`AmqpClient.java:224`、`RoomServiceImpl.java:155,174`

**问题**：

```java
// AmqpClient.java:224 - 设备数据写入（无 TTL）
redisTemplate.opsForHash().put(Constants.DEVICE_LASTDATA_CACHE_KEY, c.getIotId(), JSONUtil.toJsonStr(list));

// RoomServiceImpl.java:155 - 设备数据查询（硬编码 Key）
String deviceLastDataJson = (String) redisTemplate.opsForHash().get("deviceLastData", deviceVo.getDeviceId());

// RoomServiceImpl.java:174 - 设备数据查询（使用常量）
String deviceLastDataJson = (String) redisTemplate.opsForHash().get(Constants.DEVICE_LASTDATA_CACHE_KEY, deviceVo.getDeviceId());
```

**🔴 关键问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **Hash 无 TTL** | 设备数据只增不减，内存无限增长 | 定期清理或使用带 TTL 的 String |
| 2 | **Key 硬编码** | `RoomServiceImpl.java:155` 硬编码 `"deviceLastData"` | 统一使用 `Constants.DEVICE_LASTDATA_CACHE_KEY` |
| 3 | **无内存上限** | 设备数量 × 数据条数，可能 OOM | 限制 Hash 大小或设置 TTL |
| 4 | **数据格式不一致** | `AmqpClient` 写的是 JSON 数组，`RoomServiceImpl` 解析也是 JSON 数组 | ✅ 一致 |

**内存增长分析**：
- 假设 1000 台设备，每台设备 10 条数据
- 每条数据 JSON 约 200 字节
- 总内存：1000 × 10 × 200 = 2MB（可接受）
- **但设备离线后数据仍保留，长期运行内存持续增长**

**修复建议**：

```java
// 方案 1：使用 String + TTL（推荐）
String key = "device:last:" + c.getIotId();
redisTemplate.opsForValue().set(key, JSONUtil.toJsonStr(list), 7, TimeUnit.DAYS);

// 方案 2：定期清理 Hash 中的离线设备
@XxlJob("clearOfflineDeviceDataJob")
public void clearOfflineDeviceDataJob() {
    Set<String> offlineDevices = getOfflineDeviceIds();
    redisTemplate.opsForHash().delete(Constants.DEVICE_LASTDATA_CACHE_KEY, offlineDevices.toArray());
}
```

### 2.4 告警沉默周期缓存（✅ 优秀）

**文件**：`AmqpClient.java:316-401`

**设计亮点**：
- ✅ 沉默周期缓存（避免重复告警）
- ✅ TTL 动态计算（`parseSilentMinutes`）
- ✅ 异常安全（`remark` 非法时回退默认 5 分钟）

**关键代码**：

```java
// AmqpClient.java:316-324 - 沉默周期检查
String slientCacheKey = alertRule.getId() + "_" + deviceId + "_" + key + "_silent";
String silent = redisTemplate.opsForValue().get(slientCacheKey);
if (ObjectUtil.isNotEmpty(silent)) {
    return;  // 沉默周期内，跳过
}

// AmqpClient.java:350-351 - 设置沉默周期
redisTemplate.opsForValue().set(slientCacheKey, value.getValue() + "",
        parseSilentMinutes(alertRule.getRemark(), alertRule.getId()), TimeUnit.MINUTES);

// AmqpClient.java:415-425 - 安全解析沉默周期
private int parseSilentMinutes(String remark, Long ruleId) {
    if (ObjectUtil.isEmpty(remark)) {
        return DEFAULT_SILENT_MINUTES;  // 默认 5 分钟
    }
    try {
        int minutes = Integer.parseInt(remark.trim());
        return minutes > 0 ? minutes : DEFAULT_SILENT_MINUTES;
    } catch (NumberFormatException e) {
        logger.warn("告警沉默周期配置非法，回退默认{}分钟, ruleId={}, remark={}", DEFAULT_SILENT_MINUTES, ruleId, remark);
        return DEFAULT_SILENT_MINUTES;
    }
}
```

### 2.5 用户会话缓存（✅ 优秀）

**文件**：`LoginServiceImpl.java:101-106`

**设计亮点**：
- ✅ 双 Key 设计（`user-token:{username}` → UUID，`jwt-token:{UUID}` → JWT）
- ✅ 踢人校验（单点登录）
- ✅ TTL 控制

**关键代码**：

```java
// LoginServiceImpl.java:101-106 - 双 Key 设计
redisTemplate.opsForValue().set(userTokenKey, userToken, ttl, TimeUnit.SECONDS);      // username → UUID
redisTemplate.opsForValue().set(jwtTokenKey, jwtToken, ttl, TimeUnit.SECONDS);          // UUID → JWT
```

---

## 三、缓存一致性问题审计

### 3.1 部门缓存一致性（✅ 优秀）

**文件**：`DeptServiceImpl.java:57-58,243`

**设计亮点**：
- ✅ 增删改操作使用 `@CacheEvict(allEntries = true)`
- ✅ 查询操作使用 `@Cacheable`
- ✅ 操作成功后清除缓存（避免脏数据）

**关键代码**：

```java
// DeptServiceImpl.java:57-58 - 清除缓存
@Caching(evict = {
    @CacheEvict(value = DeptCacheConstant.LIST, allEntries = true),
    @CacheEvict(value = DeptCacheConstant.TREE, allEntries = true)
})
public Boolean createDept(DeptDto deptDto) { ... }

// DeptServiceImpl.java:243 - 缓存查询
@Cacheable(value = DeptCacheConstant.TREE)
public TreeVo deptTreeVo() { ... }
```

**潜在问题**：
- ⚠️ `allEntries = true` 性能差（遍历所有 Key 删除）
- ⚠️ 部门列表缓存 Key 使用 `#deptDto.hashCode()`，可能哈希碰撞

**修复建议**：

```java
// 方案 1：使用 clear() 替代 allEntries = true
cacheManager.getCache(DeptCacheConstant.LIST).clear();

// 方案 2：使用更精确的 Key
@Cacheable(value = DeptCacheConstant.LIST, key = "#deptDto.toString()")
```

### 3.2 本地缓存与 Redis 缓存一致性（⚠️ 需关注）

**问题**：
- JWT 认证结果缓存在本地（2秒 TTL）
- 踢人操作直接删除 Redis Key
- 其他实例本地缓存最多延迟 2秒失效

**场景**：
1. 用户 A 在实例 1 登录，本地缓存 JWT
2. 用户 A 在实例 2 登录，踢掉实例 1 的会话
3. 实例 1 本地缓存仍有效，最多 2 秒

**结论**：2秒延迟可接受，无需修复。

### 3.3 数据库与缓存一致性（⚠️ 需关注）

**问题**：
- 项目中无显式的"先更新数据库，再删除缓存"模式
- 部门缓存依赖 `@CacheEvict` 注解
- 其他业务（如订单、老人）无缓存层

**结论**：当前缓存使用较少，一致性问题不突出。

---

## 四、缓存穿透/击穿/雪崩防护审计

### 4.1 缓存穿透防护（❌ 缺失）

**定义**：查询不存在的数据，每次都穿透到数据库。

**审计结果**：

| 场景 | 是否防护 | 文件 | 风险 |
|---|---|---|---|
| **老人查询（ID）** | ❌ 无 | `ElderServiceImpl.selectByPrimaryKey` | 遍历 ID 查询 |
| **订单查询（ID）** | ❌ 无 | `OrderServiceImpl.getById` | 遍历 ID 查询 |
| **部门查询（ID）** | ❌ 无 | `DeptServiceImpl` | 遍历 ID 查询 |
| **设备查询（ID）** | ❌ 无 | `DeviceServiceImpl` | 遍历 ID 查询 |

**攻击场景**：
1. 攻击者遍历 `/elder/{id}`、`/order/{id}` 等接口
2. 数据库无数据，不会缓存
3. 每次请求都穿透到数据库
4. 数据库压力增大

**修复建议**：

```java
// 方案 1：缓存空值（推荐）
public ElderVo selectByPrimaryKey(Long id) {
    String key = "elder:" + id;
    String json = redisTemplate.opsForValue().get(key);
    if (json != null) {
        if ("NULL".equals(json)) {
            return null;  // 缓存的空值
        }
        return JSONUtil.toBean(json, ElderVo.class);
    }
    Elder elder = elderMapper.selectByPrimaryKey(id);
    if (elder == null) {
        redisTemplate.opsForValue().set(key, "NULL", 5, TimeUnit.MINUTES);  // 缓存空值 5 分钟
        return null;
    }
    redisTemplate.opsForValue().set(key, JSONUtil.toJsonStr(elder), 10, TimeUnit.MINUTES);
    return BeanUtil.toBean(elder, ElderVo.class);
}

// 方案 2：布隆过滤器（高性能）
@PostConstruct
public void initBloomFilter() {
    BloomFilter<Long> filter = BloomFilter.create(Funnels.longFunnel(), 100000, 0.01);
    List<Long> ids = elderMapper.selectAllIds();
    ids.forEach(filter::put);
}

public ElderVo selectByPrimaryKey(Long id) {
    if (!filter.mightContain(id)) {
        return null;  // 一定不存在
    }
    // ... 查询逻辑
}
```

### 4.2 缓存击穿防护（❌ 缺失）

**定义**：热点 Key 过期，大量请求同时穿透到数据库。

**审计结果**：

| 热点场景 | 是否防护 | 文件 | 风险 |
|---|---|---|---|
| **部门树** | ❌ 无 | `DeptServiceImpl.deptTreeVo` | 首页加载热点 |
| **菜单结果** | ❌ 无 | `ResourceServiceImpl.menus` | 每次导航热点 |
| **设备数据** | ❌ 无 | `RoomServiceImpl.getRoomsWithDeviceByFloorId` | 监控页面热点 |

**修复建议**：

```java
// 方案 1：互斥锁（推荐）
public TreeVo deptTreeVo() {
    String key = "dept:tree";
    String json = redisTemplate.opsForValue().get(key);
    if (json != null) {
        return JSONUtil.toBean(json, TreeVo.class);
    }
    // 获取分布式锁
    String lockKey = "lock:dept:tree";
    boolean locked = false;
    try {
        locked = redisTemplate.opsForValue().setIfAbsent(lockKey, "1", 5, TimeUnit.SECONDS);
        if (locked) {
            // 双重检查
            json = redisTemplate.opsForValue().get(key);
            if (json != null) {
                return JSONUtil.toBean(json, TreeVo.class);
            }
            // 查询数据库
            TreeVo tree = queryDeptTreeFromDB();
            redisTemplate.opsForValue().set(key, JSONUtil.toJsonStr(tree), 10, TimeUnit.MINUTES);
            return tree;
        }
        // 未获取锁，等待后重试
        Thread.sleep(50);
        return deptTreeVo();
    } finally {
        if (locked) {
            redisTemplate.delete(lockKey);
        }
    }
}

// 方案 2：逻辑过期（无阻塞）
public TreeVo deptTreeVo() {
    String key = "dept:tree";
    String json = redisTemplate.opsForValue().get(key);
    if (json != null) {
        TreeVo tree = JSONUtil.toBean(json, TreeVo.class);
        if (tree.getExpireTime().isAfter(LocalDateTime.now())) {
            return tree;  // 未过期
        }
        // 逻辑过期，异步刷新
        CompletableFuture.runAsync(() -> refreshDeptTree());
        return tree;  // 返回旧数据
    }
    // 缓存不存在，查询数据库并设置逻辑过期时间
    return queryAndCacheDeptTree();
}
```

### 4.3 缓存雪崩防护（❌ 缺失）

**定义**：大量 Key 同时过期，请求全部穿透到数据库。

**审计结果**：

| 场景 | 是否防护 | 文件 | 风险 |
|---|---|---|---|
| **部门缓存** | ❌ 无 | `DeptServiceImpl` | 同时过期 |
| **JWT Token** | ✅ 有 | `LoginServiceImpl` | TTL 固定 |
| **告警沉默** | ✅ 有 | `AmqpClient` | TTL 动态 |

**修复建议**：

```java
// 方案 1：随机 TTL
int ttl = 600 + ThreadLocalRandom.current().nextInt(120);  // 600-720 秒
redisTemplate.opsForValue().set(key, value, ttl, TimeUnit.SECONDS);

// 方案 2：分级 TTL
// 基础 TTL + 随机偏移
int baseTtl = 3600;  // 1 小时
int randomOffset = ThreadLocalRandom.current().nextInt(1800);  // 0-30 分钟
redisTemplate.opsForValue().set(key, value, baseTtl + randomOffset, TimeUnit.SECONDS);
```

---

## 五、N+1 查询问题审计

### 5.1 RoomServiceImpl 设备数据查询（🔴 高风险）

**文件**：`RoomServiceImpl.java:146-189`

**问题**：

```java
// RoomServiceImpl.java:153-166 - N+1 查询
devices.forEach(deviceVo -> {
    // 每个设备一次 Redis 查询
    String deviceLastDataJson = (String) redisTemplate.opsForHash().get("deviceLastData", deviceVo.getDeviceId());
    // ...
});

// RoomServiceImpl.java:172-186 - N+1 查询
deviceVos.forEach(deviceVo -> {
    // 每个设备一次 Redis 查询
    String deviceLastDataJson = (String) redisTemplate.opsForHash().get(Constants.DEVICE_LASTDATA_CACHE_KEY, deviceVo.getDeviceId());
    // ...
});
```

**问题分析**：
- 假设 100 个房间，每个房间 10 个设备
- 总查询次数：100 × 10 = 1000 次 Redis GET
- 网络往返 1000 次，性能极差

**修复建议**：

```java
// 方案 1：Pipeline 批量查询（推荐）
List<String> deviceIds = devices.stream()
    .map(DeviceVo::getDeviceId)
    .collect(Collectors.toList());

List<String> dataList = redisTemplate.executePipelined((RedisCallback<String>) connection -> {
    deviceIds.forEach(id -> connection.hGet(Constants.DEVICE_LASTDATA_CACHE_KEY.getBytes(), id.getBytes()));
    return null;
});

// 方案 2：Hash 全量读取（小数据量）
Map<Object, Object> allData = redisTemplate.opsForHash().entries(Constants.DEVICE_LASTDATA_CACHE_KEY);

// 方案 3：使用 String + multiGet
List<String> keys = deviceIds.stream()
    .map(id -> "device:last:" + id)
    .collect(Collectors.toList());
List<String> dataList = redisTemplate.opsForValue().multiGet(keys);
```

### 5.2 其他 N+1 场景（已在第23轮覆盖）

---

## 六、缓存 Key 设计规范审计

### 6.1 Key 命名规范

| 规范 | 符合度 | 示例 |
|---|---|---|
| **业务前缀** | ✅ 符合 | `user:jwt-token:`、`dept:list` |
| **冒号分隔** | ✅ 符合 | `user:user-token:` |
| **无空格** | ✅ 符合 | `deviceLastData` |
| **长度适中** | ✅ 符合 | `trading:lock:refund_pay` |

### 6.2 Key 设计问题

| # | 问题 | 文件 | 建议 |
|---|---|---|---|
| 1 | **Key 硬编码** | `RoomServiceImpl.java:155` 硬编码 `"deviceLastData"` | 使用 `Constants.DEVICE_LASTDATA_CACHE_KEY` |
| 2 | **Key 含动态参数** | `AmqpClient.java:316` `alertRule.getId() + "_" + deviceId + "_" + key + "_silent"` | ✅ 合理 |
| 3 | **Key 使用 hashCode** | `DeptServiceImpl.java:131` `#deptDto.hashCode()` | 可能哈希碰撞，建议用 `toString()` |

### 6.3 TTL 管理策略

| 场景 | TTL | 是否合理 | 文件 |
|---|---|---|---|
| **JWT Token** | 1 小时 | ✅ 合理 | `LoginServiceImpl` |
| **告警沉默** | 动态（默认 5 分钟） | ✅ 合理 | `AmqpClient` |
| **设备数据** | **无 TTL** | ❌ 不合理 | `AmqpClient` |
| **部门缓存** | **无 TTL** | ⚠️ 依赖 `@CacheEvict` | `DeptServiceImpl` |
| **编码自增** | 5 秒 | ✅ 合理 | `CodeUtil` |
| **本地缓存** | 2 秒 | ✅ 合理 | `JwtAuthorizationManager` |

---

## 七、Redis 连接池与性能配置审计

### 7.1 Redis 连接池配置（⚠️ 缺失）

**文件**：`application.yml:33-36`

```yaml
spring:
  redis:
    host: 172.168.20.222
    port: 6379
    password: 123456
    # ← 缺少连接池配置
```

**问题**：
- ❌ 未配置连接池大小
- ❌ 未配置超时时间
- ❌ 未配置客户端名称

**修复建议**：

```yaml
spring:
  redis:
    host: ${REDIS_HOST:127.0.0.1}
    port: ${REDIS_PORT:6379}
    password: ${REDIS_PASSWORD:}
    timeout: 3000ms
    lettuce:
      pool:
        max-active: 20
        max-idle: 10
        min-idle: 5
        max-wait: 2000ms
      cluster:
        refresh:
          adaptive: true
          period: 30s
```

### 7.2 RedisTemplate 配置（⚠️ 缺失）

**问题**：
- ❌ 未自定义 `RedisTemplate` Bean
- ❌ 未配置序列化方式
- ❌ 未配置连接工厂

**修复建议**：

```java
@Configuration
public class RedisConfig {

    @Bean
    public RedisTemplate<String, Object> redisTemplate(RedisConnectionFactory factory) {
        RedisTemplate<String, Object> template = new RedisTemplate<>();
        template.setConnectionFactory(factory);
        
        // 使用 String 序列化 Key
        template.setKeySerializer(new StringRedisSerializer());
        template.setHashKeySerializer(new StringRedisSerializer());
        
        // 使用 JSON 序列化 Value
        Jackson2JsonRedisSerializer<Object> serializer = new Jackson2JsonRedisSerializer<>(Object.class);
        ObjectMapper mapper = new ObjectMapper();
        mapper.activateDefaultTyping(LaissezFaireSubTypeValidator.instance, ObjectMapper.DefaultTyping.NON_FINAL);
        serializer.setObjectMapper(mapper);
        
        template.setValueSerializer(serializer);
        template.setHashValueSerializer(serializer);
        
        template.afterPropertiesSet();
        return template;
    }
}
```

---

## 八、缓存预热与冷启动审计

### 8.1 缓存预热机制（❌ 缺失）

**问题**：
- ❌ 无缓存预热机制
- ❌ 冷启动时大量请求穿透到数据库
- ❌ 部门树、菜单等热点数据无预热

**修复建议**：

```java
@Component
public class CacheWarmUp implements ApplicationRunner {

    @Autowired
    private DeptService deptService;
    
    @Autowired
    private ResourceService resourceService;

    @Override
    public void run(ApplicationArguments args) {
        // 预热部门树
        deptService.deptTreeVo();
        
        // 预热菜单（所有管理员）
        List<Long> adminIds = getAdminIds();
        adminIds.forEach(id -> {
            UserThreadLocal.setMgtUserId(id);
            resourceService.menus();
        });
    }
}
```

### 8.2 定时清理机制（✅ 部分覆盖）

**已有清理**：
- ✅ `DeviceDataClearJob` - 清理设备上报数据

**缺失清理**：
- ❌ 设备最新数据 Hash（无 TTL）
- ❌ 过期 JWT Token（依赖 TTL 自动过期）
- ❌ 过期告警沉默缓存（依赖 TTL 自动过期）

---

## 九、总结

### 9.1 发现项汇总

| 级别 | 问题 | 文件 | 风险 |
|---|---|---|---|
| 🔴 P1 | 设备数据 Hash 无 TTL，内存无限增长 | `AmqpClient.java:224` | Redis OOM |
| 🔴 P1 | RoomServiceImpl N+1 查询（1000+ 次 Redis GET） | `RoomServiceImpl.java:155,174` | 性能灾难 |
| ⚠️ P2 | 缓存穿透无防护（遍历 ID 查询） | ElderServiceImpl/OrderServiceImpl 等 | 数据库压力 |
| ⚠️ P2 | 缓存击穿无防护（热点 Key 过期） | DeptServiceImpl/ResourceServiceImpl | 数据库瞬时压力 |
| ⚠️ P2 | 缓存雪崩无防护（大量 Key 同时过期） | DeptServiceImpl | 数据库压力 |
| ⚠️ P2 | Redis 连接池未配置 | `application.yml` | 连接耗尽 |
| ⚠️ P2 | RedisTemplate 未自定义配置 | 全局 | 序列化不统一 |
| ⚠️ P2 | 缓存 Key 硬编码 | `RoomServiceImpl.java:155` | 维护困难 |
| ⚠️ P2 | 缓存 Key 使用 hashCode | `DeptServiceImpl.java:131` | 哈希碰撞 |
| ⚠️ P2 | 无缓存预热机制 | 全局 | 冷启动穿透 |
| ⚠️ P2 | 无随机 TTL | DeptServiceImpl 等 | 缓存雪崩风险 |
| — | JWT 本地缓存设计优秀 | `JwtAuthorizationManager.java` | ✅ LRU + TTL |
| — | 菜单本地缓存设计优秀 | `ResourceServiceImpl.java` | ✅ 仅缓存成功结果 |
| — | 部门缓存一致性设计优秀 | `DeptServiceImpl.java` | ✅ @CacheEvict |
| — | 告警沉默周期设计优秀 | `AmqpClient.java` | ✅ 安全解析 + 默认值 |
| — | 双 Key 会话设计优秀 | `LoginServiceImpl.java` | ✅ 踢人校验 |

### 9.2 缓存使用检查清单

| 测试项 | 结果 | 说明 |
|---|---|---|
| **缓存穿透防护** | ❌ 失败 | 无空值缓存/布隆过滤器 |
| **缓存击穿防护** | ❌ 失败 | 无互斥锁/逻辑过期 |
| **缓存雪崩防护** | ❌ 失败 | 无随机 TTL |
| **缓存一致性** | ⚠️ 部分 | 部门缓存有 @CacheEvict，其他无 |
| **TTL 管理** | ⚠️ 部分 | 设备数据无 TTL |
| **N+1 查询** | ❌ 失败 | RoomServiceImpl 1000+ 次查询 |
| **Key 命名规范** | ✅ 通过 | 业务前缀 + 冒号分隔 |
| **连接池配置** | ❌ 失败 | 未配置 |
| **缓存预热** | ❌ 失败 | 无预热机制 |

---

## 十、缓存优化建议

### 10.1 立即（部署前必须）

- [ ] **设备数据 Hash 添加 TTL**：定期清理或改用 String + TTL
- [ ] **RoomServiceImpl N+1 修复**：使用 Pipeline 批量查询
- [ ] **Redis 连接池配置**：配置 `max-active`、`max-wait`、`timeout`
- [ ] **RedisTemplate 自定义配置**：统一序列化方式

### 10.2 短期（1-2 周）

- [ ] **缓存穿透防护**：为高频查询添加空值缓存
- [ ] **缓存击穿防护**：为热点 Key 添加互斥锁
- [ ] **缓存雪崩防护**：添加随机 TTL（基础 TTL + 随机偏移）
- [ ] **缓存 Key 硬编码修复**：统一使用常量
- [ ] **Key 使用 hashCode 修复**：改用 `toString()`

### 10.3 中期（1-2 月）

- [ ] **缓存预热机制**：启动时预热热点数据
- [ ] **布隆过滤器**：为高频查询添加布隆过滤器
- [ ] **缓存监控**：接入 Redis 监控（内存、命中率、慢查询）
- [ ] **缓存分级**：热点数据使用本地缓存，冷数据使用 Redis

### 10.4 长期（2-3 月）

- [ ] **Redis 集群**：主从 + 哨兵/Cluster
- [ ] **缓存治理平台**：可视化缓存管理
- [ ] **智能 TTL**：根据访问频率动态调整 TTL

---

_本轮审查方式：Redis 使用场景全量扫描 + 缓存穿透/击穿/雪崩防护评估 + N+1 查询分析 + 缓存一致性审计 + Key 设计规范检查 + TTL 管理策略分析。_
