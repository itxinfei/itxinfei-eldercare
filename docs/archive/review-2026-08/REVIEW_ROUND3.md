# 第三轮审查结果（安全机制 + 支付模块 + Dashboard 假数据确认）

> 本轮重点：权限/安全实现机制深度审查；支付模块（Trading/Refund）代码质量；Dashboard 假数据验证；护理任务状态机。

---

## 一、安全机制审查

### 1.1 无 @PreAuthorize 注解（架构级观察，非缺陷）

**搜索结果**：整个项目（`*.java`）中未找到任何 `@PreAuthorize`、`@Secured`、`@RolesAllowed` 注解。

**结论**：项目采用**编程式安全**而非声明式安全：
- 数据权限：`DataScopeAspect`（查询）+ `DataScopeAuthHelper`（写操作）
- 水平越权防护：`ElderOwnershipGuard.assertOwns()`、`assertMemberOwnsElder()`、`assertOwnedByCurrentMember()`
- 用户身份：`UserThreadLocal` 存储登录态

**评估**：
- ✅ 功能等效，且更灵活（可按部门/角色/自定义粒度）
- ✅ `DataScopeAuthHelper` 实现完整（ALL/CUSTOM/DEPT/DEPT_AND_CHILD/SELF 五种范围）
- ⚠️ 安全规则分散在代码中，不如 `@PreAuthorize` 可审计
- ⚠️ 新增接口时需开发者主动调用防护方法，易遗漏

**建议**：在关键写操作（订单取消、账单取消、退住清算）上叠加 `@PreAuthorize` 作为纵深防御。

---

### 1.2 DataScope SQL 注入风险（低风险，已控制）

**文件**：
- `zzyl-security/src/main/resources/mapper/UserMapper.xml:82`
- `zzyl-security/src/main/resources/mapper/PostMapper.xml:134, 157`
- `zzyl-service/src/main/resources/mapper/LeaveMapper.xml:64`
- `zzyl-service/src/main/resources/mapper/RetreatMapper.xml:100`

```xml
and ${userDto.params.dataScope}
```

**风险分析**：
- `${}` 是 MyBatis 字符串替换（非预参数化），理论上存在 SQL 注入
- **但**：`dataScope` 值由 `DataScopeAspect` 切面生成，来源是 `role.getDataScope()`（枚举值：0/1/2/3/4）
- 切面根据枚举值拼接**固定的 SQL 片段**（如 `dept_no = 'xxx'`、`dept_no IN (...)`）
- 用户输入无法直接控制该字段

**结论**：风险可控。`DataScopeAuthHelper.java:82` 的 `getDataScope()` 返回值来自数据库配置，非用户输入。

**建议**：在 XML 中增加 `<if test="dataScope != null and dataScope != ''">` 包裹（UserMapper.xml 已做，其他文件已做）。

---

## 二、支付模块（zzyl-pay）审查

### 2.1 TradingServiceImpl（✅ 简洁清晰）

**文件**：`zzyl-pay/src/main/java/com/zzyl/service/impl/TradingServiceImpl.java`

- 方法：`findTradByTradingOrderNo`、`findTradByProductOrderNo`、`findListByTradingState`、`saveOrUpdate`
- `findListByTradingState` 使用 `NumberUtil.max(count, 10)` 防止全量查询
- 纯委托 Mapper，无业务逻辑，无问题

---

### 2.2 RefundRecordServiceImpl（✅ 有修复记录）

**文件**：`zzyl-pay/src/main/java/com/zzyl/service/impl/RefundRecordServiceImpl.java`

- **已修复**：`findRefundRecordByProductOrderNoAndSending` 方法（第 98-100 行注释说明）
  - 原实现恒返回 `null`，导致退款幂等校验失效
  - 现改为查询 `SENDING` 状态（退款中）记录，防止并发/重复退款
- 其他方法为纯委托 Mapper，无问题

---

## 三、订单模块（OrderServiceImpl）审查

### 3.1 IDOR 防护（✅ 已修复）

**文件**：`zzyl-service/src/main/java/com\zzyl\service\impl\OrderServiceImpl.java`

| 方法 | 防护 |
|---|---|
| `createOrder` | `elderOwnershipGuard.assertOwns(orderDto.getElderId())` |
| `cancelOrder` | `assertOwnedByCurrentMember(order1)` |
| `doOrder(Long)` | `assertOwnedByCurrentMember(order)` |
| `getOrderById` | `assertOwnedByCurrentMember(order)` |

**结论**：所有写操作和敏感查询都有归属校验，IDOR 风险已闭环。

---

### 3.2 取消订单事务边界（P2，待观察）

**文件**：`OrderServiceImpl.java:161-191`

```java
public OrderVo cancelOrder(Long orderId, String reason, Integer createType) {
    // ... 查询 + 校验
    orderMapper.updateByPrimaryKeySelective(order);         // 1. 更新订单状态
    billService.updateBytradingOrderNoSelective(billDto);   // 2. 更新账单状态
    wechatWapPayHandler.closeTrading(tradingVo);            // 3. 调用微信关闭交易
    return BeanUtil.toBean(order1, OrderVo.class);
}
```

**问题**：
- 方法未加 `@Transactional`
- 步骤 1/2 是数据库操作，步骤 3 是外部 HTTP 调用
- 如果步骤 3 失败，订单和账单已关闭但未实际关闭微信交易（状态不一致）
- 如果步骤 2 失败，订单已关闭但账单未关闭

**修复建议**：
```java
@Transactional(rollbackFor = Exception.class)
public OrderVo cancelOrder(...) {
    orderMapper.updateByPrimaryKeySelective(order);
    billService.updateBytradingOrderNoSelective(billDto);
    // 外部调用放在事务外，或记录补偿任务
    try {
        wechatWapPayHandler.closeTrading(tradingVo);
    } catch (Exception e) {
        log.error("微信关单失败，记录补偿任务", e);
        // 插入补偿表，由定时任务重试
    }
}
```

---

## 四、Dashboard 假数据确认（P2，确认存在）

### 4.1 constants.ts 硬编码数据

**文件**：`zzyl-ui/project-zhyl-admin-vue3-java/src/pages/dashboard/base/constants.ts:17-60`

```ts
export const OLDMAN_NUM_A = {
  total: '643',        // ← 硬编码
  data: [
    { value: 21, name: '外出中' },   // ← 硬编码
    { value: 622, name: '在院中' }   // ← 硬编码
  ]
}
export const BED_NUM_A = {
  total: '812',        // ← 硬编码
  data: [
    { value: 169, name: '空闲中' },  // ← 硬编码
    { value: 643, name: '入住中' }   // ← 硬编码
  ]
}
```

**影响范围**：
- `OLDMAN_NUM_A/B/C`：老人数量（今日/本周/本月三套数据）
- `BED_NUM_A/B/C`：床位数量
- `BACKLOG_DATA_A/B/C`：待办事项列表
- `TODAY_NUM_A/B/C`、`WEEK_DATA`、`MONTH_NUM_*`：图表数据

**问题**：
- Dashboard 首页所有展示数据均为**写死的假数据**
- 与实际数据库数据完全脱节
- 给用户/决策者造成"系统已上线"的错觉，但实际无任何真实业务数据

**修复建议**：
1. 后端新增 `/dashboard/overview`、`/dashboard/trend` 等聚合接口
2. 前端 `constants.ts` 改为 API 调用 + loading 状态
3. 或至少在 Dashboard 页面标注"演示数据"避免误导

---

### 4.2 MiddleChart.vue 图表内存泄漏修复（✅ 已修复）

**文件**：`MiddleChart.vue:184-185`

```ts
const renderMonitorChart = () => {
  monitorChart?.dispose()  // ← 切换 tab 前释放旧实例
  ...
}
```

**结论**：TASK_PROGRESS 中"图表内存泄漏"已修复，切换 tab 前调用 `dispose()`。

---

## 五、护理任务模块（NursingTaskServiceImpl）审查

### 5.1 状态机校验（✅ 已修复）

**文件**：`NursingTaskServiceImpl.java:42-51, 119-189`

```java
private static final Integer NURSING_TASK_STATUS_PENDING = 1;
private static final Integer NURSING_TASK_STATUS_DONE = 2;
private static final Integer NURSING_TASK_STATUS_CANCELLED = 3;
```

| 方法 | 状态校验 |
|---|---|
| `cancelTask` | 仅 `PENDING` 可取消 |
| `rescheduleTask` | 仅 `PENDING` 可改期，且 `newTime` 非空 |
| `executeTask` | 仅 `PENDING` 可执行 |

**结论**：状态机完整，防止重复执行/取消、已完成任务被篡改。魔法值已抽取为常量。

---

## 六、总结

| 级别 | 问题 | 文件 | 状态 |
|---|---|---|---|
| P2 | 取消订单未加 @Transactional，外部调用在事务内 | `OrderServiceImpl.java:161` | 新发现 |
| P2 | Dashboard 首页全部假数据（643 老人、812 床位等写死） | `constants.ts:17-60` | 确认存在 |
| — | 无 @PreAuthorize（编程式安全，可接受） | 全局 | 架构观察 |
| — | DataScope ${} 注入（低风险，服务端枚举控制） | `UserMapper.xml:82` | 风险可控 |
| ✅ | 退款幂等校验已修复 | `RefundRecordServiceImpl.java:98` | 已修复 |
| ✅ | 订单 IDOR 防护已修复 | `OrderServiceImpl.java:99,167,207,226` | 已修复 |
| ✅ | 护理任务状态机校验已修复 | `NursingTaskServiceImpl.java:119-189` | 已修复 |
| ✅ | MiddleChart 图表内存泄漏已修复 | `MiddleChart.vue:185` | 已修复 |

---

_本轮审查方式：main agent 直接读取代码 + Grep 批量扫描；覆盖安全机制、支付模块、订单模块、护理任务模块、Dashboard 页面。_
