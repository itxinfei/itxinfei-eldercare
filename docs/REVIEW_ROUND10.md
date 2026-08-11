# 第十轮审查结果（uniapp 小程序端 + DataScope 数据权限 + 文件上传安全 + N+1 查询 + 日志规范）

> 本轮重点：uniapp 小程序端完整架构、DataScope 数据权限实现、文件上传安全机制、N+1 查询性能、日志脱敏规范。

---

## 一、uniapp 小程序端架构（✅ 良好）

### 1.1 页面结构

| 模块 | 页面 | 功能 |
|---|---|---|
| **首页** | `pages/index/index.vue` | 快捷菜单、热门服务、预约、访客弹窗 |
| **服务** | `pages/service/index.vue` | 服务列表、详情、订单核销、时间选择 |
| **家庭** | `pages/family/binding.vue` | 老人绑定、已绑定列表、助手 |
| **我的** | `pages/my/index.vue` | 个人中心、菜单列表 |
| **登录** | `pages/login/index.vue` | 微信快速登录（手机号授权） |
| **预约** | `subPages/appointment/` | 预约登记、预约列表、取消弹窗 |
| **订单** | `subPages/order/` | 订单列表、取消订单 |
| **合同** | `subPages/contract/` | 合同查看、PDF 预览 |
| **支付** | `subPages/pay/index.vue` | 支付页面 |
| **搜索** | `subPages/search/` | 搜索功能

### 1.2 组件复用

| 组件 | 用途 |
|---|---|
| `Navbar` | 顶部导航栏 |
| `EmptyPage` | 空状态页 |
| `NetFail` | 网络失败页 |
| `Operate` | 操作按钮组 |
| `uni-phone` | 手机号选择 |
| `uni-search` | 搜索框 |
| `uni-tab` | Tab 切换 |

### 1.3 登录流程（✅ 安全）

```javascript
// 微信快速登录
wx.login({
    success(res) {
        if (e.detail.errMsg === 'getPhoneNumber:ok') {
            login({
                code: res.code,
                phoneCode: e.detail.code,
                nickName: val.userInfo.nickName
            }).then(res => {
                uni.setStorageSync('token', res.data.token);
            })
        }
    }
})
```

**安全机制**：
- ✅ 使用微信 `code` + `phoneCode`（后端换 token）
- ✅ Token 存储在本地缓存
- ⚠️ 使用 `wx.login` 而非 `uni.login`（之前已记录，应改为 `uni.login` 以支持跨平台）

---

## 二、DataScope 数据权限实现（✅ 优秀）

### 2.1 双层防护

| 层级 | 组件 | 作用 |
|---|---|---|
| **查询层** | `DataScopeAspect` | 自动拼接 SQL 过滤（`${dataScope}`） |
| **写操作层** | `DataScopeAuthHelper` | 手动校验部门归属（防水平越权） |

### 2.2 DataScopeAuthHelper 权限模型

**文件**：`zzyl-security/src/main/java/com/zzyl/utils/DataScopeAuthHelper.java`

| 权限 | 常量 | 规则 |
|---|---|---|
| 全部 | `ALL (4)` | 超管或拥有 ALL 角色 |
| 自定义 | `CUSTOM (0)` | 角色在 `sys_role_dept` 中授权的部门集合 |
| 部门 | `DEPT (3)` | 仅当前部门（`dept_no` 相等） |
| 部门及子部门 | `DEPT_AND_CHILD (2)` | 当前部门及以下（`dept_no` 前缀匹配） |
| 本人 | `SELF (1)` | 仅本人创建（`create_by == 当前用户 id`） |

### 2.3 核心逻辑

```java
public boolean canManage(String targetDeptNo, Long targetCreateBy) {
    if (currentUser == null) return false;
    if (isAdmin()) return true;  // 超管直接放行
    
    List<RoleVo> roles = currentUser.getRoleList();
    for (RoleVo role : roles) {
        if (canManageByRole(role, targetDeptNo, targetCreateBy)) {
            return true;  // 任一角色有权限即可
        }
    }
    return false;
}
```

### 2.4 DEPT_AND_CHILD 前缀匹配

```java
if (DATA_SCOPE_DEPT_AND_CHILD.equals(dataScope)) {
    String parentNo = NoProcessing.processString(currentUser.getDeptNo());
    return targetDeptNo.equals(currentUser.getDeptNo())
            || targetDeptNo.startsWith(parentNo);  // 前缀匹配
}
```

### 2.5 评估

- ✅ 权限规则与 DataScopeAspect 完全一致
- ✅ 超管直接放行（性能优化）
- ✅ 任一角色有权限即可（灵活性）
- ✅ 前缀匹配实现部门层级（高效）
- ✅ 使用 `NoProcessing` 处理部门编号（规范化）

---

## 三、文件上传安全（✅ 优秀）

### 3.1 CommonController 安全机制

**文件**：`zzyl-web/src/main/java/com/zzyl/controller/CommonController.java`

| 安全机制 | 实现 | 防御目标 |
|---|---|---|
| **空校验** | `file.isEmpty()` | 空文件上传 |
| **大小限制** | `10MB` 上限 | 资源耗尽（图床滥用） |
| **扩展名白名单** | `.jpg/.jpeg/.png/.gif/.bmp` | 可执行文件上传 |
| **排除 SVG** | 注释说明 | 存储型 XSS |
| **内容校验** | `ImageIO.read()` | 伪装扩展名 |
| **UUID 重命名** | `UUID.randomUUID() + extension` | 路径遍历、文件名冲突 |
| **异常捕获** | try-with-resources | 资源泄漏 |

### 3.2 关键代码

```java
// 扩展名白名单（排除 svg/html/js）
private static final List<String> ALLOWED_IMAGE_EXTENSIONS =
        Arrays.asList(".jpg", ".jpeg", ".png", ".gif", ".bmp");

// 内容校验
try (InputStream inputStream = file.getInputStream()) {
    BufferedImage bufferedImage = ImageIO.read(inputStream);
    if (bufferedImage == null) {
        return ResponseResult.error("文件内容不是有效图片");
    }
}

// UUID 重命名
String fileName = UUID.randomUUID().toString() + extension;
```

### 3.3 评估

- ✅ 多层防护（扩展名 + 内容）
- ✅ 排除 SVG（防 XSS）
- ✅ UUID 重命名（防路径遍历）
- ✅ 大小限制（防 DoS）
- ✅ 异常处理完善
- ✅ 使用 `StorageService` 抽象（支持 OSS/本地切换）

---

## 四、RoomServiceImpl Redis N+1 查询（P2，性能）

### 4.1 问题描述

**文件**：`zzyl-service/src/main/java/com/zzyl/service\impl\RoomServiceImpl.java:146-189`

```java
@Override
public List<RoomVo> getRoomsWithDeviceByFloorId(Long floorId) {
    List<RoomVo> roomVos = roomMapper.selectByFloorIdWithDevice(floorId);
    return roomVos.stream().map(roomVo -> {
        List<DeviceVo> devices = roomVo.getDeviceVos();
        if (CollUtil.isNotEmpty(devices)) {
            devices.forEach(deviceVo -> {
                // ← 每个设备一次 Redis 查询
                String deviceLastDataJson = (String) redisTemplate.opsForHash()
                    .get("deviceLastData", deviceVo.getDeviceId());
                // ...
            });
        }
        roomVo.getBedVoList().forEach(bedVo -> {
            List<DeviceVo> deviceVos = bedVo.getDeviceVos();
            deviceVos.forEach(deviceVo -> {
                // ← 每个床位设备一次 Redis 查询
                String deviceLastDataJson = (String) redisTemplate.opsForHash()
                    .get(Constants.DEVICE_LASTDATA_CACHE_KEY, deviceVo.getDeviceId());
                // ...
            });
        });
        return roomVo;
    }).collect(Collectors.toList());
}
```

### 4.2 风险

- **Redis N+1**：楼层有 N 个房间，每个房间有 M 个设备，则产生 N×M 次 Redis 查询
- **网络开销**：每次 Redis 查询都有网络往返延迟
- **性能劣化**：楼层设备数量多时（如 100 个设备），响应时间线性增长

### 4.3 修复建议

**方案 A：使用 Redis Pipeline 批量查询**
```java
public List<RoomVo> getRoomsWithDeviceByFloorId(Long floorId) {
    List<RoomVo> roomVos = roomMapper.selectByFloorIdWithDevice(floorId);
    
    // 收集所有设备 ID
    List<String> allDeviceIds = roomVos.stream()
        .flatMap(roomVo -> Stream.concat(
            roomVo.getDeviceVos().stream(),
            roomVo.getBedVoList().stream()
                .flatMap(bedVo -> bedVo.getDeviceVos().stream())
        ))
        .map(DeviceVo::getDeviceId)
        .distinct()
        .collect(Collectors.toList());
    
    // 批量查询（Pipeline）
    List<Object> cachedDataList = redisTemplate.executePipelined(
        (RedisCallback<Object>) connection -> {
            allDeviceIds.forEach(deviceId ->
                connection.hGet(Constants.DEVICE_LASTDATA_CACHE_KEY.getBytes(),
                               deviceId.getBytes()));
            return null;
        }
    );
    
    // 构建 Map
    Map<String, String> deviceDataMap = new IntStream(0, allDeviceIds.size())
        .boxed()
        .collect(Collectors.toMap(
            allDeviceIds::get,
            i -> (String) cachedDataList.get(i)
        ));
    
    // 填充数据
    roomVos.forEach(roomVo -> fillDeviceData(roomVo, deviceDataMap));
    return roomVos;
}
```

**方案 B：Hash 全量读取**
```java
public List<RoomVo> getRoomsWithDeviceByFloorId(Long floorId) {
    List<RoomVo> roomVos = roomMapper.selectByFloorIdWithDevice(floorId);
    
    // 全量读取 Hash（一次性）
    Map<Object, Object> allDeviceData = redisTemplate.opsForHash()
        .entries(Constants.DEVICE_LASTDATA_CACHE_KEY);
    
    roomVos.forEach(roomVo -> {
        fillDeviceData(roomVo, allDeviceData);
    });
    return roomVos;
}
```

---

## 五、日志脱敏规范（✅ 优秀）

### 5.1 敏感信息检查

**搜索结果**：未发现日志中打印 `password`、`token`、`secret` 等敏感信息

### 5.2 WechatServiceImpl 日志脱敏（✅）

**文件**：`WechatServiceImpl.java:67`

```java
log.warn("获取微信 access_token 异常: {}", jsonObject.getStr("errmsg"));
```

- ✅ 仅打印错误信息，不打印 `access_token`、`session_key` 等敏感凭证

### 5.3 评估

- ✅ 无敏感信息泄露
- ✅ 异常堆栈仅记录到日志（不返回前端，见 Round 9 修复）
- ✅ 使用 SLF4J 参数化日志（性能优化）

---

## 六、总结

| 级别 | 问题 | 文件 | 状态 |
|---|---|---|---|
| P2 | RoomServiceImpl Redis N+1 查询 | `RoomServiceImpl.java:155,174` | 新发现 |
| — | uniapp 小程序端架构完整 | `project-zhyl-xcx-uniapp-java/` | ✅ |
| — | DataScopeAuthHelper 设计优秀 | `DataScopeAuthHelper.java` | ✅ |
| — | 文件上传安全机制完善 | `CommonController.java` | ✅ |
| ✅ | 日志脱敏规范 | `WechatServiceImpl.java` | ✅ |

---

## 七、十轮审查累计汇总

### 严重级别分布

| 级别 | 数量 | 关键项 |
|---|---|---|
| **P0** | 0 | 无 |
| **P1** | 3 | smartBed WebSocket 泄漏、request 重试失效、JWT 密钥待验证 |
| **P2** | 27 | 前端 mock/wx.login、后端重复代码、BigDecimal 弃用、明文密钥、Dashboard 假数据、取消订单事务、测试缺失、URL 未编码、组件重复、错误处理不一致、redis keys、CheckIn 校验、WS 广播、死代码、异常堆栈泄露、状态码不一致、日志重复、无 composables、RoomService N+1 |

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
| uniapp 小程序 | ⭐⭐⭐⭐⭐ | ⭐⭐⭐⭐⭐ | ⭐⭐⭐ |

---

_本轮审查方式：main agent 直接读取代码 + Grep 批量扫描 uniapp 目录、DataScope、文件上传、N+1 查询、日志脱敏。_
