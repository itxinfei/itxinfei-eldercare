# 第十一轮审查结果（核心业务流程完整性 + 状态机一致性 + 业务规则校验 + 余额与押金管理）

> 本轮重点：充值/支付/退款链路完整性、入住/请假/退住状态机、余额并发安全、预交款管理、业务规则校验。

---

## 一、老人状态使用魔法数字（P2，可维护性）

### 1.1 问题描述

**文件**：多个 Service 使用魔法数字表示老人状态

| 魔法数字 | 含义 | 使用位置 |
|---|---|---|
| 1 | 待申请/在院（可申请入住） | LeaveServiceImpl:100, MemberElderServiceImpl:46 |
| 2 | 请假中 | LeaveServiceImpl:105,146,324 |
| 3 | 退住中 | BillServiceImpl:961, OrderServiceImpl:105 |
| 4 | 在院 | ElderServiceImpl:55 |
| 5 | 未入住（可申请入住） | CheckInServiceImpl:85, OrderServiceImpl:108 |

### 1.2 典型问题代码

**CheckInServiceImpl.java:85**
```java
if (elderVo != null && checkInDto.getId() == null && !elderVo.getStatus().equals(5)) {
    return ResponseResult.error(checkInDto.getElderDto().getName() + "已经发起了申请入住");
}
```

**BillServiceImpl.java:961**
```java
boolean retreated = Integer.valueOf(3).equals(elderVo.getStatus());
```

**LeaveServiceImpl.java:105**
```java
Elder elder = new Elder();
elder.setId(leave.getElderId());
elder.setStatus(2);  // ← 魔法数字
elderMapper.updateByPrimaryKeySelective(elder);
```

### 1.3 风险

- **可读性差**：`elder.setStatus(2)` 无法直观看出含义
- **易错**：不同开发者可能对数字含义理解不一致
- **维护成本高**：状态含义变更需全局搜索替换

### 1.4 修复建议

**抽取为枚举**：
```java
package com.zzyl.enums;

/**
 * 老人状态枚举
 */
public enum ElderStatus {
    /**
     * 待申请/在院（可申请入住）
     */
    PENDING_APPLY(1, "待申请"),
    /**
     * 请假中
     */
    ON_LEAVE(2, "请假中"),
    /**
     * 退住中
     */
    RETREATING(3, "退住中"),
    /**
     * 在院
     */
    IN_NURSING_HOME(4, "在院"),
    /**
     * 未入住（可申请入住）
     */
    NOT_ADMITTED(5, "未入住");

    private final Integer code;
    private final String name;

    ElderStatus(Integer code, String name) {
        this.code = code;
        this.name = name;
    }

    public Integer getCode() { return code; }
    public String getName() { return name; }

    public static ElderStatus lookup(Integer code) {
        for (ElderStatus status : values()) {
            if (status.code.equals(code)) return status;
        }
        return null;
    }
}
```

**使用枚举**：
```java
// 之前
if (!elderVo.getStatus().equals(5)) { ... }
elder.setStatus(2);

// 之后
if (!ElderStatus.NOT_ADMITTED.getCode().equals(elderVo.getStatus())) { ... }
elder.setStatus(ElderStatus.ON_LEAVE.getCode());
```

---

## 二、请假时间冲突检测缺失（P2，业务规则）

### 2.1 问题描述

**文件**：`LeaveServiceImpl.java:77-148`

`createLeave` 方法仅验证"是否已在请假中"（`selectByElderId`），但未检测**时间段重叠**。

### 2.2 风险

- 同一老人可能提交多个请假单，时间段重叠
- 例如：
  - 请假单 A：2026-08-01 ~ 2026-08-10
  - 请假单 B：2026-08-05 ~ 2026-08-15（重叠）
- 导致老人状态混乱、护理任务排期冲突

### 2.3 修复建议

**添加时间段冲突检测**：
```java
@Transactional(rollbackFor = Exception.class)
public ResponseResult createLeave(Leave leave) {
    Long elderId = leave.getElderId();
    
    // 1. 验证是否已在请假中
    Leave dbLeave = leaveMapper.selectByElderId(elderId);
    if (dbLeave != null && leave.getFlowStatus() == null) {
        return ResponseResult.error(dbLeave.getName() + "已发起请假申请");
    }
    
    // 2. 验证时间段冲突（新增）
    List<Leave> activeLeaves = leaveMapper.selectActiveByElderId(elderId);
    for (Leave activeLeave : activeLeaves) {
        if (isTimeOverlap(
                leave.getLeaveStartTime(), leave.getLeaveEndTime(),
                activeLeave.getLeaveStartTime(), activeLeave.getLeaveEndTime())) {
            return ResponseResult.error("请假时间与已有请假单重叠：" 
                + activeLeave.getLeaveStartTime() + " ~ " + activeLeave.getLeaveEndTime());
        }
    }
    
    // ... 原有逻辑
}

/**
 * 判断两个时间段是否重叠
 */
private boolean isTimeOverlap(LocalTime start1, LocalTime end1,
                               LocalTime start2, LocalTime end2) {
    return start1.isBefore(end2) && start2.isBefore(end1);
}
```

**Mapper 查询**：
```java
@Select("SELECT * FROM leave WHERE elder_id = #{elderId} " +
        "AND status = 1 " +  // 申请中
        "AND leave_end_time > NOW()")  // 未结束
List<Leave> selectActiveByElderId(@Param("elderId") Long elderId);
```

---

## 三、BalanceServiceImpl 并发安全（✅ 优秀）

### 3.1 查-插竞态处理

**文件**：`BalanceServiceImpl.java:55-77`

```java
@Override
public void save(Balance balance) {
    if (balance.getId() == null) {
        Balance exists = balanceMapper.selectByElderId(balance.getElderId());
        if (ObjectUtil.isEmpty(exists)) {
            try {
                balanceMapper.insertSelective(balance);
                return;
            } catch (DuplicateKeyException e) {
                // 并发场景下其他线程已先插入，回退到查询已有记录再更新
                exists = balanceMapper.selectByElderId(balance.getElderId());
                if (ObjectUtil.isEmpty(exists)) {
                    throw e;  // 极端情况仍查不到，直接抛出
                }
            }
        }
        balance.setId(exists.getId());
    }
    balanceMapper.updateByPrimaryKeySelective(balance);
}
```

### 3.2 原子增减

**文件**：`BalanceServiceImpl.java:138-140`

```java
@Override
public void incrementPrepaid(Long elderId, BigDecimal amount) {
    // SQL 级别原子增减，避免并发丢失更新
    balanceMapper.incrementPrepaid(elderId, amount);
}
```

**SQL**：
```sql
UPDATE balance 
SET prepaid_balance = prepaid_balance + #{amount}
WHERE elder_id = #{elderId}
```

### 3.3 评估

- ✅ 查-插竞态处理（DuplicateKeyException 兜底）
- ✅ 唯一索引兜底（uk_elder_id）
- ✅ updateByPrimaryKeySelective 防覆盖 null
- ✅ 原子增减（SQL 级别，避免并发丢失更新）
- ✅ 极端情况处理（唯一索引未创建时抛出异常）

---

## 四、BillServiceImpl 核心方法设计（✅ 优秀）

### 4.1 createMonthBill（月度账单生成）

**文件**：`BillServiceImpl.java:114-179`

| 机制 | 实现 | 防御目标 |
|---|---|---|
| **事务保护** | `@Transactional` | 余额扣减 + 账单插入原子性 |
| **幂等检查** | `selectByElderAndMonth` | 防止重复生成 |
| **入住期限校验** | `costEndTime.isBefore(firstDayOfMonth)` | 超出入住期限拒绝 |
| **天数计算** | `ChronoUnit.DAYS.between()` | 跨月/跨年准确计算 |
| **空值兜底** | `BillAmountCalc.nullToZero()` | 防止 NPE |
| **负数保护** | `if (i <= 0) throw` | 开始时间晚于结束时间拒绝 |

### 4.2 cancelById（账单取消）

**文件**：`BillServiceImpl.java:402-419`

```java
@Override
@Transactional(rollbackFor = Exception.class)
public int cancelById(BillDto billDto) {
    Bill exist = billMapper.selectByPrimaryKey(billDto.getId());
    if (ObjectUtil.isEmpty(exist)) {
        throw new BaseException("账单不存在");
    }
    // 仅未支付账单可取消
    if (!BillStatus.UN_PAY.getOrdinal().equals(exist.getTransactionStatus())) {
        throw new BaseException("仅未支付账单可取消");
    }
    nursingTaskMapper.updateByBillNoSelective(Lists.newArrayList(exist.getBillNo()));
    Bill cancelBill = new Bill();
    cancelBill.setId(exist.getId());
    cancelBill.setTransactionStatus(BillStatus.CLOSE.getOrdinal());
    return billMapper.updateByPrimaryKey(cancelBill);
}
```

**安全机制**：
- ✅ 状态校验（仅 UN_PAY 可取消）
- ✅ 防篡改（仅更新 id 和状态，不使用前端 DTO 全字段）
- ✅ 护理任务同步更新

### 4.3 savePrepaidRechargeRecord（预交款充值）

**文件**：`BillServiceImpl.java:943-1000+`

| 机制 | 实现 |
|---|---|
| **事务保护** | `@Transactional` |
| **余额快照** | `originalPrepaid = balance.getPrepaidBalance()` |
| **原子增量** | `balance.getPrepaidBalance().add(rechargeAmount)` |
| **退住状态校验** | 已退住老人只有 flowStatus=6 才抵扣 |
| **自动抵扣** | 预交款自动抵扣欠费账单 |
| **交易记录** | 生成 Trading 记录（"预交款支付"） |

---

## 五、入住状态机（✅ 良好）

### 5.1 状态流转

```
[未入住(5)] --申请--> [审批中] --通过--> [入住配置] --完成--> [在院(4)]
                          |                        |
                       驳回/撤销                换老人
                          |                        |
                       [未入住(5)]             原老人恢复[在院(4)]
```

### 5.2 校验规则

**CheckInServiceImpl.java:85**
```java
// 只有状态为 5（未入住）的老人才能申请入住
if (elderVo != null && checkInDto.getId() == null && !elderVo.getStatus().equals(5)) {
    return ResponseResult.error(checkInDto.getElderDto().getName() + "已经发起了申请入住");
}
```

### 5.3 Activiti 工作流集成

- ✅ 流程状态由 Activiti 管理（`flowStatus`）
- ✅ 业务状态由 `status` 字段管理
- ✅ 操作记录保存到 `AccraditationRecord`

---

## 六、订单状态机（✅ 良好）

### 6.1 OrderStatus 枚举

**文件**：`OrderStatus.java`

| 状态 | 编码 | 说明 |
|---|---|---|
| PENDING_PAY | 0 | 待支付 |
| PENDING_DO | 1 | 待执行 |
| DONE | 2 | 已执行 |
| FINISHED | 3 | 已完成 |
| CLOSE | 4 | 已关闭 |
| REFUND | 5 | 已退款 |

### 6.2 状态流转

```
[待支付(0)] --支付--> [待执行(1)] --执行--> [已执行(2)] --30分钟--> [已完成(3)]
    |                     |
  15分钟               退款
    |                     |
[已关闭(4)]<---------->[已退款(5)]
```

### 6.3 OrderJob 定时任务

**文件**：`OrderJob.java:45-87`

- 每分钟扫描待支付订单，超时 15 分钟关闭
- 先关支付渠道、再关本地订单（防资损）
- 已执行订单 30 分钟后自动完成

---

## 七、总结

| 级别 | 问题 | 文件 | 状态 |
|---|---|---|---|
| P2 | 老人状态使用魔法数字（1-5） | 多个 Service | 新发现 |
| P2 | 请假时间冲突检测缺失 | `LeaveServiceImpl.java:77` | 新发现 |
| — | BalanceServiceImpl 并发安全设计优秀 | `BalanceServiceImpl.java:55` | ✅ |
| — | BillServiceImpl 核心方法设计良好 | `BillServiceImpl.java:114,402,943` | ✅ |
| — | 入住状态机清晰 | `CheckInServiceImpl.java` | ✅ |
| — | 订单状态枚举规范 | `OrderStatus.java` | ✅ |

---

## 八、十一轮审查累计汇总

### 严重级别分布

| 级别 | 数量 | 关键项 |
|---|---|---|
| **P0** | 0 | 无 |
| **P1** | 3 | smartBed WebSocket 泄漏、request 重试失效、JWT 密钥待验证 |
| **P2** | 29 | 前端 mock/wx.login、后端重复代码、BigDecimal 弃用、明文密钥、Dashboard 假数据、取消订单事务、测试缺失、URL 未编码、组件重复、错误处理不一致、redis keys、CheckIn 校验、WS 广播、死代码、异常堆栈泄露、状态码不一致、日志重复、无 composables、RoomService N+1、老人状态魔法数字、请假时间冲突 |

### 已修复验证（8 项）

- ✅ 退款幂等校验
- ✅ 订单 IDOR 防护
- ✅ 护理任务状态机
- ✅ MiddleChart 图表内存泄漏
- ✅ 管理端权限闭环（permission.ts）
- ✅ PageHelper 分页泄漏
- ✅ 账单取消状态校验
- ✅ 退住清算负数截断保护

### 核心业务链路评估

| 链路 | 完整性 | 安全性 | 备注 |
|---|---|---|---|
| 充值/支付/退款 | ⭐⭐⭐⭐⭐ | ⭐⭐⭐⭐⭐ | 余额快照、原子增量、防并发丢失 |
| 月度账单生成 | ⭐⭐⭐⭐⭐ | ⭐⭐⭐⭐⭐ | 事务保护、幂等检查、入住期限校验 |
| 退住清算 | ⭐⭐⭐⭐ | ⭐⭐⭐⭐ | 逻辑复杂（>100 行），已修复多处资损风险 |
| 入住申请 | ⭐⭐⭐⭐⭐ | ⭐⭐⭐⭐⭐ | Activiti 工作流、状态校验完整 |
| 请假申请 | ⭐⭐⭐⭐ | ⭐⭐⭐⭐ | 缺少时间冲突检测 |
| 护理任务 | ⭐⭐⭐⭐⭐ | ⭐⭐⭐⭐⭐ | 状态机完整、魔法值已抽取 |

---

_本轮审查方式：main agent 直接读取代码 + Grep 批量扫描状态使用、业务规则校验。_
