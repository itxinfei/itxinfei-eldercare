# 第五轮审查结果（老人/余额/会员/设备/微信 + fastjson 审计）

> 本轮重点：老人服务插入逻辑、余额并发安全、会员绑定 IDOR 防护、设备数据处理、微信服务日志脱敏、fastjson 全量审计。

---

## 一、老人服务（ElderServiceImpl）审查

### 1.1 插入逻辑可疑（P2，新发现）

**文件**：`zzyl-service/src/main/java/com/zzyl/service\impl\ElderServiceImpl.java:53-67`

```java
@Transactional(rollbackFor = Exception.class)
public Elder insert(ElderDto elderDto) {
    Elder elder = BeanUtil.toBean(elderDto, Elder.class);
    elder.setStatus(4);
    elder.setRemark("0");
    ElderVo elderVo = selectByIdCardAndName(elderDto.getIdCardNo(), elderDto.getName());
    if (ObjectUtil.isNotEmpty(elderVo)) {
        int i = Integer.parseInt(elderVo.getRemark()) + 1;
        elder.setName(elder.getName() + i);      // ← 修改姓名
        elderVo.setRemark(i + "");
        Elder elder1 = BeanUtil.toBean(elderVo, Elder.class);
        elderMapper.updateByPrimaryKeySelective(elder1);  // ← 更新旧记录
    }
    elderMapper.insert(elder);
    return elder;
}
```

**问题**：
1. 当身份证号+姓名已存在时，新记录插入时会在姓名后追加数字（如 "张三" → "张三1"）
2. 同时更新旧记录的 `remark` 字段（计数器）
3. 这意味着**同一老人可能有多条记录**，违反数据一致性
4. 身份证号本应是唯一标识，不应允许重复插入

**风险**：
- 同一老人多条记录导致账单/护理/入住关联混乱
- 月度账单生成可能重复或遗漏
- 退住清算时余额计算异常

**修复建议**：
```java
@Transactional(rollbackFor = Exception.class)
public Elder insert(ElderDto elderDto) {
    // 身份证号唯一性校验
    ElderVo existing = selectByIdCard(elderDto.getIdCardNo());
    if (ObjectUtil.isNotEmpty(existing)) {
        throw new BaseException("该身份证号已存在，请勿重复录入");
    }
    Elder elder = BeanUtil.toBean(elderDto, Elder.class);
    elder.setStatus(4);
    elderMapper.insert(elder);
    return elder;
}
```

---

## 二、余额服务（BalanceServiceImpl）审查

### 2.1 并发安全设计（✅ 良好）

**文件**：`zzyl-service/src/main/java/com\zzyl\service\impl\BalanceServiceImpl.java:54-77`

**亮点**：
- **查-插竞态处理**：`id` 为空时先查后插，撞唯一索引（`uk_elder_id`）时捕获 `DuplicateKeyException` 回退到更新
- **更新安全**：使用 `updateByPrimaryKeySelective`（仅更新非空字段），避免把 `deposit_amount` 覆盖成 null
- **极端情况兜底**：唯一索引未创建时直接抛出，避免静默丢数据

**无问题发现**。

---

## 三、会员绑定服务（MemberElderServiceImpl）审查

### 3.1 IDOR 防护（✅ 良好）

**文件**：`zzyl-service/src/main/java/com\zzyl\service\impl\MemberElderServiceImpl.java:43-71`

**亮点**：
- **显式判重**：先查询当前会员已绑定列表，避免重复绑定
- **唯一索引兜底**：并发场景下 `DuplicateKeyException` 转为业务异常
- **身份校验**：使用 `UserThreadLocal.getUserId()` 确保是当前会员本人操作

**无问题发现**。

---

## 四、设备数据服务（DeviceDataServiceImpl）审查

### 4.1 fastjson 使用 + 硬编码状态（P2）

**文件**：`zzyl-service/src/main/java/com\zzyl\service\impl\DeviceDataServiceImpl.java`

**问题**：
1. **fastjson 依赖**：使用 `com.alibaba.fastjson.JSON` 解析用户上下文（第 6 行、第 66 行），存在已知 CVE 风险
2. **硬编码状态**：`deviceData.setStatus("3")`（第 71 行）应抽取为常量

**修复建议**：
```java
private static final String DEVICE_DATA_STATUS_PROCESSED = "3";

// 使用 hutool-json 替代 fastjson
User user = JSONUtil.parseObj(subject, User.class);
```

---

## 五、微信服务（WechatServiceImpl）审查

### 5.1 日志脱敏（✅ 良好）

**文件**：`zzyl-service/src/main/java/com\zzyl\service\impl\WechatServiceImpl.java`

**亮点**：
- **配置外置**：`@Value("${zzyl.wechat.appId}")` / `@Value("${zzyl.wechat.appSecret}")`
- **日志脱敏**：不打印 `session_key`、`openid`、`access_token` 等敏感凭证，仅记录错误信息（第 47 行、第 64 行注释说明）
- **使用 hutool**：`HttpUtil.get` + `JSONUtil.parseObj`，无 fastjson 依赖

**无问题发现**。

---

## 六、fastjson 全量审计

### 6.1 使用位置清单

| 文件 | 行号 | 用途 | 风险 |
|---|---|---|---|
| `JwtAuthorizationManager.java` | 4, 5, 152 | 解析用户上下文 | 高（安全框架） |
| `UserThreadLocal.java` | 4, 92 | 解析用户上下文 | 高（全局工具） |
| `WechatWapPayHandler.java` | 7, 95 | 微信下单响应 | 中 |
| `WechatCommonPayHandler.java` | 4, 108, 244, 284, 328 | 微信交易查询/退款/关闭 | 中 |
| `DeviceDataServiceImpl.java` | 6, 66 | 解析用户上下文 | 中 |
| `IoTDeviceTest.java` | 3, 42 | 测试代码 | 低 |

### 6.2 风险评估

- **高**：安全框架和全局工具类使用 fastjson，影响面广
- **中**：支付和 IoT 模块使用，涉及外部数据解析
- **已知**：项目因离线环境限制，fastjson 保持在 1.2.83（未升级到 1.2.84）

### 6.3 修复建议

1. **联网后升级**：升级至 fastjson 1.2.84 或 2.x（需验证兼容性）
2. **长期替换**：
   - `JwtAuthorizationManager` / `UserThreadLocal` → 使用 hutool-json 或 jackson
   - 支付模块 → 使用微信官方 SDK 或 spring-boot-starter-web 内置 jackson

---

## 七、总结

| 级别 | 问题 | 文件 | 状态 |
|---|---|---|---|
| P2 | 老人插入逻辑可疑（同名时修改姓名+更新旧记录） | `ElderServiceImpl.java:53` | 新发现 |
| P2 | DeviceDataServiceImpl 使用 fastjson + 硬编码状态 | `DeviceDataServiceImpl.java:6,71` | 新发现 |
| — | BalanceServiceImpl 并发安全设计良好 | `BalanceServiceImpl.java:54` | ✅ |
| — | MemberElderServiceImpl IDOR 防护完整 | `MemberElderServiceImpl.java:43` | ✅ |
| — | WechatServiceImpl 日志脱敏良好 | `WechatServiceImpl.java:47,64` | ✅ |
| ⚠️ | fastjson 仍在 6 处使用（已知 CVE 风险） | 多个文件 | 待升级 |

---

_本轮审查方式：main agent 直接读取代码 + Grep 全量扫描 fastjson 使用。_
