# 第五十四轮审查结果（前端金额精度与表单验证安全 + 护理等级与房间床位管理系统深度审计）

> 本轮重点：前端金额格式化函数 `decimalsReplenish`（50+ 处使用）的精度与边界问题、金额输入验证安全、老人服务（ElderService）插入逻辑、房间/楼层/床位管理系统 IDOR 防护、余额服务并发安全、入住配置 remark 解析。

---

## 一、前端金额精度与表单验证安全审计

### 1.1 金额格式化函数 `decimalsReplenish`

**文件**：`src/utils/index.ts:199-225`

**使用统计**：50+ 处使用（覆盖 order/refund/financing/bill/synergy/enterQuit 等模块）

**关键代码**：

```typescript
// 钱数自动补充两位小数
export function decimalsReplenish(value) {
  value = typeof value === 'string' ? Number(value) : value
  if (!value) return '0.00'

  value = value.toFixed(2)
  const intPart = Math.trunc(value) // 获取整数部分
  let intPartFormat = intPart.toString().replace(/(\d)(?=(?:\d{3})+$)/g, '$1,') // 将整数部分逢三一断
  if (value < 0 && value > -1) {
    intPartFormat = `-${intPartFormat}`
  }
  // 去除，分隔符
  if (intPartFormat.indexOf(',') !== -1) {
    intPartFormat = intPartFormat.split(',').join('')
  }

  let floatPart = '.00' // 预定义小数部分
  const value2Array = value.split('.')
  // =2表示数据有小数位
  if (value2Array.length === 2) {
    floatPart = value2Array[1].toString() // 拿到小数部分
    if (floatPart.length === 1) {
      return `${intPartFormat}.${floatPart}0`
    }
    return `${intPartFormat}.${floatPart}`
  }
  return intPartFormat + floatPart
}
```

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **未处理 NaN/Infinity** | `Number('abc')` 返回 NaN，`toFixed` 抛异常 | 添加 `isNaN`/`isFinite` 判断 |
| 2 | **负数处理逻辑冗余** | `value < 0 && value > -1` 时添加负号，但 `intPartFormat` 已包含符号（`Math.trunc(-0.5) = 0`，`toString()` 不含符号） | 验证负数场景，简化逻辑 |
| 3 | **`toFixed` 精度问题** | `0.1 + 0.2 = 0.30000000000000004`，`toFixed(2)` 返回 "0.30" 但某些边界值可能不准确 | 使用整数分计算或 `Math.round` |
| 4 | **千分位正则错误** | `/(\d)(?=(?:\d{3})+$)/g` 从右向左匹配，但 `intPart` 可能为负数，导致负数场景格式错误 | 使用 `toLocaleString` 或修复正则 |

### 1.2 金额输入验证函数 `onkeyup`

**文件**：`src/utils/index.ts:226-228`

```typescript
export function onkeyup(val) {
  return val.key.replace(/[^\d^\.]+/g, '')
}
```

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **允许输入多个小数点** | 用户可输入 "1.2.3"，导致金额解析错误 | 添加小数点数量校验 |
| 2 | **未限制小数位数** | 用户可输入 "1.23456"，超过 2 位小数 | 限制最多 2 位小数 |
| 3 | **正则语义错误** | `[^\d^\.]` 实际匹配 "非数字且非^且非."，而非 "非数字且非." | 改为 `/[^\d.]/g` |

---

## 二、老人服务模块审计

### 2.1 老人服务概览

**文件**：`ElderServiceImpl.java`（212行）

**核心方法**：
- `insert` - 插入老人信息
- `updateByPrimaryKeySelective` - 选择性更新
- `selectByPrimaryKey` - 根据id查询
- `selectByIdCardAndName` - 根据身份证号和姓名查询
- `selectListForJob` - 分页游标查询在住老人（月度任务专用）
- `setNursing` - 设置护理老人关联
- `clearBedNum` - 清除老人床位编号

### 2.2 老人插入逻辑可疑

**文件**：`ElderServiceImpl.java:52-67`

```java
@Override
@Transactional(rollbackFor = Exception.class)
public Elder insert(ElderDto elderDto) {
    Elder elder = BeanUtil.toBean(elderDto, Elder.class);
    elder.setStatus(4);
    elder.setRemark("0");
    ElderVo elderVo = selectByIdCardAndName(elderDto.getIdCardNo(), elderDto.getName());
    if (ObjectUtil.isNotEmpty(elderVo)) {
        int i = Integer.parseInt(elderVo.getRemark()) + 1;
        elder.setName(elder.getName() + i);
        elderVo.setRemark(i + "");
        Elder elder1 = BeanUtil.toBean(elderVo, Elder.class);
        elderMapper.updateByPrimaryKeySelective(elder1);
    }
    elderMapper.insert(elder);
    return elder;
}
```

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **同名时修改姓名** | 同名老人插入时，旧记录姓名被修改（如 "张三" → "张三1"），导致数据混乱 | 身份证号应唯一，不应修改姓名 |
| 2 | **remark 字段用于计数** | remark 字段用于记录同名次数，语义不清晰 | 添加专用字段或唯一索引 |
| 3 | **无身份证号唯一校验** | 同一身份证号可插入多条记录 | 添加身份证号唯一索引 |

### 2.3 老人状态魔法数字

**文件**：`ElderServiceImpl.java` 及其他 Service

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **老人状态使用魔法数字** | `setStatus(4)` 含义不明，代码可读性差 | 抽取 ElderStatus 枚举（1-待入住, 2-入住中, 3-退住中, 4-已退住等） |

---

## 三、房间/楼层/床位管理系统审计

### 3.1 房间服务（RoomServiceImpl）

**文件**：`RoomServiceImpl.java`（207行）

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **N+1 查询问题** | `getRoom` 方法中查询房间后再查询床位，每次查询额外调用 `bedService.getBedsByRoomId` | 使用 JOIN 查询一次性获取 |
| 2 | **设备数据 Hash 无 TTL** | `getRoomsWithDeviceByFloorId` 中读取设备数据 Hash，但 Hash 无过期时间 | 定期清理或设置 TTL |
| 3 | **硬编码 key 已修复** | 原硬编码 `deviceLastData` 已修复为 `Constants.DEVICE_LASTDATA_CACHE_KEY` | ✅ 已修复 |

### 3.2 床位服务（BedServiceImpl）

**文件**：`BedServiceImpl.java`（85行）

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **无 IDOR 防护** | `deleteBedById`/`updateBed`/`getBedById` 无归属校验 | 添加归属校验（参考 OrderServiceImpl） |
| 2 | **`getDevice` 方法不完整** | `bedVo` 为新建对象，未设置床位基本信息（bedNumber、bedStatus 等） | 查询床位信息并设置到 bedVo |

### 3.3 楼层服务（FloorServiceImpl）

**文件**：`FloorServiceImpl.java`（93行）

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **无 IDOR 防护** | `deleteFloor`/`updateFloor`/`getFloor` 无归属校验 | 添加归属校验 |
| 2 | **删除楼层无关联校验** | 楼层下可能有房间/床位，直接删除导致数据不一致 | 添加关联校验或逻辑删除 |

### 3.4 床位 Mapper 字段冲突

**文件**：`BedMapper.xml:89-102`

```xml
<select id="getBedsByRoomId" resultMap="BedVoResultMap" parameterType="java.lang.Long">
    select b.*,
           nl.name as lname,
           e.name  as ename,
           e.id    as eid,
           cc.*
    from bed b
             left join elder e on b.id = e.bed_id
             left join check_in_config cc on cc.elder_id = e.id
             left join nursing_level nl on nl.id = cc.nursing_level_id
    where b.room_id = #{roomId}
    order by b.sort, b.create_time desc
</select>
```

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **`cc.*` 字段冲突** | `check_in_config` 表与 `bed` 表都有 `id` 字段，`cc.*` 会覆盖 `b.id` | 显式指定字段别名 |

### 3.5 楼层 Mapper GROUP BY 问题

**文件**：`FloorMapper.xml:77-85`

```xml
<select id="selectAll" resultType="com.zzyl.vo.FloorVo">
    select f.*
    from floor f
             left join room r on r.floor_id = f.id
             left join bed b on b.room_id = r.id
    group by f.id
    order by code, create_time desc
</select>
```

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **GROUP BY 语义不清** | `select f.*` 但 `group by f.id`，其他表字段未聚合 | 移除不必要的 JOIN 或添加聚合函数 |

### 3.6 房间 Mapper N+1 查询

**文件**：`RoomMapper.xml:78-83`

```xml
<collection property="userVos" ofType="com.zzyl.vo.UserVo" column="eid"
            select="com.zzyl.mapper.NursingElderMapper.selectUserByElderId">
    <result column="real_name" property="realName"/>
    <result column="uid" property="id"/>
</collection>
```

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **嵌套查询 N+1** | 每个老人都会触发一次 `selectUserByElderId` 查询 | 使用 JOIN 查询替代嵌套查询 |

---

## 四、余额服务并发安全审计

### 4.1 余额服务概览

**文件**：`BalanceServiceImpl.java`（141行）

**核心方法**：
- `selectByElderId` - 根据老人ID查询余额
- `save` - 保存余额（有主键则更新，无主键则新增）
- `close` - 关闭余额账户
- `incrementPrepaid` - 原子增减预交款余额

### 4.2 余额保存并发安全

**文件**：`BalanceServiceImpl.java:54-77`

```java
// 修改点：配合 balance.elder_id 唯一索引（uk_elder_id，见 docs/sql/balance_elder_id_unique_index.sql），
// 解决"查-插"非原子竞态导致的并发双记录与余额放大问题：
// 1) insertSelective 用 INSERT IGNORE 语义的 try-catch 兜底——并发首次充值时后者撞唯一索引被 Spring
//    转为 DuplicateKeyException，捕获后回退到按 elderId 重新 select 拿回已有记录 id，再更新，避免抛错中断业务。
// 2) 更新改用 updateByPrimaryKeySelective（仅更新非空字段），避免更新时把未传字段（如 deposit_amount）
//    覆盖成 null 而清掉押金，造成资损。
@Override
public void save(Balance balance) {
    if (balance == null) {
        return;
    }
    if (balance.getId() == null) {
        Balance exists = balanceMapper.selectByElderId(balance.getElderId());
        if (ObjectUtil.isEmpty(exists)) {
            try {
                balanceMapper.insertSelective(balance);
                return;
            } catch (DuplicateKeyException e) {
                // 并发场景下其他线程已先插入该 elder_id 的记录，回退到查询已有记录再更新
                exists = balanceMapper.selectByElderId(balance.getElderId());
                if (ObjectUtil.isEmpty(exists)) {
                    // 极端情况下仍查不到（如唯一索引尚未创建），直接抛出让上层感知，避免静默丢数据
                    throw e;
                }
            }
        }
        balance.setId(exists.getId());
    }
    balanceMapper.updateByPrimaryKeySelective(balance);
}
```

**设计亮点**：
- ✅ **DuplicateKeyException 兜底**：并发插入时回退到查询已有记录再更新
- ✅ **updateByPrimaryKeySelective**：仅更新非空字段，避免覆盖押金

### 4.3 原子增减预交款余额

**文件**：`BalanceServiceImpl.java:137-140`

```java
// 修改点：原子增减预交款余额，避免并发充值/扣减时的丢失更新。
// 直接走 SQL 级别 prepaid_balance = prepaid_balance + amount，无需先读出再写回。
@Override
public void incrementPrepaid(Long elderId, BigDecimal amount) {
    balanceMapper.incrementPrepaid(elderId, amount);
}
```

**Mapper SQL**：

```xml
<insert id="incrementPrepaid">
    insert into balance (elder_id, prepaid_balance, create_time, update_time)
    values (#{elderId,jdbcType=BIGINT}, #{amount,jdbcType=DECIMAL}, NOW(), NOW())
    on duplicate key update
    prepaid_balance = prepaid_balance + #{amount,jdbcType=DECIMAL},
    update_time     = NOW()
</insert>
```

**设计亮点**：
- ✅ **INSERT ... ON DUPLICATE KEY UPDATE**：原子 upsert，首充自动插行，后续走原子累加
- ✅ **防并发丢失更新**：SQL 级别原子操作，无需先读出再写回

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **注释与实现不一致** | 注释提到 `LIMIT 1` 兜底，但实际 SQL 中没有 LIMIT 1 | 移除误导性注释或添加 LIMIT 1 |

### 4.4 关闭余额账户无乐观锁

**文件**：`BalanceServiceImpl.java:106-129`

```java
@Override
@Transactional(rollbackFor = Exception.class)
public void close(Long elderId, BigDecimal deductions) throws BaseException {
    Balance balance = balanceMapper.selectByElderId(elderId);
    if (ObjectUtil.isEmpty(deductions)) {
        deductions = new BigDecimal(0);
    }
    // 修改点：余额账户不存在时直接关账单，避免 NPE 导致退住清算中断
    if (ObjectUtil.isEmpty(balance)) {
        billMapper.close(elderId);
        return;
    }
    BigDecimal prepaid = ObjectUtil.isEmpty(balance.getPrepaidBalance())
            ? BigDecimal.ZERO : balance.getPrepaidBalance();
    if (deductions.compareTo(prepaid) <= 0) {
        balance.setPrepaidBalance(new BigDecimal(0));
        // 删除数据
        balanceMapper.deleteByPrimaryKey(balance.getId());
        // 其他账单全部关闭
        billMapper.close(elderId);
        return;
    }
    throw new BaseException("关闭余额账户失败");
}
```

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **无乐观锁** | 并发关闭可能导致重复删除 | 添加乐观锁或状态校验 |
| 2 | **删除余额记录** | 直接删除余额记录，无法审计 | 改为逻辑删除或状态标记 |

---

## 五、入住配置服务审计

### 5.1 入住配置服务概览

**文件**：`CheckInConfigServiceImpl.java`（196行）

**核心方法**：
- `findCurrentConfigByElderId` - 根据老人ID查询当前入住配置
- `checkIn` - 入住选择配置
- `applyNursingLevel` - 评估定级联动

### 5.2 入住配置 remark 解析

**文件**：`CheckInConfigServiceImpl.java:90-93`

```java
//组装床位信息，方便前端展示和回显 拼接规则：   楼层id:房间id:床位id:楼层名称:入住编码
checkInConfig.setRemark(checkInConfigDto.getFloorId() + ":" + checkInConfigDto.getRoomId()  + ":" + checkInConfigDto.getBedId()
        + ":" + checkInConfigDto.getFloorName()
        + ":" + checkInConfigDto.getCode());
```

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **remark 字段拼接解析脆弱** | 使用 `:` 分隔，如果楼层名称包含 `:` 会导致解析错误 | 使用结构化字段或 JSON 格式 |

### 5.3 入住期限校验

**文件**：`CheckInConfigServiceImpl.java:80-83`

```java
if (checkInConfigDto.getCheckInStartTime().isAfter(checkInConfigDto.getCostStartTime())
        || checkInConfigDto.getCheckInEndTime().isBefore(checkInConfigDto.getCostEndTime()))  {
    throw new BaseException("费用期限应该在入住期限内");
}
```

**设计亮点**：
- ✅ **入住期限校验**：费用期限应该在入住期限内

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **未校验 null** | `checkInStartTime`/`costStartTime` 可能为 null，导致 NPE | 添加 null 判断 |

### 5.4 评估定级联动

**文件**：`CheckInConfigServiceImpl.java:175-194`

```java
@Transactional(rollbackFor = Exception.class)
@Override
public void applyNursingLevel(Long elderId, Long nursingLevelId) {
    if (ObjectUtil.isEmpty(elderId) || ObjectUtil.isEmpty(nursingLevelId)) {
        log.warn("评估定级联动跳过：参数缺失, elderId={}, nursingLevelId={}", elderId, nursingLevelId);
        return;
    }
    CheckInConfig exist = checkInConfigMapper.findCurrentConfigByElderId(elderId);
    if (ObjectUtil.isNotEmpty(exist)) {
        // 已存在配置：仅更新护理等级，保留其余字段（床位/费用等）
        exist.setNursingLevelId(nursingLevelId);
        checkInConfigMapper.updateByPrimaryKeySelective(exist);
    } else {
        // 预建最小配置：养老顾问后续补全床位、费用等信息
        CheckInConfig config = new CheckInConfig();
        config.setElderId(elderId);
        config.setNursingLevelId(nursingLevelId);
        checkInConfigMapper.insertSelective(config);
    }
}
```

**设计亮点**：
- ✅ **评估定级联动**：护理部组长完成入住评估后，依据评估结论自动定级
- ✅ **预建最小配置**：若老人尚无入住配置，预建一条最小配置，后续补全

---

## 六、总结

### 6.1 发现项汇总

| 级别 | 问题 | 文件 | 风险 |
|---|---|---|---|
| ⚠️ P2 | `decimalsReplenish` 未处理 NaN/Infinity | `src/utils/index.ts:199-225` | 金额格式化异常 |
| ⚠️ P2 | `decimalsReplenish` 负数处理逻辑冗余 | `src/utils/index.ts:206-208` | 负数格式错误 |
| ⚠️ P2 | `onkeyup` 允许输入多个小数点 | `src/utils/index.ts:226-228` | 金额解析错误 |
| ⚠️ P2 | `onkeyup` 正则语义错误 | `src/utils/index.ts:227` | 过滤不完整 |
| ⚠️ P2 | 老人插入同名时修改姓名 | `ElderServiceImpl.java:58-64` | 数据混乱 |
| ⚠️ P2 | 老人状态使用魔法数字 | `ElderServiceImpl.java:55` | 可读性差 |
| ⚠️ P2 | 床位服务无 IDOR 防护 | `BedServiceImpl.java` | 越权操作 |
| ⚠️ P2 | 楼层服务无 IDOR 防护 | `FloorServiceImpl.java` | 越权操作 |
| ⚠️ P2 | 楼层删除无关联校验 | `FloorServiceImpl.java:45-47` | 数据不一致 |
| ⚠️ P2 | `getDevice` 方法未设置床位基本信息 | `BedServiceImpl.java:70-82` | 信息不完整 |
| ⚠️ P2 | `BedMapper.getBedsByRoomId` 字段冲突 | `BedMapper.xml:89-102` | 数据覆盖 |
| ⚠️ P2 | `FloorMapper.selectAll` GROUP BY 语义不清 | `FloorMapper.xml:77-85` | 查询结果不确定 |
| ⚠️ P2 | `RoomMapper.selectByFloorIdWithNur` N+1 查询 | `RoomMapper.xml:78-83` | 性能问题 |
| ⚠️ P2 | 关闭余额账户无乐观锁 | `BalanceServiceImpl.java:106-129` | 并发重复删除 |
| ⚠️ P2 | 入住配置 remark 解析脆弱 | `CheckInConfigServiceImpl.java:90-93` | 解析错误 |
| ⚠️ P2 | 入住期限校验未校验 null | `CheckInConfigServiceImpl.java:80-83` | NPE |
| ⚠️ P2 | `BalanceMapper.incrementPrepaid` 注释与实现不一致 | `BalanceMapper.xml:221-236` | 误导性注释 |
| ✅ 通过 | 余额保存 DuplicateKeyException 兜底 | `BalanceServiceImpl.java:54-77` | ✅ 并发安全 |
| ✅ 通过 | 原子增减预交款余额 | `BalanceServiceImpl.java:137-140` | ✅ 防并发丢失更新 |
| ✅ 通过 | 评估定级联动 | `CheckInConfigServiceImpl.java:175-194` | ✅ 自动定级 |
| ✅ 通过 | 入住期限校验 | `CheckInConfigServiceImpl.java:80-83` | ✅ 业务规则完整 |
| ✅ 通过 | 设备数据 key 硬编码已修复 | `RoomServiceImpl.java:156,175` | ✅ 使用常量 |

### 6.2 金额精度与表单验证检查清单

| 测试项 | 结果 | 说明 |
|---|---|---|
| **decimalsReplenish NaN** | ❌ 失败 | 未处理 NaN/Infinity |
| **decimalsReplenish 负数** | ⚠️ 部分 | 负数处理逻辑冗余 |
| **decimalsReplenish 精度** | ⚠️ 部分 | toFixed 可能有精度问题 |
| **onkeyup 小数点** | ❌ 失败 | 允许多个小数点 |
| **onkeyup 正则** | ❌ 失败 | 正则语义错误 |

### 6.3 房间/楼层/床位检查清单

| 测试项 | 结果 | 说明 |
|---|---|---|
| **床位 IDOR 防护** | ❌ 缺失 | 无归属校验 |
| **楼层 IDOR 防护** | ❌ 缺失 | 无归属校验 |
| **楼层删除关联校验** | ❌ 缺失 | 无关联校验 |
| **BedMapper 字段冲突** | ❌ 失败 | cc.* 覆盖 b.id |
| **FloorMapper GROUP BY** | ⚠️ 部分 | 语义不清 |
| **RoomMapper N+1** | ❌ 失败 | 嵌套查询 |

---

## 七、优化建议

### 7.1 立即（部署前必须）

- [ ] **修复 `decimalsReplenish` NaN/Infinity 处理**：添加 `isNaN`/`isFinite` 判断
- [ ] **修复 `onkeyup` 正则**：改为 `/[^\d.]/g`，添加小数点数量校验
- [ ] **修复 `BedMapper.getBedsByRoomId` 字段冲突**：显式指定字段别名
- [ ] **添加入住期限 null 校验**：防止 NPE

### 7.2 短期（1-2 周）

- [ ] **床位/楼层服务添加 IDOR 防护**：添加归属校验
- [ ] **楼层删除添加关联校验**：防止数据不一致
- [ ] **关闭余额账户添加乐观锁**：防止并发重复删除
- [ ] **入住配置 remark 使用结构化字段**：避免解析错误
- [ ] **老人插入添加身份证号唯一校验**：防止重复插入

### 7.3 中期（1-2 月）

- [ ] **抽取 ElderStatus 枚举**：替代魔法数字
- [ ] **修复 `FloorMapper.selectAll` GROUP BY**：移除不必要的 JOIN
- [ ] **修复 `RoomMapper.selectByFloorIdWithNur` N+1**：使用 JOIN 替代嵌套查询
- [ ] **余额删除改为逻辑删除**：保留审计轨迹
- [ ] **`getDevice` 方法补全床位信息**：设置床位基本信息

### 7.4 长期（2-3 月）

- [ ] **统一金额格式化函数**：使用整数分计算或 `toLocaleString`
- [ ] **统一金额输入验证**：限制小数位数、小数点数量
- [ ] **房间/楼层/床位服务抽取基类**：统一 IDOR 防护逻辑
- [ ] **添加房间/楼层/床位操作日志**：便于审计

---

## 八、附录：金额格式化最佳实践

### 8.1 推荐的金额格式化函数

```typescript
/**
 * 金额格式化（推荐实现）
 * @param value 金额（元）
 * @returns 格式化后的金额字符串（保留2位小数）
 */
export function formatMoney(value: string | number | null | undefined): string {
  // 空值兜底
  if (value === null || value === undefined || value === '') {
    return '0.00';
  }
  
  // 转换为数字
  const num = typeof value === 'string' ? Number(value) : value;
  
  // 非法值处理
  if (isNaN(num) || !isFinite(num)) {
    return '0.00';
  }
  
  // 使用 toLocaleString 格式化（自动处理千分位和小数）
  return num.toLocaleString('zh-CN', {
    minimumFractionDigits: 2,
    maximumFractionDigits: 2
  });
}
```

### 8.2 推荐的金额输入验证

```typescript
/**
 * 金额输入验证（推荐实现）
 * @param value 输入值
 * @returns 验证后的金额字符串
 */
export function validateMoneyInput(value: string): string {
  // 过滤非数字和小数点
  let filtered = value.replace(/[^\d.]/g, '');
  
  // 限制只能有一个小数点
  const parts = filtered.split('.');
  if (parts.length > 2) {
    filtered = parts[0] + '.' + parts.slice(1).join('');
  }
  
  // 限制小数位数为2位
  if (parts.length === 2 && parts[1].length > 2) {
    filtered = parts[0] + '.' + parts[1].substring(0, 2);
  }
  
  return filtered;
}
```

---

_本轮审查方式：前端金额格式化函数 `decimalsReplenish` 全量审计（50+ 处使用）、金额输入验证函数 `onkeyup` 审计、老人服务模块审计（ElderServiceImpl 212行全量审计）、房间/楼层/床位管理系统 IDOR 防护审计（RoomServiceImpl/BedServiceImpl/FloorServiceImpl）、余额服务并发安全审计（BalanceServiceImpl 141行全量审计）、入住配置服务审计（CheckInConfigServiceImpl 196行全量审计）、BedMapper/RoomMapper/FloorMapper SQL 审计。_
