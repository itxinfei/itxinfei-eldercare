# 第二十二轮审查结果（测试覆盖率与质量保障 + 单元测试 + 集成测试 + Mock 策略 + 测试最佳实践）

> 本轮重点：现有测试清单分析、单元测试覆盖率评估、集成测试缺失分析、Controller 层测试建议、Mock 策略、测试最佳实践。

---

## 一、现有测试清单

### 1.1 测试文件统计

| 模块 | 测试文件数 | 测试类 | 评分 |
|---|---|---|---|
| **zzyl-common** | 10 | 工具类/枚举/计算 | ⭐⭐⭐⭐⭐ |
| **zzyl-service** | 3 | 枚举冒烟测试 | ⭐⭐ |
| **zzyl-web** | 5 | 服务/控制器 | ⭐⭐⭐ |
| **总计** | **18** | - | ⭐⭐⭐ |

### 1.2 测试文件清单

| # | 文件 | 类型 | 覆盖目标 | 评分 |
|---|---|---|---|---|
| 1 | `JwtUtilTest.java` | 单元测试 | JWT 工具 | ⭐⭐⭐⭐⭐ |
| 2 | `BillAmountCalcTest.java` | 单元测试 | 账单金额计算 | ⭐⭐⭐⭐⭐ |
| 3 | `NursingTaskTimeCalcTest.java` | 单元测试 | 护理任务时间计算 | ⭐⭐⭐⭐⭐ |
| 4 | `SnowflakeIdWorkerTest.java` | 单元测试 | 雪花 ID 生成 | ⭐⭐⭐⭐⭐ |
| 5 | `StringUtilsTest.java` | 单元测试 | 字符串工具 | ⭐⭐⭐⭐⭐ |
| 6 | `ObjectUtilTest.java` | 单元测试 | 对象工具 | ⭐⭐⭐⭐⭐ |
| 7 | `CodeUtilTest.java` | 单元测试 | 编码工具 | ⭐⭐⭐⭐ |
| 8 | `BeanCopyNullSafeTest.java` | 单元测试 | Bean 拷贝 | ⭐⭐⭐⭐ |
| 9 | `NoProcessingTest.java` | 单元测试 | 无处理工具 | ⭐⭐⭐⭐ |
| 10 | `UserThreadLocalTest.java` | 单元测试 | 用户线程变量 | ⭐⭐⭐⭐ |
| 11 | `CareGradeTest.java` | 单元测试 | 护理等级枚举 | ⭐⭐⭐⭐ |
| 12 | `OperatorEnumTest.java` | 单元测试 | 操作符枚举 | ⭐⭐⭐⭐ |
| 13 | `OrderStatusTest.java` | 单元测试 | 订单状态枚举 | ⭐⭐⭐⭐ |
| 14 | `StatusEnumsSmokeTest.java` | 冒烟测试 | 多枚举常量 | ⭐⭐⭐⭐⭐ |
| 15 | `ActivitiDeploymentTest.java` | 集成测试 | Activiti 部署 | ⭐⭐⭐ |
| 16 | `DeptServiceTest.java` | 集成测试 | 部门服务 | ⭐⭐⭐ |
| 17 | `IoTDeviceTest.java` | 集成测试 | IoT 设备 | ⭐⭐ |
| 18 | `AppMainTest.java` | 临时测试 | 日期打印 | ⭐ |
| 19 | `MyTests.java` | 临时测试 | Hash 测试 | ⭐ |

---

## 二、单元测试质量评估

### 2.1 优秀测试案例

#### JwtUtilTest（✅ 优秀）

**文件**：`zzyl-common/src/test/java/com/zzyl/utils/JwtUtilTest.java`

```java
@DisplayName("JwtUtil 认证工具")
class JwtUtilTest {

    @Test
    @DisplayName("createJWT 生成的 token 可被 parseJWT 还原 claims")
    void roundTrip_parseJwt() {
        Map<String, Object> claims = new HashMap<>();
        claims.put("userId", 1001L);
        claims.put("username", "zhangsan");

        String token = JwtUtil.createJWT(SECRET, 30 * 60 * 1000L, claims);
        Claims parsed = JwtUtil.parseJWT(SECRET, token);

        assertNotNull(parsed);
        assertEquals(1001, parsed.get("userId"));
        assertEquals("zhangsan", parsed.get("username"));
    }

    @Test
    @DisplayName("密钥错误的 token：parseJWT 返回 null")
    void wrongSecret_parseJwtReturnsNull() {
        String token = JwtUtil.createJWT(SECRET, 30 * 60 * 1000L, new HashMap<>());
        assertNull(JwtUtil.parseJWT(WRONG_SECRET, token), "错误密钥不应解析出 claims");
    }

    @Test
    @DisplayName("过期 token：parseJWT 返回 null（不抛异常）")
    void expiredToken_parseJwtReturnsNull() {
        String token = JwtUtil.createJWT(SECRET, -1000L, new HashMap<>());
        assertNull(JwtUtil.parseJWT(SECRET, token), "过期 token 应返回 null 由调用方判未登录");
    }
}
```

**设计亮点**：
- ✅ 覆盖正常路径（round-trip）
- ✅ 覆盖异常路径（错误密钥、篡改、过期）
- ✅ 使用 `@DisplayName` 描述清晰
- ✅ 断言消息明确
- ✅ 测试方法命名规范（`场景_预期行为`）

#### BillAmountCalcTest（✅ 优秀）

**文件**：`zzyl-common/src/test/java/com/zzyl/utils/BillAmountCalcTest.java`

**设计亮点**：
- ✅ 覆盖边界条件（null、零值、负数）
- ✅ 覆盖业务场景（月度分摊、跨年、押金扣减）
- ✅ 使用 `compareTo` 比较 BigDecimal
- ✅ 断言消息清晰

### 2.2 测试覆盖率估算

| 类别 | 已有测试 | 缺失测试 | 覆盖率 |
|---|---|---|---|
| **工具类** | 8 个 | 2 个 | ~80% |
| **枚举类** | 4 个 | 6 个 | ~40% |
| **金额计算** | 1 个 | 0 个 | 100% |
| **时间计算** | 1 个 | 0 个 | 100% |
| **Service 层** | 0 个 | 15+ 个 | **0%** |
| **Controller 层** | 0 个 | 38 个 | **0%** |
| **Mapper 层** | 0 个 | 41 个 | **0%** |

**关键问题**：
- ✅ 工具类测试覆盖率高
- ⚠️ Service/Controller/Mapper 层测试缺失
- ⚠️ 核心业务逻辑（账单、订单、退住）无单元测试

---

## 三、集成测试分析

### 3.1 现有集成测试

#### DeptServiceTest（⚠️ 需改进）

```java
@SpringBootTest
public class DeptServiceTest {

    @Autowired
    private DeptService deptService;

    @Test
    public void testCreateDept() {
        DeptDto deptDto = DeptDto.builder()
                .deptName(StringUtils.getRandom(5))
                .dataState("0")
                .leaderId(1671403256519078030L)
                .parentDeptNo("100001000000000")
                .build();
        boolean result = deptService.createDept(deptDto);
        assertTrue(result);
    }
}
```

**问题**：
- ⚠️ 硬编码 ID（`1671403256519078030L`）
- ⚠️ 依赖真实数据库
- ⚠️ 无数据清理（`@AfterEach`）
- ⚠️ 无事务回滚（`@Transactional`）

**改进建议**：

```java
@SpringBootTest
@Transactional  // 测试后自动回滚
public class DeptServiceTest {

    @Autowired
    private DeptService deptService;

    @Test
    @DisplayName("创建部门：正常场景")
    void createDept_success() {
        DeptDto deptDto = DeptDto.builder()
                .deptName("测试部门-" + System.currentTimeMillis())
                .dataState("0")
                .parentDeptNo("100001000000000")
                .build();
        boolean result = deptService.createDept(deptDto);
        assertTrue(result);
    }

    @Test
    @DisplayName("创建部门：父部门不存在应失败")
    void createDept_parentNotFound_shouldFail() {
        DeptDto deptDto = DeptDto.builder()
                .deptName("测试部门")
                .parentDeptNo("999999999999999")
                .build();
        assertThrows(BaseException.class, () -> deptService.createDept(deptDto));
    }
}
```

#### ActivitiDeploymentTest（⚠️ 需改进）

```java
@SpringBootTest
public class ActivitiDeploymentTest {

    @Autowired
    private RepositoryService repositoryService;

    @Test
    public void testDeploymentByCheckIn(){
        String fileName = "bpmn/check_in.bpmn";
        Deployment deployment = repositoryService.createDeployment()
                .addClasspathResource(fileName)
                .name("checkIn")
                .deploy();
        System.out.println(deployment.getId());  // ← 应使用断言
    }
}
```

**问题**：
- ⚠️ 使用 `System.out.println` 而非断言
- ⚠️ 无异常处理测试
- ⚠️ 重复部署可能导致冲突

---

## 四、缺失测试清单

### 4.1 Service 层单元测试（高优先级）

| Service | 优先级 | 建议测试场景 |
|---|---|---|
| **BillServiceImpl** | 🔴 高 | 月度账单生成、退住清算、支付、取消 |
| **OrderServiceImpl** | 🔴 高 | 创建订单、取消订单、支付回调 |
| **NursingTaskServiceImpl** | 🔴 高 | 月度任务生成、状态机转换 |
| **RetreatServiceImpl** | 🟡 中 | 退住审批流程、状态推进 |
| **CheckInServiceImpl** | 🟡 中 | 入住申请、护理任务生成 |
| **TradingServiceImpl** | 🟡 中 | 支付、退款、幂等校验 |
| **RefundRecordServiceImpl** | 🟡 中 | 退款记录、状态流转 |
| **BalanceServiceImpl** | 🟡 中 | 余额变动、并发安全 |
| **ElderServiceImpl** | 🟢 低 | CRUD、状态变更 |
| **RoomServiceImpl** | 🟢 低 | 房间查询、设备数据 |

### 4.2 Controller 层测试（高优先级）

| Controller | 优先级 | 建议测试场景 |
|---|---|---|
| **BillController** | 🔴 高 | 账单 CRUD、支付、取消 |
| **OrderController** | 🔴 高 | 订单创建、取消、查询 |
| **LoginController** | 🔴 高 | 登录、令牌刷新 |
| **CheckInController** | 🟡 中 | 入住申请、审批 |
| **RetreatController** | 🟡 中 | 退住申请、审批 |
| **NursingTaskController** | 🟡 中 | 任务查询、状态变更 |

### 4.3 Mapper 层测试（中优先级）

| Mapper | 优先级 | 建议测试场景 |
|---|---|---|
| **BillMapper** | 🟡 中 | 分页查询、状态更新 |
| **OrderMapper** | 🟡 中 | 订单查询、状态流转 |
| **NursingTaskMapper** | 🟡 中 | 批量插入、状态查询 |

---

## 五、测试最佳实践建议

### 5.1 单元测试模板

```java
@DisplayName("账单服务：月度账单生成")
class BillServiceImplCreateMonthBillTest {

    @Mock
    private BillMapper billMapper;

    @Mock
    private CheckInConfigService checkInConfigService;

    @InjectMocks
    private BillServiceImpl billService;

    @Test
    @DisplayName("正常场景：生成月度账单")
    void createMonthBill_success() {
        // Given
        BillDto billDto = new BillDto();
        billDto.setElderId(1L);
        billDto.setMonth("2026-08");

        CheckInConfig config = new CheckInConfig();
        config.setNursingLevelId(1L);
        when(checkInConfigService.findCurrentConfigByElderId(1L)).thenReturn(config);

        // When
        billService.createMonthBill(billDto);

        // Then
        verify(billMapper, times(1)).insertSelective(any(Bill.class));
    }

    @Test
    @DisplayName("异常场景：入住配置不存在应跳过")
    void createMonthBill_configNotFound_shouldSkip() {
        // Given
        BillDto billDto = new BillDto();
        billDto.setElderId(1L);
        when(checkInConfigService.findCurrentConfigByElderId(1L)).thenReturn(null);

        // When
        billService.createMonthBill(billDto);

        // Then
        verify(billMapper, never()).insertSelective(any(Bill.class));
    }
}
```

### 5.2 Controller 测试模板

```java
@WebMvcTest(BillController.class)
@AutoConfigureMockMvc(addFilters = false)
class BillControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private BillService billService;

    @Test
    @DisplayName("创建账单：正常场景")
    void create_success() throws Exception {
        // Given
        String requestBody = "{\"elderId\":1,\"month\":\"2026-08\"}";
        doNothing().when(billService).createMonthBill(any());

        // When & Then
        mockMvc.perform(post("/bill")
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));
    }

    @Test
    @DisplayName("创建账单：参数校验失败")
    void create_validationFailed() throws Exception {
        // Given
        String requestBody = "{\"elderId\":null}";

        // When & Then
        mockMvc.perform(post("/bill")
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
                .andExpect(status().isBadRequest());
    }
}
```

### 5.3 集成测试模板

```java
@SpringBootTest
@Transactional
@DisplayName("账单服务集成测试")
class BillServiceImplIntegrationTest {

    @Autowired
    private BillService billService;

    @Autowired
    private BillMapper billMapper;

    @Test
    @DisplayName("创建并查询账单")
    void createAndQuery() {
        // Given
        BillDto billDto = new BillDto();
        billDto.setElderId(1L);
        billDto.setMonth("2026-08");

        // When
        billService.createMonthBill(billDto);

        // Then
        Bill bill = billMapper.selectByElderAndMonth(1L, "2026-08");
        assertNotNull(bill);
        assertEquals(1L, bill.getElderId());
    }
}
```

---

## 六、Mock 策略建议

### 6.1 Mock 工具选择

| 工具 | 适用场景 | 评分 |
|---|---|---|
| **Mockito** | 单元测试 Mock | ⭐⭐⭐⭐⭐ |
| **MockMvc** | Controller 层测试 | ⭐⭐⭐⭐⭐ |
| **@MockBean** | Spring Boot 集成测试 | ⭐⭐⭐⭐⭐ |
| **H2 内存数据库** | Mapper 层测试 | ⭐⭐⭐⭐ |
| **Testcontainers** | 真实数据库集成测试 | ⭐⭐⭐⭐ |

### 6.2 Mock 最佳实践

```java
// ✅ 推荐：使用 @ExtendWith(MockitoExtension.class)
@ExtendWith(MockitoExtension.class)
class BillServiceImplTest {

    @Mock
    private BillMapper billMapper;

    @InjectMocks
    private BillServiceImpl billService;

    @Test
    void test() {
        // Given
        when(billMapper.insertSelective(any())).thenReturn(1);

        // When
        billService.createMonthBill(new BillDto());

        // Then
        verify(billMapper).insertSelective(any());
    }
}

// ❌ 不推荐：使用 @SpringBootTest + @MockBean（慢）
@SpringBootTest
class BillServiceImplTest {

    @MockBean
    private BillMapper billMapper;

    @Autowired
    private BillService billService;
}
```

---

## 七、测试覆盖率目标

### 7.1 覆盖率指标

| 指标 | 当前 | 目标 | 说明 |
|---|---|---|---|
| **行覆盖率** | ~15% | **80%** | 核心业务逻辑 |
| **分支覆盖率** | ~10% | **70%** | 条件判断 |
| **方法覆盖率** | ~20% | **90%** | 公共方法 |
| **类覆盖率** | ~30% | **95%** | 核心类 |

### 7.2 分阶段目标

| 阶段 | 时间 | 目标 |
|---|---|---|
| **第一阶段** | 1-2 周 | 工具类 + 枚举类达到 90% |
| **第二阶段** | 2-4 周 | Service 层核心业务达到 80% |
| **第三阶段** | 1-2 月 | Controller 层达到 70% |
| **第四阶段** | 2-3 月 | 整体达到 80% |

---

## 八、测试依赖配置

### 8.1 当前依赖

```xml
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-test</artifactId>
    <scope>test</scope>
</dependency>
```

### 8.2 建议补充

```xml
<!-- H2 内存数据库（Mapper 层测试） -->
<dependency>
    <groupId>com.h2database</groupId>
    <artifactId>h2</artifactId>
    <scope>test</scope>
</dependency>

<!-- JaCoCo 覆盖率报告 -->
<plugin>
    <groupId>org.jacoco</groupId>
    <artifactId>jacoco-maven-plugin</artifactId>
    <version>0.8.10</version>
    <executions>
        <execution>
            <goals>
                <goal>prepare-agent</goal>
            </goals>
        </execution>
        <execution>
            <id>report</id>
            <phase>test</phase>
            <goals>
                <goal>report</goal>
            </goals>
        </execution>
    </executions>
</plugin>
```

---

## 九、总结

| 级别 | 问题 | 文件 | 状态 |
|---|---|---|---|
| ⚠️ | Service 层核心业务无单元测试 | BillServiceImpl/OrderServiceImpl 等 | 建议补充 |
| ⚠️ | Controller 层无接口测试 | 38 个 Controller | 建议补充 |
| ⚠️ | 集成测试硬编码 ID | DeptServiceTest | 建议改进 |
| ⚠️ | 集成测试无事务回滚 | ActivitiDeploymentTest | 建议添加 @Transactional |
| ⚠️ | 临时测试文件未清理 | AppMainTest/MyTests | 建议删除 |
| ⚠️ | 缺少 JaCoCo 覆盖率配置 | pom.xml | 建议添加 |
| — | 工具类测试覆盖率高 | zzyl-common/src/test | ✅ |
| — | 金额计算测试完善 | BillAmountCalcTest | ✅ |
| — | JWT 测试覆盖全面 | JwtUtilTest | ✅ |
| — | 时间计算测试完善 | NursingTaskTimeCalcTest | ✅ |

---

## 十、测试开发优先级

### 立即（部署前必须）

- [ ] 删除临时测试文件（`AppMainTest`、`MyTests`）
- [ ] 集成测试添加 `@Transactional`
- [ ] 硬编码 ID 替换为动态生成

### 短期（1-2 周）

- [ ] BillServiceImpl 核心方法单元测试
- [ ] OrderServiceImpl 核心方法单元测试
- [ ] JwtUtilTest 运行验证（确认密钥长度）

### 中期（1-2 月）

- [ ] Service 层核心业务测试覆盖 80%
- [ ] Controller 层接口测试覆盖 70%
- [ ] JaCoCo 覆盖率报告集成

### 长期（2-3 月）

- [ ] Mapper 层测试覆盖 80%
- [ ] 整体测试覆盖率达到 80%
- [ ] 自动化测试集成到 CI/CD

---

## 十一、二十二轮审查累计汇总

### 严重级别分布

| 级别 | 数量 | 关键项 |
|---|---|---|
| **P0** | 0 | 无 |
| **P1** | 3 | smartBed WebSocket 泄漏、request 重试失效、JWT 密钥待验证 |
| **P2** | 54 | （同第二十一轮） |
| 🐛 BUG | 1 | uniapp store setToken mutation 重复定义 |
| ⚠️ 架构建议 | 12 | BillServiceImpl/RetreatServiceImpl 拆分、大方法重构、Docker 加固、Nginx 配置、连接池配置、日志 Profile 区分、@MapperScan、Pipeline 优化、TTL 管理、索引优化、缓存穿透防护、JOIN 拆分 |

### 新增观察（测试维度）

| # | 观察 | 说明 |
|---|---|---|
| 11 | 无 JaCoCo 覆盖率配置 | 建议添加覆盖率报告 |
| 12 | 无 H2 内存数据库配置 | Mapper 层测试需要 |

### 代码质量评估

| 维度 | 评分 | 说明 |
|---|---|---|
| **工具类测试** | ⭐⭐⭐⭐⭐ | 80%+ 覆盖 |
| **枚举类测试** | ⭐⭐⭐⭐ | 40% 覆盖 |
| **Service 测试** | ⭐ | 0% 覆盖 |
| **Controller 测试** | ⭐ | 0% 覆盖 |
| **Mapper 测试** | ⭐ | 0% 覆盖 |
| **集成测试** | ⭐⭐⭐ | 需改进 |
| **测试规范** | ⭐⭐⭐⭐ | 命名清晰 |

---

_本轮审查方式：测试文件全量扫描 + 覆盖率估算 + Mock 策略分析 + 最佳实践建议。_
