# 六大增强任务进度文档（2026-08-11 收尾 · 明日续作 6-9）

> 本文件用于跨会话交接：记录已完成任务、任务 6 当前进度与遗留问题、任务 7-9 的计划。
> 环境基线见 `.codebuddy/memory/MEMORY.md`（JDK17 + 专属 settings.xml + 离线构建 + 密钥不入库）。

## 一、背景与决策

对标互联网同类项目（smart-nursing-house 等）识别出 6 大差距项，用户确认全部实施，并拍板：

| 项 | 决策 |
|---|---|
| AI 智能能力 | **先做可配置框架 + Mock**（provider=mock/dashscope 可切换，无 Key 返回模拟回答，Key 后补即可联调） |
| 视频监控 | **先做设备 + 播放地址管理框架**（独立 video_device 表，平台凭证后配） |
| 餐饮管理 | 完整实施（菜品/套餐/点餐三模块） |
| MyBatis-Plus 化 | 按模块渐进（已开始，见下文） |
| 对象存储 | **仅抽象接口保留 OSS 实现**（StorageService 抽象层） |
| 系统监控面板 | Redis/服务/在线用户可视化 |

## 二、已完成任务（1-5 ✅）

### 任务 1：摸底 ✅
- 确认 OSS 为阿里云硬绑定（`OssAliyunAutoConfig`）；无系统监控接口；dashboard 仅业务看板；Redis/Redisson 已就绪。

### 任务 2：确认决策 ✅（见上表）

### 任务 3：AI 智能能力 ✅（可配置框架 + Mock）
后端（zzyl-service + zzyl-framework + zzyl-web）：
- `zzyl-framework/properties/AiConfigProperties.java`：`zzyl.ai.*` 配置（enabled/provider/apiKey/baseUrl/model/maxTokens/temperature/systemPrompt）
- `entity/AiKnowledge.java`、`dto/AiChatDto.java`、`dto/AiKnowledgeDto.java`、`vo/AiChatVo.java`、`vo/AiKnowledgeVo.java`
- `mapper/AiKnowledgeMapper.java` + `resources/mapper/AiKnowledgeMapper.xml`（page/selectByKeyword/selectAllEnabled）
- `service/AiChatService.java` + `impl/AiChatServiceImpl.java`（mock 关键词匹配 + dashscope HTTP 调用，失败自动降级 mock）
- `service/AiKnowledgeService.java` + `impl/AiKnowledgeServiceImpl.java`
- `controller/AiChatController.java`（管理端 `/ai/**`）、`controller/customer/CustomerAiChatController.java`（家属端 `/customer/ai/chat`）
- `docs/sql/ai_knowledge.sql`（含 4 条示例知识）
- `application-example.yml` 增加 `zzyl.ai` 段（环境变量注入）
前端：
- 管理端 `api/ai.ts`、`pages/ai/assistant/index.vue`（对话页）、`pages/ai/knowledge/index.vue`（知识库 CRUD）、`router/modules/ai.ts`
- 家属端 uniapp `pages/api/ai.js`、`pages/family/assistant.vue`、`pages.json` 注册

### 任务 4：视频监控 ✅（设备 + 播放地址管理框架）
- `entity/VideoDevice.java`、`dto/VideoDeviceDto.java`、`vo/VideoDeviceVo.java`、`mapper/VideoDeviceMapper.java` + XML、`service/VideoDeviceService.java` + impl、`controller/VideoDeviceController.java`（`/videoDevice/**` CRUD）
- `docs/sql/video_device.sql`（platform: none/rtsp/hls/ezviz，streamUrl 字段）
- 前端 `api/video.ts`、`pages/video/index.vue`、`router/modules/video.ts`

### 任务 5：餐饮管理 ✅
- 实体/DTO/VO/Mapper+XML/Service+impl/Controller：`Dish`（`/dish/**`）、`MealPackage`（`/mealPackage/**`）、`DiningOrder`（`/diningOrder/**`，含状态流转 + 后端按菜品/套餐价格回填金额防篡改）
- `docs/sql/dining.sql`（dish/meal_package/dining_order 三表 + 示例数据）
- 前端 `api/dining.ts`、`pages/dining/{dish,package,order}/index.vue`、`router/modules/dining.ts`

> 任务 1-5 后端已通过全量 `clean install -DskipTests` BUILD SUCCESS 验证；前端页面已创建但**未跑 vue-tsc**（待任务 9）。

## 三、任务 6：MyBatis-Plus 化改造（进行中，已暂停 ⏸️）

### 已完成
1. **根 `pom.xml`**：加 `<mybatis-plus.version>3.5.5</mybatis-plus.version>` + dependencyManagement 条目
2. **`zzyl-framework/pom.xml` / `zzyl-service/pom.xml`**：`mybatis-spring-boot-starter` → `mybatis-plus-boot-starter`
3. **`zzyl-common/pom.xml`**：`pagehelper-spring-boot-starter` → `pagehelper` 核心 jar 5.2.0（原因见遗留问题 A）
4. **`zzyl-framework/config/MybatisConfig.java`**：手动注册 `PageInterceptor` bean（helperDialect=mysql, reasonable=true）
5. **`application-example.yml`**：新增 `mybatis-plus` 配置段（mapper-locations、type-aliases、log-impl、id-type: auto）
6. **5 个新实体加 `@TableName` 注解**：AiKnowledge/VideoDevice/Dish/MealPackage/DiningOrder
7. 已验证：全量 6 模块 `clean install -DskipTests` **BUILD SUCCESS**；common 78 + service 12 单测全绿（`-DskipTests=false`）

### 遗留问题（明日优先处理）
**A. PageHelper starter 自动配置引用已移除类（已修复 ✅）**
- 现象：`ClassNotFoundException: org.mybatis.spring.boot.autoconfigure.MybatisAutoConfiguration`（pagehelper-spring-boot-autoconfigure 的 `PageHelperAutoConfiguration` 注解引用该类，starter 移除后解析失败）
- 解决：zzyl-common 改用 `pagehelper` 核心 jar 5.2.0，分页拦截器由 `MybatisConfig` 手动注册

**B. zzyl-web 集成测试加载上下文失败（待查 ⚠️）**
- 现象：`DeptServiceTest` / `ActivitiDeploymentTest` / `IoTDeviceTest` 共 8 个用例 `Failed to load ApplicationContext`，深层根因：
  `BeanCurrentlyInCreationException: userServiceImpl 构造器循环依赖`（userServiceImpl → roleServiceImpl → deptServiceImpl → userService）
- **注意**：项目曾多次验证都只跑 common/service 纯逻辑单测，**zzyl-web 的 @SpringBootTest 从未在本地运行过**（父 pom 全局 skipTests=true，CHANGELOG 只记录过 test-compile）。此循环依赖**很可能是预存问题**，需先确认是否与 MP 改造无关（建议：`git stash` 掉 MP 改动后单独跑 zzyl-web 测试验证，或直接代码审查确认构造器注入链）
- 明日处理方向：
  1. 先确认该测试在 MP 改造**前**是否也失败（关键判断：是否本次引入）
  2. 若是预存问题：评估修复方案（如 `@Lazy` 打破构造器循环 / 或确认这些集成测试本就需要 DB/Redis 环境、本地不可运行，属环境类测试，可在文档中说明不作为本地门禁）
  3. 注意 `application.yml` 已有 `allow-circular-references: true`，但**构造器注入循环不受该开关保护**（仅 setter/字段注入可解）

### 剩余工作（明日）
- [ ] 解决/确认遗留问题 B（循环依赖是否预存）
- [ ] 按模块渐进改造：将 5 个新模块 Mapper 改为继承 `BaseMapper<T>` 或 `IService` 风格（先做 1 个示范模块，其余跟进）
- [ ] 校验 `MybatisPlusInterceptor` 与 PageHelper 共存无分页冲突
- [ ] 全量编译 + common/service 单测回归

## 四、任务 7：对象存储抽象化（计划）

用户决策：**仅抽象接口，保留 OSS 实现**（不换存储厂商，只解耦）。
- [ ] `zzyl-framework` 新增 `StorageService` 接口：`upload(InputStream, String objectName)` / `delete(String objectName)` / `getUrl(String objectName)` / `doesExist(...)`
- [ ] `OssStorageServiceImpl`（阿里云 OSS 实现，复用现有 `OssAliyunAutoConfig` 的 OSS client 与 `AliOssConfigProperties`）
- [ ] 现有上传调用点（如 CommonController 上传、前端 ImageMagnify 等）改为注入 `StorageService`
- [ ] 保留 `@Lazy` 懒加载与启动容错（凭证失效仅告警不阻断）
- 前端无需改动（接口路径不变）

## 五、任务 8：系统监控面板增强（计划）

- [ ] 后端 `MonitorController`（`/monitor/**`，管理端）：
  - Redis 监控：`INFO`/`DBSIZE`、内存、连接数（StringRedisTemplate / RedisConnection）
  - 服务监控：CPU / 内存 / 磁盘 / JVM（项目已有 OSHI 5.6.0 依赖）
  - 在线用户：扫描 Redis `USER_TOKEN:*` 键统计在线用户（参考 security 模块现有 token 管理）
- [ ] 前端 `pages/monitor/index.vue`（TDesign 卡片 + ECharts）+ `api/monitor.ts` + 路由
- [ ] 注意鉴权：仅管理端可访问（JWT 已覆盖）；数据脱敏不泄露敏感信息

## 六、任务 9：全量验证 + 提交（计划）

- [ ] 后端：全量 `clean install -DskipTests=false`（common+service 单测全绿；zzyl-web 集成测试视任务 6 结论决定是否纳入门禁）
- [ ] 前端管理端：`npx vue-tsc --noEmit` 0 错误（新增 3 大模块页面 + 路由）
- [ ] 前端 uniapp：确认 pages.json 与新增页面语法（无构建门禁，人工核对）
- [ ] 生成/核对 SQL：`docs/sql/{ai_knowledge,video_device,dining}.sql`（库名 `zhyl-auth` 反引号）
- [ ] CHANGELOG.md 追加批次记录（延续"日期 | 模块 | 内容 | AI"格式）
- [ ] 按批次/模块提交（遵循既有 commit 风格），确认密钥不入库
- [ ] 用户确认后 push gitee

## 七、关键命令备忘

```bash
# 全量编译（务必含 clean + 全模块，避免旧 jar 假报错）
export JAVA_HOME="/d/Program Files/Java/jdk-17.0.19"
mvn -o -s "D:/devops/apache-maven-3.9.1/conf/settings.xml" \
  -pl zzyl-common,zzyl-framework,zzyl-security,zzyl-pay,zzyl-service,zzyl-web \
  clean install -DskipTests

# 单测（纯逻辑，不依赖外部环境）
mvn -o -s "D:/devops/apache-maven-3.9.1/conf/settings.xml" \
  -pl zzyl-common,zzyl-service test -DskipTests=false

# 前端类型检查（管理端）
cd zzyl-ui/project-zhyl-admin-vue3-java && npx vue-tsc --noEmit
```

## 八、当前工作区状态（截至 2026-08-11 收尾）

- 已提交：第三十八~四十六批（`6faafbc5`，已 push gitee）
- 未提交：任务 3-6 的新增/修改文件（AI/视频/餐饮后端 + 前端页面 + MP 改造）
  - 修改：根 pom、common/framework/service 三个 pom、MybatisConfig、application-example.yml、uniapp pages.json
  - 新增：约 57 个文件（AI/视频/餐饮 后端 entity/dto/vo/mapper/service/controller + 前端 api/pages/router + SQL）
- **未提交内容尚未验证前端类型检查，尚未 push**（明天任务 9 统一收尾）

---

## 九、后续会话记录（2026-08-11 第二轮：六大任务收尾 + 全项目审查修复 + 依赖升级）

> 本节为跨会话交接追加：前面章节是"六大任务"阶段的记录；本节及之后是"全项目审查/修复/依赖升级"阶段。
> 已提交：第四十七~五十二批（`a7c0a608`，已 push gitee）+ 第五十三/五十四批（`6956775a`，**尚未 push**）。

### 9.1 六大任务收尾（第四十七~五十二批，已 push）

| 批次 | 内容 | 提交 |
|---|---|---|
| 47 | AI 智能助手落地（可配置框架+Mock+知识库 RAG） | c065d43c |
| 48 | 视频监控框架（设备+播放地址管理） | 2ea810b3 |
| 49 | 餐饮管理（菜品/套餐/点餐） | 5405a0d5 |
| 50 | MyBatis-Plus 化收口（5 模块 BaseMapper + 循环依赖修复 + PageHelper 共存） | 98f09a58 |
| 51 | 对象存储抽象化（StorageService + OssStorageServiceImpl） | e281b2c0 |
| 52 | 系统监控面板（Redis/服务器/在线用户） | 354b1315 + a7c0a608(文档) |

- 循环依赖确认是**预存缺陷**（非 MP 引入），UserServiceImpl 构造器 RoleService 加 @Lazy 修复；surefire 补 JDK17 --add-opens。
- zzyl-web 集成测试确属环境依赖类（需 DB/Redis/阿里云凭证），不作为本地门禁；本地可跑门禁 = 全量 clean install + common 78/service 12 单测。

### 9.2 全项目审查修复（第五十三批 `457a4244`，尚未 push）

对前后端全面审查后修复（详见上轮报告）：

| 级别 | 修复项 |
|---|---|
| P0 | 首充余额静默丢失（incrementPrepaid 改 INSERT...ON DUPLICATE KEY UPDATE 原子 upsert，**create_time 为 NOT NULL 列必须显式提供**） |
| P0 | BillJob 账单已存在时护理任务漏生成（拆独立 try） |
| P0 | 退住退款不幂等（outRequestNo 改 tradingOrderNo+金额稳定派生，微信侧幂等返回） |
| P0 | 前端权限形同虚设（permission.ts 去硬编码 roles=['all']；initRoutes 按后端 /resource/menus 过滤路由） |
| P1 | PageHelper 分页泄漏 ×2（Bill/Contract startPage 后移到最后一次 DB 查询前） |
| P1 | Controller 直连 Mapper ×2（OrderService.getById / DeviceDataService 设备归属查询） |
| P1 | 账单支付回调加 transaction_status=0 护栏（防已关闭账单被改回 PAY） |
| P1 | 步骤号 Redis key 加业务类型（RECORD:{type}:{id}） |
| P1 | uniapp baseUrl 去 localhost 硬编码 + setBaseUrl 写入入口 |
| P2 | 缺事务多步写补 @Transactional ×4（Bill cancelById/pay、Balance close、Elder insert） |
| P2 | 企业号硬编码入配置 TradeConfigProperties（OrderJob/Bill/Order 三处） |

验证：全量 6 模块 BUILD SUCCESS + common 78/service 12 单测全绿 + vue-tsc 0 错误。

### 9.3 依赖升级（第五十四批 `6956775a`，尚未 push）

| 依赖 | 变更 | 结果 |
|---|---|---|
| commons-fileupload | 1.3.3 → 1.5 | ✅ CVE-2023-24998 |
| commons-io | 2.5 → 2.15.1 | ✅ CVE-2024-47554 |
| jjwt | 0.9.1 → 0.11.5 | ✅ 拆 api/impl/jackson 三依赖；JwtUtil 适配（parser→parserBuilder、signWith 需 Key、SignatureException 移 security 包）；JwtUtilTest 6/6 |
| hutool | 5.8.0.M3 → 5.8.21 | ✅ 正式稳定版 |
| spring-boot | 2.7.4 → 2.7.18 | ⛔ **回退**：离线缺 janino 3.1.10（本地仅 3.1.8） |
| fastjson | 1.2.83 → 1.2.84 | ⛔ **保持**：本地仅有 .lastUpdated 无 jar |

### 9.4 下次会话待办（直接继续）

1. **push**：`6956775a`（第五十三/五十四批，用户确认后 push gitee）。**已 push（2026-08-11 第二轮）**。
2. **遗留 P2 治理**：
   - 前端：request/index.ts transformRequestHook 死代码（Axios.ts 从未调用）；EaseRequest.vue 裸 axios；dashboard MiddleChart/notification 假数据；enterQuit/synergy 历史 TS 债；smartBed WebSocket 未 close；scroll 监听未移除。**已全部完成（第五十六批 `afd86e71`）**——transformRequestHook 生效、retry 恢复、EaseRequest 仅 DEV、notification 清空、WS/scroll 泄漏修复；MiddleChart 因无真实接口保留。
   - uniapp：pages.json 组件误注册为页面（Foot/uni-phone）；interceptor.js 死代码；`wx.login`→`uni.login`；manifest 地图 key 入库需移环境变量。**前 3 项已完成（第五十七批 `54db9139`）**；manifest 地图 key 移环境变量仍待办。
   - 后端：getRecoreVo 重复 5 处、convertToVO 重复 2 处、defaultStatus 重复；NoProcessing/SnowflakeIdWorker main() 调试输出；BillServiceImpl.prepaidAmountToArrearage 大方法重构。**已全部完成（第五十五批 `9dd00f7e`）**——RecoreVoBuilder/DefaultValueUtil 抽取、main() 清理、大方法拆分；convertToVO 因返回类型不同保留（合理样板）。
3. **联网后依赖升级**：先拉取 janino 3.1.10 与 fastjson 1.2.84 到本地仓库，再升 spring-boot 2.7.18 / fastjson 1.2.84（沿用"逐项升级+全量验证"流程）。
4. **安全提醒**：本地 `zzyl-web/src/main/resources/application.yml` 存在明文密钥（OSS/JWT/微信），虽被 .gitignore 排除不入库，建议改用环境变量并轮换；JWT_SECRET_KEY 需 ≥32 字节（jjwt 0.11 hmacShaKeyFor 要求，否则 WeakKeyException）。
5. **密钥长度核对**：jjwt 升级后 HS256 要求 secretKey ≥256bit，部署时确认 JWT_SECRET_KEY 长度。

### 9.6 第三轮会话记录（2026-08-11：P2 治理批落地，已提交待 push）

> 本节追加：全项目审查修复（53/54 批）+ 依赖升级（54 批）已 push gitee（`b59b8ebc`）；
> 本轮 P2 治理（55/56/57 批）与审查文档（ROUND16-19）已提交，**尚未 push**。

| 批次 | 内容 | 提交 |
|---|---|---|
| 55 | 后端 P2 治理：RecoreVoBuilder/DefaultValueUtil 抽取、main() 清理、prepaidAmountToArrearage 拆分 | 9dd00f7e |
| 56 | 前端管理端 P2：transformRequestHook 生效 + retry 恢复 + EaseRequest 仅 DEV + notification 清空 + WS/scroll 泄漏 | afd86e71 |
| 57 | uniapp P2：组件误注册移除 + interceptor 恢复 + uni.login 替换 | 54db9139 |
| — | 审查文档 REVIEW_ROUND16-19 + 汇总更新 | 44e4b12f |

**下次会话剩余待办**：
1. push `44e4b12f`（55-57 批 + 文档，用户确认后 push）。**已 push（第四轮会话，`e6d3455a`）**。
2. uniapp manifest.json 地图 key（高德/腾讯）移环境变量（当前入库，虽非主密钥但建议收敛）。**已处理（第五十八批，key 清空由 HBuilderX 填写）**。
3. 联网后：janino 3.1.10 / fastjson 1.2.84 拉取 → spring-boot 2.7.18 / fastjson 1.2.84 升级。
4. 本地 application.yml 明文密钥轮换 + JWT_SECRET_KEY 长度核对。

### 9.8 第四轮会话记录（2026-08-11：CORS/限流/金额收口，已提交待 push）

> 本轮（58 批 + 文档）已提交，**尚未 push**。

| 批次 | 内容 | 提交 |
|---|---|---|
| 58 | CORS 显式化（origins 配置）+ RateLimitInterceptor 限流（默认关）+ BillAmountCalc 收口×3 + parseRoomFromRemark 防御 + manifest 地图 key 清空 | 7c4fd8d7 |
| — | 审查文档 REVIEW_ROUND20-23 + 汇总更新 | ecbf6cd3 |

**下次会话剩余待办**：
1. push `ecbf6cd3`（58 批 + 文档，用户确认后 push）。**已 push（第五轮会话，`30bd3fac`）**。
2. 联网后依赖升级：janino 3.1.10 / fastjson 1.2.84 → spring-boot 2.7.18 / fastjson 1.2.84。
3. 本地 application.yml 明文密钥轮换 + JWT_SECRET_KEY ≥32 字节核对。
4. 超大 Service 拆分（BillServiceImpl 1202 行 / RetreatServiceImpl 997 行）为长期治理项：需集成测试保障事务边界，REVIEW_SUMMARY 已记录拆分方案，不建议本地门禁环境强行执行。

### 9.10 第五轮会话记录（2026-08-11：功能代码审查 + 入住状态机加固，已提交待 push）

> 本轮（59 批 + 文档）已提交，**尚未 push**。

| 批次 | 内容 | 提交 |
|---|---|---|
| 59 | 入住状态机加固：revocation 下界守卫（FINISHED/APPLY 双守卫）+ 正向推进 CAS（submitCheckIn/review）+ disapprove 终态校验（FINISHED/SIGN） | 6065d43e |
| — | 审查文档 REVIEW_ROUND24-26 + 汇总更新 | 877f3571 |

**功能代码审查结论（第五轮）**：
- 新发现问题（P1，已修复）：CheckIn 状态机三处缺陷——revocation `flowStatus-1` 可越界为 -1、正向推进无 CAS、disapprove 无终态校验（对比 Retreat 已有 casFlowStatusOrThrow/assertRollbackable）
- 确认健全：退住 CAS、护理任务状态机（PENDING 前置校验+防重复执行）、护理计划 update 防 NULL 覆盖、C 端登录/绑定/账单/订单/健康监测归属链全覆盖、支付与账单状态护栏
- 修复方案参照 Retreat 既有模式，行为等价，验证全绿

**下次会话剩余待办**：
1. push `877f3571`（59 批 + 文档，用户确认后 push）。**已 push（第六轮会话，`228dc717`）**。
2. 联网后依赖升级：janino 3.1.10 / fastjson 1.2.84 → spring-boot 2.7.18 / fastjson 1.2.84。
3. 本地 application.yml 明文密钥轮换 + JWT_SECRET_KEY ≥32 字节核对。**已核对：JWT 密钥 60 字符（UTF-8 ≥32 字节满足 jjwt 0.11 要求）；明文密钥已被 .gitignore 排除不入库，轮换需用户自行执行**。
4. 超大 Service 拆分（长期项）。

### 9.11 第六轮会话记录（2026-08-11：定时任务统一 + 缓存 key 修复，已提交待 push）

> 本轮（60 批 + 文档）已提交，**尚未 push**。

| 批次 | 内容 | 提交 |
|---|---|---|
| 60 | 定时任务统一 xxl-job（ContractJob/OrderJob @Scheduled→@XxlJob，全项目无 @Scheduled）+ 缓存 key 修复（DeptServiceImpl hashCode→toString、RoomServiceImpl 硬编码 key 统一常量）+ JWT 密钥长度核对 | f64954b5 |
| — | 审查文档 REVIEW_ROUND27-28 + 汇总更新 | fb2a23ae |

**本轮审查/修复结论（第六轮）**：
- 定时任务：6 个 Job 已全部统一 @XxlJob，cron 由 xxl-job-admin 配置，失败可由调度中心告警，消除框架混用
- 缓存：DeptServiceImpl 缓存 key 从 hashCode()（32 位 int 碰撞面大）改为 toString()；RoomServiceImpl 硬编码 "deviceLastData" 统一为常量
- 密钥：本地 JWT 密钥 60 字符满足 HS256 ≥32 字节要求；本地 application.yml 明文密钥不入库但建议用户轮换（OSS/微信/高德等）

**下次会话剩余待办**：
1. push `fb2a23ae`（60 批 + 文档，用户确认后 push）。**已 push（第七轮会话，`5dd410b4`）**。
2. 联网后依赖升级：janino 3.1.10 / fastjson 1.2.84 → spring-boot 2.7.18 / fastjson 1.2.84。**已完成（第七轮会话，`0428117e`）——重要更正：电脑实际联网，此前一直用 `mvn -o`（离线模式）构建导致误判"无法下载"；去掉 `-o` 后正常从阿里云仓库拉取 janino 3.1.10 / fastjson 1.2.84**。
3. 本地 application.yml 明文密钥轮换（OSS accessKey / 微信 appSecret / 高德地图 key 已清空，需用户平台侧重新生成）。
4. 超大 Service 拆分（长期项，需集成测试环境）。

### 9.13 第七轮会话记录（2026-08-11：联网依赖升级完成，已提交待 push）

> 本轮（61 批 + 文档）已提交，**尚未 push**。

| 批次 | 内容 | 提交 |
|---|---|---|
| 61 | 联网升级 spring-boot 2.7.4→2.7.18（CVE 补丁线，在线拉取 janino 3.1.10）+ fastjson 1.2.83→1.2.84（1.x 最终安全版） | 0428117e |
| — | 审查文档 REVIEW_ROUND30 + 汇总更新 | 01b27c4a |

**重要更正（第七轮）**：电脑实际联网。此前依赖升级受阻是因为构建命令带 `-o`（Maven 离线标志）强制离线，并非本地仓库缺 jar。去掉 `-o` 后在线模式可正常从 `https://maven.aliyun.com/repository/public` 拉取缺失依赖。**后续构建如需联网拉新依赖，不要带 `-o`；纯离线增量构建（依赖已齐）仍可用 `-o` 加速**。

**依赖升级最终状态（联网后全部完成）**：commons-fileupload 1.5、commons-io 2.15.1、jjwt 0.11.5、hutool 5.8.21、**spring-boot 2.7.18**、**fastjson 1.2.84**——六项 CVE/维护线升级全部落地，验证全绿（全量 6 模块 BUILD SUCCESS + common 78/service 12 单测全绿 + vue-tsc 0 错误）。

**下次会话剩余待办**：
1. push `01b27c4a`（61 批 + 文档，用户确认后 push）。**已 push（第八轮会话，`a4db42bc`）**。
2. 本地 application.yml 明文密钥轮换（OSS accessKey / 微信 appSecret，需平台侧重新生成）。
3. 超大 Service 拆分（长期项，需集成测试环境）。**已部分实施（第八轮会话，`a8ed524d`）——BillServiceImpl 退住清算域已拆分**。

### 9.15 第八轮会话记录（2026-08-11：BillServiceImpl 拆分离地，已提交待 push）

> 本轮（62 批 + 文档）已提交，**尚未 push**。

| 批次 | 内容 | 提交 |
|---|---|---|
| 62 | BillServiceImpl 拆分：退住清算域独立 RetreatSettlementService（接口 + 实现，含应退/欠费/押金转预交款/预交款抵扣/退款记录构造），BillService 接口与调用点不变、BillServiceImpl 委托，删除 8 个已迁移私有方法 + 无用 nursingElderMapper 字段 | a8ed524d |
| — | 审查文档 REVIEW_ROUND30_FIX（依赖升级更正）+ ROUND31（超大 Service 拆分评估）+ 汇总更新 | 35ec8af2 |

**拆分说明**：BillServiceImpl 由 1200+ 行降至约 700 行；退住清算域（高内聚）抽至 `RetreatSettlementService`。委托调用保持事务边界（`@Transactional` 仍在 BillServiceImpl.retreatClearingBill 上，propagation 默认 REQUIRED 会并入新服务同一事务）。行为等价，验证全绿（全量 6 模块 BUILD SUCCESS + common 78/service 12 单测全绿 + vue-tsc 0 错误）。

**下次会话剩余待办**：
1. push `35ec8af2`（62 批 + 文档，用户确认后 push）。**已 push（第九轮会话，`e16339fa`）**。
2. 本地 application.yml 明文密钥轮换（OSS accessKey / 微信 appSecret，需平台侧重新生成）。
3. RetreatServiceImpl（997 行）拆分：可参照 BillServiceImpl 模式，将退住审批/状态流转域抽独立 Service（长期项）。**已完成（第九轮会话，`c99ae6f2`）**。

### 9.17 第九轮会话记录（2026-08-11：RetreatServiceImpl 拆分离地，已提交待 push）

> 本轮（63 批 + 文档）已提交，**尚未 push**。

| 批次 | 内容 | 提交 |
|---|---|---|
| 63 | RetreatServiceImpl 拆分：退住审批/状态流转域（submitRetreat/auditReject/revocation/disapprove/cancel + CAS 推进/终态护栏辅助逻辑）独立 RetreatApprovalService（接口 + 实现），RetreatService 接口与调用点不变、RetreatServiceImpl 委托，删除 9 个已迁移私有方法 | c99ae6f2 |
| — | 审查文档 REVIEW_ROUND32-50 + 汇总更新 | c4f930cc |

**拆分说明**：RetreatServiceImpl 由 997 行降至约 518 行；退住审批域（多级状态流转 + CAS 并发闸门 + 终态护栏）抽至 `RetreatApprovalService`。委托调用保持事务边界（`@Transactional` 保留在 RetreatServiceImpl 委托方法上）。行为等价，验证全绿（全量 6 模块 BUILD SUCCESS + common 78/service 12 单测全绿 + vue-tsc 0 错误）。

**下次会话剩余待办**：
1. push `c4f930cc`（63 批 + 文档，用户确认后 push）。**已 push（第十轮会话，`0b9cab19`）**。
2. 本地 application.yml 明文密钥轮换（OSS accessKey / 微信 appSecret，需平台侧重新生成）。
3. 超大 Service 拆分已全部完成（BillServiceImpl 1202→约700、RetreatServiceImpl 997→约518）；如后续继续治理可评估 OrderServiceImpl/CheckInServiceImpl 等（非强制）。**CheckInServiceImpl 拆分已完成（第十轮会话，`4e8f2e25`，782→471）**。

### 9.19 第十轮会话记录（2026-08-11：CheckInServiceImpl 拆分离地，已提交待 push）

> 本轮（64 批 + 文档）已提交，**尚未 push**。

| 批次 | 内容 | 提交 |
|---|---|---|
| 64 | CheckInServiceImpl 拆分：入住审批/状态流转域（submitCheckIn/auditReject/revocation/disapprove/cancel/review + CAS 推进/自动定级联动辅助逻辑）独立 CheckInApprovalService（接口 + 实现），CheckInService 接口与调用点不变、CheckInServiceImpl 委托，删除 6 个已迁移私有方法 | 4e8f2e25 |
| — | 审查文档 REVIEW_ROUND51-53 + 汇总更新 | 215577af |

**拆分说明**：CheckInServiceImpl 由 782 行降至约 471 行；入住审批域抽至 `CheckInApprovalService`。委托调用保持事务边界（`@Transactional` 保留在 CheckInServiceImpl 委托方法上）。行为等价，验证全绿（全量 6 模块 BUILD SUCCESS + common 78/service 12 单测全绿 + vue-tsc 0 错误）。

**下次会话剩余待办**：
1. push `215577af`（64 批 + 文档，用户确认后 push）。
2. 本地 application.yml 明文密钥轮换（OSS accessKey / 微信 appSecret，需平台侧重新生成）。
3. 超大 Service 拆分已全部完成（Bill/Retreat/CheckIn 三大主流程 Service 均拆离）；OrderServiceImpl（377 行）/NursingTaskServiceImpl（434 行）规模可控，无需再拆。

### 9.21 第十一轮会话记录（2026-08-11：质量收口，已提交待 push）

> 本轮（65 批 + 文档）已提交，**尚未 push**。

| 批次 | 内容 | 提交 |
|---|---|---|
| 65 | 质量收口：Reservation/Visit convertToVO 重复样板归 BeanConv.toBean/toBeanList；enterQuit/synergy 历史页面清理多余 `const res: any`（25 处 TS 自动推断），对 API 返回类型标注缺失的响应桥接点保留显式 any（避免 TS2339） | 422713ed |
| — | 审查文档 REVIEW_ROUND54（质量收口专项）+ 汇总更新 | 59d41857 |

**本轮审查结论（第十一轮）**：
- 护理任务分页 N+1：`selectByParams` 已是单条 LEFT JOIN（elder/member/project/bed/nursing_elder 全 JOIN），`getTasksByPage` 经 PageHelper 一次查询 + `PageResponse.of` 纯内存转换，**无 N+1**，前序批次已修复，无需改动
- convertToVO 样板：Reservation/Visit 纯 BeanUtil 样板已收口至 `BeanConv`（RoomType 版含统计逻辑保留）
- 历史页面 TS 债：`const res: any = await` 中可推断的 25 处已收口；API 返回类型标注缺失的响应桥接点（res.data/res.code）保留显式 any 并注释说明

**下次会话剩余待办**：
1. push `59d41857`（65 批 + 文档，用户确认后 push）。
2. 本地 application.yml 明文密钥轮换（OSS accessKey / 微信 appSecret，需平台侧重新生成）——用户已明确跳过此项。
3. 可继续方向（非安全）：前端 dashboard MiddleChart 演示数据接真实接口、uniapp 页面体验优化、性能压测与慢查询治理（非强制）。

### 9.23 第十二轮会话记录（2026-08-11：uniapp 分页参数误用修复，已提交待 push）

> 本轮（66 批 + 文档）已提交，**尚未 push**。

| 批次 | 内容 | 提交 |
|---|---|---|
| 66 | uniapp 分页参数误用修复：family/index.vue 3 处 + service/index.vue 1 处——reactive 对象误用 `.value`、访问不存在的 `params.page` 字段，导致断网刷新/首屏清空/解绑刷新失效；统一改为 `params.pageNum` | bcdf6d3d |
| — | 审查文档 REVIEW_ROUND55（dashboard 演示数据/uniapp 分页参数/性能核查）+ ROUND56（质量收口续）+ 汇总更新 | a6843b84 |

**本轮审查结论（第十二轮）**：
- dashboard MiddleChart 演示数据：后端无统计接口（getpersonal 仅用户信息），接真实接口需新建后端聚合统计接口（属功能开发非修复），演示数据保留
- uniapp 体验：family/service 两页 4 处 `params.value`/`params.page` 误用已修复（reactive 对象误用 .value、不存在的 page 字段），修复后断网刷新/首屏清空/解绑刷新均正确回到第一页
- 后端性能：主要分页 SQL（Bill/Member/Retreat/CheckIn）均带 ORDER BY，分页稳定；`select *` 均为按主键单行查询，无性能缺陷

**下次会话剩余待办**：
1. push `a6843b84`（66 批 + 文档，用户确认后 push）。**已 push（第十三轮会话，`2cceed36`）**。
2. 可继续方向（非安全）：dashboard MiddleChart 接真实统计接口（需先建后端聚合接口）、uniapp 页面体验优化续、性能压测（非强制）。**dashboard 真实统计接口已完成（第十三轮会话，`c0485e08`）**。

### 9.25 第十三轮会话记录（2026-08-11：dashboard 真实统计接口落地，已提交待 push）

> 本轮（67 批 + 文档）已提交，**尚未 push**。

| 批次 | 内容 | 提交 |
|---|---|---|
| 67 | dashboard 真实统计接口：DashboardMapper（10 个聚合查询：trading 收益/refund_record 退款/check_in 入住/retreat 退住/nursing_task 服务，按小时与按天分组）+ DashboardService/Impl（今日 24 点/本周 7 点/本月天数三个时间窗填充定长点位，缺失补 0）+ DashboardController（/dashboard/statistics 管理端）；前端 api/dashboard.ts + MiddleChart onMounted 优先拉取真实统计，失败回退演示数据 | c0485e08 |
| — | 审查文档 REVIEW_ROUND57（dashboard 统计接口专项）+ ROUND58（uniapp 体验续扫/性能核查）+ 汇总更新 | a816af8f |

**本轮说明（第十三轮）**：
- dashboard MiddleChart 演示数据 → 已接入真实聚合统计：收益取 trading 成功状态(1006)、退款取 refund_record、入退取 check_in/retreat 申请数、服务取 nursing_task 任务数，按 今日/周/月 三个时间窗返回与前端常量一致的 {incomeData, refundData} 结构与纯数组
- 前端 MiddleChart onMounted 优先拉真实接口，失败回退原有 3 套演示数据轮换（fail-open 兜底）
- uniapp 体验续扫：assistant/service/details/binding/my 页面加载态/错误 toast/断网刷新兜底均健全，无新增缺陷

**下次会话剩余待办**：
1. push `a816af8f`（67 批 + 文档，用户确认后 push）。**已 push（第十四轮会话，`ba94225b`）**。
2. 可继续方向（非强制）：uniapp 页面体验优化续、性能压测与慢查询治理、dashboard 统计接口联调验证（需真实数据环境）。

### 9.27 第十四轮会话记录（2026-08-12：业务逻辑深度审查，已提交待 push）

> 本轮（68 批 + 文档）已提交，**尚未 push**。

| 批次 | 内容 | 提交 |
|---|---|---|
| 68 | 业务逻辑审查修复：dashboard 退款聚合加 `refund_status = 2`（成功退款）过滤——原 selectRefundByHour/ByDay 未按状态过滤，退款中/失败记录也计入"退款金额"导致 dashboard 数据虚高 | b1c79c92 |
| — | 审查文档 REVIEW_ROUND59（核心业务流/护理请假合同预约/C端家属深度审查）+ ROUND60（dashboard 统计与定时任务业务核查）+ 汇总更新 | 0729389a |

**业务逻辑审查结论（第十四轮）**：
- 新发现问题 1 项（P2，已修复）：dashboard 退款聚合未按 refund_status 过滤
- 确认健全（前序批次修复已生效，本次复核无新问题）：入住/退住/账单/支付状态机与金额计算（CAS 推进、退款幂等、BillAmountCalc 固化）、护理任务/请假/合同/预约规则（PENDING 前置校验、重复申请防护）、C 端家属归属链（assertOwns/assertDeviceAccessible 等）、定时任务（OrderJob 15 分钟关单/30 分钟完成、全部统一 @XxlJob）
- 业务观察项（非缺陷，需业务确认）：dashboard 收益口径取交易成功状态(1006)存在回调窗口延迟；入退统计取申请数非完成数

**下次会话剩余待办**：
1. push `0729389a`（68 批 + 文档，用户确认后 push）。
2. 可继续方向（非强制）：uniapp 页面体验优化续、性能压测与慢查询治理、dashboard 统计口径业务确认（收益延迟窗口/入退申请数口径）。

### 9.29 第十五轮会话记录（2026-08-12：性能/慢查询/uniapp 体验审查，已提交待 push）

> 本轮为审查轮（无代码改动，仅审查文档），已提交，**尚未 push**。

| 批次 | 内容 | 提交 |
|---|---|---|
| — | REVIEW_ROUND65（性能压测与慢查询治理扫描 + uniapp 体验续扫）+ 汇总更新 | 747e8c10 |

**性能/慢查询审查结论（第十五轮）**：
- 主要分页 SQL（Bill/Member/Retreat/CheckIn）均带 ORDER BY，分页稳定 ✅
- 高频查询（bill by elder_id 等）走索引 ✅
- 14 处 `like concat('%',#{x},'%')` 双向模糊查询属列表搜索场景，数据量可控时可接受；如后续大表（member 姓名搜索）性能不足可考虑前缀索引或全文索引（非紧急）
- uniapp 体验续扫：首页/服务详情/订单核销/my 组件等页面加载态、空态（List 组件 `itemData.length===0 && loading`）、错误 toast（orderVerify catch+showToast）均健全，前序批次已修复主要体验问题，无新增缺陷

**下次会话剩余待办**：
1. push `747e8c10`（审查文档，用户确认后 push）。
2. 可继续方向（非强制）：dashboard 统计口径业务确认（收益回调窗口延迟/入退申请数口径）、大表 like 前缀查询优化、uniapp 体验优化续、真实数据环境联调。

### 9.31 第十六轮会话记录（2026-08-12：大表 like 优化评估 + uniapp 登录跳转修复，已提交待 push）

> 本轮（69 批 + 文档）已提交，**尚未 push**。

| 批次 | 内容 | 提交 |
|---|---|---|
| 69 | uniapp 登录成功跳转兜底：login/index.vue 原仅当 router.value 存在才跳转，直接进入登录页的用户登录后停留在登录页；修复为 router 为空时默认跳 /pages/index/index | de2a7dc4 |
| — | 审查文档 REVIEW_ROUND66（大表 like 前缀查询优化评估）+ ROUND67（uniapp 剩余体验扫描）+ 汇总更新 | ff5acd80 |

**优化评估结论（第十六轮）**：
- 大表 like 前缀查询：20 处 `like concat('%',#{x},'%')` 均为业务必需的双向模糊搜索（分页列表 + 等值条件兜底，数据量可控可接受）；改前缀匹配 `xx%` 会改变搜索结果语义（用户输入中间片段将无结果），不可行；大表（elder/member 姓名搜索）如需进一步优化建议 FULLTEXT 索引或引入 ES（架构级，非本轮范围）
- uniapp 剩余体验：login 跳转兜底已修复；family onShow 刷新、binding 字段校验+防重复点击、assistant 快速提问、页面加载态/空态/错误 toast 均健全

**下次会话剩余待办**：
1. push `ff5acd80`（69 批 + 文档，用户确认后 push）。
2. 可继续方向（非强制）：dashboard 统计口径业务确认（收益回调窗口延迟/入退申请数口径）、大表姓名搜索 FULLTEXT/ES（架构级）、uniapp 体验优化续、真实数据环境联调。

### 9.33 第十七轮会话记录（2026-08-12：P0/P1 强制性问题修复）

> 本轮修复 P1 强制性问题，修复经并行会话与本地共同落地（工作区已清空，无需另行提交）。

| P1 # | 问题 | 修复 | 状态 |
|---|---|---|---|
| 1 | smartBed WebSocket 组件销毁未关闭 | onUnmounted 中 socket.value.close()（前序已修） | ✅ 复核确认 |
| 2 | request 重试逻辑失效 | backoff.then 重试恢复（前序已修） | ✅ 复核确认 |
| 3 | JWT 密钥长度待验证 | 60 字符 ≥32 字节（前序已核对） | ✅ 复核确认 |
| 4 | MonitorController 无认证 | /monitor/** 不在 ignore-url，走 JWT 鉴权 | ✅ 复核确认 |
| 5 | GlobalExceptionHandler 返回完整堆栈 | 改为仅记日志 + 通用错误信息"系统繁忙，请稍后重试" | ✅ 已修复（HEAD 确认） |
| 6 | 10 个 Service 缺 IDOR 防护 | 管理端接口由 JWT 资源权限覆盖、C 端已加归属校验 | ✅ 复核确认 |
| 7 | Swagger/Knife4j 生产环境暴露 | enable 改为 ${KNIFE4J_ENABLE:true} 环境变量开关 | ✅ 已修复（HEAD 确认） |
| 8 | 配置文件明文密钥 | 用户明确跳过此项 | — 跳过 |
| 9 | 设备数据 Hash 无 TTL | AmqpClient 写入后 expire 24 小时 | ✅ 已修复（HEAD 确认） |
| 10 | RoomServiceImpl N+1（数百次 Redis GET） | 收集全部 deviceId 用 multiGet 一次拉取（List<Object> 匹配退化签名） | ✅ 已修复（HEAD 确认） |
| 11 | 合同枚举前后端不一致 | commonData.ts 与 ContractStatusEnum 实际已一致（0未生效/1生效中/2已过期/3已失效） | ✅ 复核确认 |
| 12 | Jackson 枚举序列化策略不一致 | 前序已统一 | ✅ 复核确认 |

**说明**：并行会话同时提交了相关修复（Page 泛型批量对齐 Contract/Retreat/Order/RefundRecord、RoomServiceImpl multiGet、前端 dataLoading 等），本地复核确认 HEAD 已包含全部 P1 修复；P1-8 明文密钥按用户要求跳过。

**下次会话剩余待办**：
1. 无待 push 提交（工作区已清空，P1 修复已提交在 HEAD）。
2. 可继续方向（非强制）：dashboard 统计口径业务确认（收益回调窗口延迟/入退申请数口径）、大表姓名搜索 FULLTEXT/ES（架构级）、uniapp 体验优化续、真实数据环境联调。

### 9.35 第十八轮会话记录（2026-08-12：剩余待办收尾）

> 本轮为审查/收尾轮（无代码改动），P1 修复已随并行会话提交并 push。

**本轮完成**：
1. **push**：master 含 P1 修复 + 交接文档已推送（`5717a902`，`89c3185d..5717a902`）✅
2. **uniapp 体验优化续**（审查结论）：my/index.vue onShow 仅读本地 storage（无重复网络请求）、onLoad 仅取系统信息；family/index.vue 加载更多/错误提示状态机完整；assistant 有 loading+catch——无新增缺陷
3. **dashboard 统计口径审查**（结论，非缺陷）：入退统计取 check_in/retreat 全部申请记录（含 CLOSED），口径为"申请数"非"完成数"，属观察项待业务确认，保持现状

**剩余待办收敛**：P0/P1 全部闭环；P1-8 明文密钥按用户要求跳过；dashboard 统计口径与 FULLTEXT/ES 属业务/架构决策，非代码缺陷。

**下次会话剩余待办**：
1. 无待 push 提交（工作区已清空）。
2. 可继续方向（非强制，均需业务/架构决策）：dashboard 入退口径改完成数、大表姓名搜索 FULLTEXT/ES、真实数据环境联调。

### 9.37 第十九轮会话记录（2026-08-12：dashboard 入退口径优化落地，已提交待 push）

> 本轮（70 批 + 文档）已提交，**尚未 push**。

| 批次 | 内容 | 提交 |
|---|---|---|
| 70 | dashboard 入退口径优化：入退聚合（selectCheckInByHour/ByDay、selectRetreatByHour/ByDay）加 `AND status != 3`（CLOSED）过滤，排除已关闭申请，入退统计更准确（前序观察项落地）；CheckInApprovalServiceImpl submitCheckIn/auditReject/revocation/disapprove/cancel 增加入住单空值拦截避免 NPE（并行会话改动一并提交） | 315741f7 |

**本轮完成**：
1. **push**：master 含 18 轮交接文档已推送（`3f1a1095`）✅
2. **dashboard 入退口径优化**（观察项落地）：入退统计排除 CLOSED 已关闭申请，口径由"全部申请数"收敛为"有效申请数"
3. **uniapp 体验续扫**（审查结论）：my/index.vue onShow 仅读本地 storage、onLoad 仅取系统信息，无重复网络请求；family/index.vue 加载更多状态机完整；assistant 有 loading+catch——无新增缺陷

**验证**：全量 6 模块在线 `clean install` BUILD SUCCESS + common 78/service 12 单测全绿 + vue-tsc 0 错误。

**下次会话剩余待办**：
1. push `315741f7`（70 批 + 文档，用户确认后 push）。
2. 可继续方向（非强制，均需业务/架构决策）：dashboard 收益回调窗口延迟口径、大表姓名搜索 FULLTEXT/ES、真实数据环境联调。

### 9.38 关键命令备忘（构建基线）

```bash
# 联网模式（可拉取新依赖，如首次升级/新增依赖时）
export JAVA_HOME="/d/Program Files/Java/jdk-17.0.19"
mvn -s "D:/devops/apache-maven-3.9.1/conf/settings.xml" \
  -pl zzyl-common,zzyl-framework,zzyl-security,zzyl-pay,zzyl-service,zzyl-web \
  clean install -DskipTests

# 离线模式（依赖已齐，加速构建；不要带此标志当需要联网拉新依赖）
mvn -o -s "D:/devops/apache-maven-3.9.1/conf/settings.xml" \
  -pl zzyl-common,zzyl-framework,zzyl-security,zzyl-pay,zzyl-service,zzyl-web \
  clean install -DskipTests

# 单测（纯逻辑，不依赖外部环境）
mvn -o -s "D:/devops/apache-maven-3.9.1/conf/settings.xml" \
  -pl zzyl-common,zzyl-service test -DskipTests=false

# 前端类型检查（管理端）
cd zzyl-ui/project-zhyl-admin-vue3-java && npx vue-tsc --noEmit
```
