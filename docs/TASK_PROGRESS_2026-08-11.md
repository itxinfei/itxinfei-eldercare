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
