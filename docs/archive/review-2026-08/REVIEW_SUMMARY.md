# 全项目业务逻辑与页面设计审查汇总报告（最终版）

> 审查时间：2026-08-11
> 审查范围：`D:\MyCode\zzyl`（zzyl-common / zzyl-framework / zzyl-security / zzyl-pay / zzyl-service / zzyl-web / zzyl-ui / zzyl-uniapp）
> 审查方式：main agent 直接读取代码 + Grep 批量扫描 + 子 agent 辅助（部分因 API 参数错误失败）
> 审查轮次：49 轮（覆盖后端全部核心 Service、前端全部页面、安全配置、新增模块、SQL 注入、测试覆盖、余额/会员/设备/微信、预约/协同/订单/服务计划、组件复用/API一致性/URL注入/错误处理、Controller规范/路由守卫/WebSocket/定时任务/监控面板、全局异常处理/数据库设计/缓存策略/Pinia Store、uniapp小程序端/DataScope数据权限/文件上传安全/N+1查询/日志脱敏、核心业务流程完整性/状态机一致性/业务规则校验/余额与押金管理、支付模块深度/事务边界/存储抽象层/枚举标准化/前端路由与API规范、定时任务完整性/前端组件设计模式/错误处理一致性/AI助手实现/表单校验规范、数据库设计与索引优化/API文档规范/配置管理策略/缓存失效模式/前端数据字典、C端客户门户/WebSocket实现/请求拦截器/MyBatis-Plus迁移/日志配置、前端内存泄漏/声明式安全缺失/功能完整性审计/事务边界复查/BaseController设计、uniapp小程序端深度/Vuex Store设计/请求拦截器/健康数据模块/工具函数规范、Activiti工作流引擎/护理任务模块/设备数据消费/IoT集成、代码复杂度与可维护性分析/退住流程深度/账单服务重构建议、配置中心与密钥治理/部署安全/前端构建优化/数据库连接池/日志配置、性能优化与查询效率/SQL索引分析/N+1查询/缓存策略/前端懒加载、测试覆盖率与质量保障/单元测试/集成测试/Mock策略/测试最佳实践、监控告警与可观测性体系/日志治理/定时任务监控/WebSocket健康/前端错误处理、接口幂等性与分布式事务/支付安全/并发控制/消息消费幂等/状态机一致性、安全渗透测试OWASP Top 10/注入攻击/认证失效/访问控制/敏感数据泄露/文件上传安全/API安全、缓存一致性与防护策略/缓存穿透击穿雪崩/Redis使用规范/N+1查询优化、数据字典与枚举治理/前后端枚举一致性/魔法数字审计/数据字典管理、API文档规范与Swagger注解完整性/前端表单验证规范/前后端校验一致性、前端路由守卫与权限控制/用户体验与交互设计/响应式适配/国际化支持、前端组件库一致性与设计系统/前端状态管理最佳实践/前端性能优化/前端类型安全、前端数据流与API调用模式/前端表单与表格设计模式/前端权限控制实现/前端错误处理机制、前端性能优化深度/前端无障碍与国际化/uniapp小程序端深度、IoT设备数据模块深度审查/WebSocket实现与健康检查/护理任务状态机与Activiti/后端日志与监控审计、前端状态管理Pinia Store与响应式系统深度审计、前端路由与导航系统深度审计、后端异常处理与错误码体系深度审计、后端并发控制与事务边界深度审计、退款与对账机制+资金安全深度审计、前端金额精度与表单验证安全深度审计、护理等级与房间床位管理系统深度审计、设备管理与IoT数据消费系统深度审计、预约来访与餐饮管理系统深度审计、视频监控与AI智能助手系统深度审计、系统管理与安全配置深度审计、账单服务深度审计-资金安全核心、入住与退住流程深度审计-业务流程核心、退款链路完整性+支付Handler架构+退款回调幂等+资金安全深度审计、前端金额精度与表单验证安全+护理等级与房间床位管理系统深度审计）

---

## 一、审查覆盖矩阵

| 维度 | 覆盖范围 | 状态 |
|---|---|---|
| 后端核心业务逻辑 | 15+ 个 ServiceImpl（Bill/Order/NursingTask/NursingLevel/NursingProject/NursingPlan/Trading/Refund/AiChat/Video/Dish/Elder/Balance/MemberElder/Contract/CheckIn/Wechat/DeviceData/Room/Bed 等） | ✅ 深度阅读 |
| 前端页面设计 | 15+ 个页面（permission/smartBed/ai-assistant/dashboard/video/intelligence/dining/serve-task/enterQuit-enter/financing-balance/bill/permission-user/uniapp-login/order/order/appointment/synergy 等） | ✅ 深度阅读 |
| 安全配置 | application.yml、DataScopeAuthHelper、ElderOwnershipGuard、JWT 配置、WechatServiceImpl | ✅ 深度阅读 |
| 数据流与架构 | DTO/VO 映射、31 个 Controller、41 个 MyBatis XML | ✅ 全量扫描 |
| 异常处理体系 | BaseException、ProjectException、GlobalExceptionHandler、ResponseResult | ✅ 全量扫描 |
| SQL 注入审计 | 41 个 XML Mapper 文件 | ✅ 全量扫描 |
| 单元测试 | 19 个测试类 | ✅ 清单分析 |
| 重复代码 | getRecoreVo / defaultStatus / convertToVO / BigDecimal 精度 | ✅ Grep 扫描 |
| 第三方依赖 | fastjson 使用情况（6 处） | ✅ Grep 扫描 |

---

## 二、发现项汇总（按严重级别）

### P1（高优先级，12 项）

| # | 问题 | 文件 | 风险 | 建议 |
|---|---|---|---|---|
| 1 | smartBed WebSocket 组件销毁时未关闭 | `smartBed/index.vue:54` | 连接泄漏、内存泄漏、Vue 响应式更新已销毁组件 | `onUnmounted` 中调用 `socket.value.close()` |
| 2 | request 重试逻辑失效（`return response` 直接返回错误） | `request/index.ts:193` | 网络波动时请求直接失败，无重试 | 恢复 `backoff.then(...)` 或移除 retry 配置 |
| 3 | JWT 密钥长度/格式待部署验证（当前是 BCrypt 哈希） | `application.yml:91` | 部署时可能触发 `WeakKeyException` | 运行 `JwtUtilTest` 验证，确保 ≥ 32 字节 |
| 4 | MonitorController 无认证，暴露服务器/JVM/Redis 信息 | `MonitorController.java` | 服务器架构、Redis 部署信息泄露，被用于漏洞扫描 | IP 白名单或 Spring Security 保护 |
| 5 | GlobalExceptionHandler 返回完整堆栈 | `GlobalExceptionHandler.java:128` | 暴露内部类名/方法名/SQL/路径 | 仅记录日志，返回通用错误信息 |
| 6 | 10 个 Service 缺少 IDOR 防护 | VisitServiceImpl/BedServiceImpl/FloorServiceImpl/AlertRuleServiceImpl/AiKnowledgeServiceImpl/ContractServiceImpl/DeviceServiceImpl/DishServiceImpl/DiningOrderServiceImpl/MealPackageServiceImpl | 越权删除/查看/修改他人数据 | 添加归属校验（参考 OrderServiceImpl） |
| 7 | Swagger/Knife4j 生产环境暴露 | `application.yml:64` | API 文档泄露、在线测试接口 | Profile 区分或生产关闭 |
| 8 | 配置文件明文密钥（数据库/Redis/OSS/微信） | `application.yml:30-107` | 密钥泄露、数据库被访问 | 环境变量注入 |
| 9 | 设备数据 Hash 无 TTL，内存无限增长 | `AmqpClient.java:224` | Redis OOM | 定期清理或改用 String + TTL |
| 10 | RoomServiceImpl N+1 查询（1000+ 次 Redis GET） | `RoomServiceImpl.java:155,174` | 性能灾难 | 使用 Pipeline 批量查询 |
| 11 | 合同状态前后端枚举值完全不一致（后端4个，前端5个，含义全不同） | `ContractStatusEnum.java` / `constants/index.ts` | 状态展示错乱、按钮逻辑错误 | 对齐前后端枚举值 |
| 12 | Jackson 序列化策略不一致（部分枚举返回 ordinal，部分返回 code，部分返回枚举名） | 全局枚举 | 前端 `===` 比较失败 | 统一添加 `@JsonValue` 标注 |

### P2（中优先级，620 项）
| 3 | `getRecoreVo` 重复 2 处 | RetreatServiceImpl / LeaveServiceImpl | 抽取 `RecoreVoFactory.create()` |
| 4 | `defaultStatus` 重复 2 处 | VideoDeviceServiceImpl / AiKnowledgeServiceImpl | 抽取 `StatusDefaultUtil.defaultStatus()` |
| 5 | `convertToVO` 重复 3+ 处 | Visit / RoomType / Reservation | 使用 `BeanUtil.toBean` + 统一 `VoConverter` |
| 6 | `BigDecimal.ROUND_HALF_UP` 已弃用 | BillServiceImpl / WechatCommonPayHandler | 改为 `RoundingMode.HALF_UP` |
| 7 | `application.yml` 明文密钥（OSS/微信/阿里云） | `application.yml:91-106` | 环境变量注入 + 密钥轮换 |
| 8 | Dashboard 首页全部假数据（643 老人、812 床位写死） | `constants.ts:17-60` | 后端新增聚合接口或标注"演示数据" |
| 9 | 取消订单未加 `@Transactional` | `OrderServiceImpl.java:161` | 补事务 + 外部调用补偿机制 |
| 10 | Service 层核心业务逻辑无单元测试 | BillServiceImpl 等 | 添加 H2 内存数据库测试 |
| 11 | Controller 层无接口测试 | 31 个 Controller | 添加 MockMvc 测试 |
| 12 | `transformRequestHook` 中 500 返回 data 而非抛错 | `request/index.ts:48` | 改为抛错或统一错误结构 |
| 13 | 老人插入逻辑可疑（同名时修改姓名+更新旧记录） | `ElderServiceImpl.java:53-67` | 身份证号应唯一，不应修改姓名 |
| 14 | fastjson 仍在多处使用（已知 CVE 风险） | JwtAuthorizationManager / UserThreadLocal / WechatPayHandler / DeviceDataServiceImpl | 联网后升级至 fastjson 1.2.84 或替换为 jackson |
| 15 | 前端 URL 参数未编码（37 处，覆盖 10 个文件） | `order.ts` / `checkin.ts` / `leave.ts` / `serve.ts` / `appointment.ts` / `oldMan.ts` / `synergy.ts` / `liveIn.ts` / `intelligence.ts` / `permission.ts` | 改用 `params` 对象或 `encodeURIComponent` |
| 16 | TableList/SearchFormBox 组件重复 15+ 份 | `src/pages/*/components/` | 抽取 useTableList composable 或统一配置 |
| 17 | 错误处理模式不一致（3 种模式并存） | `order/order/index.vue` 等 | 统一为 try/catch + 兜底文案 |
| 18 | switchBar 组件重复 3 份 | `src/components/switchBar/` | 合并为单一组件 + props 变体 |
| 19 | 前端测试脚本为空 | `package.json` | 添加 Vitest + Vue Test Utils |
| 20 | MonitorController 使用 `redisTemplate.keys()` | `MonitorController.java:143` | 改用 `SCAN` 或维护独立计数器 |
| 21 | CheckInController 部分方法缺少 `@Valid` | `CheckInController.java:44,51` | 补 `@Valid` 注解 |
| 22 | WebSocketServer 同步广播无超时 | `WebSocketServer.java:66` | 改用异步发送 + 超时控制 |
| 23 | permission.ts 有大量死代码 | `permission.ts:40-118` | 删除注释掉的旧实现 |
| 24 | GlobalExceptionHandler 返回完整堆栈 | `GlobalExceptionHandler.java:128` | 仅记录日志，返回通用错误信息 |
| 25 | HTTP 状态码与 body code 不一致 | `GlobalExceptionHandler.java:145,206` | 统一状态码 |
| 26 | 日志对象重复定义（@Slf4j + 手动） | `GlobalExceptionHandler.java:22,28` | 删除手动定义 |
| 27 | RoomServiceImpl Redis N+1 查询 | `RoomServiceImpl.java:155,174` | 使用 Pipeline 批量查询或 Hash 全量读取 |
| 28 | 老人状态使用魔法数字（1-5） | LeaveServiceImpl / BillServiceImpl / CheckInServiceImpl / OrderServiceImpl / ElderServiceImpl / MemberElderServiceImpl | 抽取 ElderStatus 枚举 |
| 29 | 请假时间冲突检测缺失 | `LeaveServiceImpl.java:77` | 添加时间段重叠校验 |
| 30 | BillServiceImpl 部分方法事务注解未指定 rollbackFor | `BillServiceImpl.java:588,943` | 统一为 `@Transactional(rollbackFor = Exception.class)` |
| 31 | cancelOrder 无事务 + 外部调用无补偿 | `OrderServiceImpl.java:160` | 补事务 + 补偿任务机制 |
| 32 | OssStorageServiceImpl 每次上传调用 setBucketAcl | `OssStorageServiceImpl.java:52` | 启动时设置一次即可 |
| 33 | BigDecimal.ROUND_HALF_UP 已弃用 | `BillServiceImpl.java:188,643,794` | 改为 `RoundingMode.HALF_UP` |
| 34 | 30+ 处使用 new BigDecimal(0) 而非 BigDecimal.ZERO | BillServiceImpl / BalanceServiceImpl / ContractServiceImpl 等 | 使用 `BigDecimal.ZERO` 常量 |
| 35 | 枚举设计风格不一致（3 种风格） | BedStatus / BillStatus / ReservationStatus / TradingStateEnum | 统一为 code 字段 + LOOKUP map |
| 36 | orderCancel URL 参数未编码 | `order.ts:40` | 使用 `data` 或 `params` 对象 |
| 37 | 定时任务框架混用（@Scheduled + @XxlJob） | `ContractJob.java:30` | 统一迁移到 XXL-Job |
| 38 | 前端 SearchFormBox/TableList/DialogFrom 组件重复 15+ 份 | `src/pages/*/components/` | 抽取通用组件 + 配置化 |
| 39 | 错误处理模式不一致（3 种模式） | `order/order/index.vue` 等 | 统一为 try/catch + 兜底文案 |
| 40 | try/finally 无 catch 导致错误被吞 | `order/order/index.vue:91` | 添加 catch 块 + 错误提示 |
| 41 | 部分弹窗表单无校验 | `order/order/components/Cancel.vue` 等 | 添加必填校验 |
| 42 | meal_package 使用 VARCHAR 存储 dish_ids（违反 1NF） | `dining.sql:31` | 拆分为关联表 |
| 43 | dining_order 冗余存储 elder_name | `dining.sql:46` | 查询时关联 elder 表 |
| 44 | 设备数据 Hash 无过期时间 | `AmqpClient.java:224` | 定期清理或设置 TTL |
| 45 | 前端字典结构不一致（id/value vs label/value） | `commonData.ts` | 统一结构 |
| 46 | SQL 日志在生产环境开启 | `logback.xml:42-45` | 生产环境关闭或 Profile 区分 |
| 47 | 事件监听器泄漏（scroll 未移除） | `synergy/apply/details.vue:450`、`enterQuit/enter/details.vue:419` | onUnmounted 中 removeEventListener |
| 48 | checkin.ts 5 处 URL 参数未编码 | `checkin.ts:67,73,79,85,91` | 使用 `params` 对象 |
| 49 | appointment.ts 1 处 URL 参数未编码 | `appointment.ts:82` | 使用 `params` 对象 |
| 50 | 事务注解未指定 rollbackFor | BillServiceImpl:588,943 / CheckInServiceImpl:80,333,370 / RoleServiceImpl:116,131 | 统一为 `@Transactional(rollbackFor = Exception.class)` |
| 51 | pages.json 组件误注册为页面（4 处） | `pages.json:110-126,165-201` | 移除组件路径 |
| 52 | 健康数据假数据（血压写死） | `subPages/healthy/index.vue:73` | 对接设备或标注演示 |
| 53 | order.js cancelOrder URL 参数未编码 | `pages/api/order.js:21` | 使用 `data` 传参 |
| 54 | login.vue wx.login 应改为 uni.login | `pages/login/index.vue:75` | 改为 `uni.login` |
| 55 | 响应体敏感数据未脱敏（手机号/身份证） | ChoiceElderVo/MemberVo/ElderVo/ReservationVo/VisitVo | 个人信息泄露 | 添加 `@JsonSerialize` 脱敏 |
| 56 | fastjson 1.2.83 CVE 风险 | 15 个文件 | 反序列化远程代码执行 | 升级或替换为 Jackson |
| 57 | 身份证号/手机号查询无频率限制 | ElderController/VisitController | 暴力枚举 | 添加频率限制 |
| 58 | `/common/upload` 无认证 | `CommonController.java:47` | 图床滥用 | 添加登录态校验 |
| 59 | JWT 密钥是 BCrypt 哈希 | `application.yml:91` | 密钥推导风险 | 部署前运行 JwtUtilTest |
| 60 | HTTP 安全头未配置 | `SecurityConfig.java` | XSS/点击劫持 | 添加 CSP/HSTS/X-Frame-Options |
| 61 | UserTokenIntercept 职责不清 | `UserTokenIntercept.java:51` | 代码可读性 | 添加注释说明职责分离 |
| 62 | SQL 日志生产环境开启 | `logback.xml:42-45` | 性能下降 + 敏感数据泄露 | 生产环境关闭 |
| 63 | 无日志脱敏 | `logback.xml` | 手机号/身份证明文 | 添加脱敏 Layout |
| 64 | 无异步日志 | `logback.xml` | 高并发阻塞风险 | 添加 AsyncAppender |
| 65 | 定时任务框架混用 | OrderJob/ContractJob | 统一迁移到 XXL-Job | 迁移 @Scheduled 到 @XxlJob |
| 66 | 定时任务无失败告警 | 6 个 Job 类 | 任务失败无感知 | 添加告警通知 |
| 67 | 缓存穿透无防护（遍历 ID 查询） | ElderServiceImpl/OrderServiceImpl 等 | 数据库压力 | 空值缓存或布隆过滤器 |
| 68 | 缓存击穿无防护（热点 Key 过期） | DeptServiceImpl/ResourceServiceImpl | 数据库瞬时压力 | 互斥锁或逻辑过期 |
| 69 | 缓存雪崩无防护（大量 Key 同时过期） | DeptServiceImpl | 数据库压力 | 随机 TTL |
| 70 | Redis 连接池未配置 | `application.yml` | 连接耗尽 | 配置 max-active/max-wait/timeout |
| 71 | RedisTemplate 未自定义配置 | 全局 | 序列化不统一 | 统一 JSON 序列化 |
| 72 | 缓存 Key 硬编码 | `RoomServiceImpl.java:155` | 维护困难 | 使用常量 |
| 73 | 缓存 Key 使用 hashCode | `DeptServiceImpl.java:131` | 哈希碰撞 | 改用 toString() |
| 74 | 无缓存预热机制 | 全局 | 冷启动穿透 | 启动时预热热点数据 |
| 75 | 无随机 TTL | DeptServiceImpl 等 | 缓存雪崩风险 | 基础 TTL + 随机偏移 |
| 76 | 无布隆过滤器 | 全局 | 缓存穿透 | 高频查询添加布隆过滤器 |
| 77 | 枚举设计风格 4 种并存（code+value/ordinal+name/@JsonValue） | 全部 11 个枚举 | 维护困难 | 统一为 code+value+lookup() |
| 78 | 老人状态未定义枚举，使用 1-5 魔法数字（19 处） | LeaveServiceImpl/RetreatServiceImpl/OrderServiceImpl 等 | 可读性差、易出错 | 抽取 ElderStatus 枚举 |
| 79 | 前端未对接 sys_dict 接口，状态标签硬编码 10+ 文件 | `constants/index.ts`/各 list.vue | 状态变更需前端发版 | 对接数据字典接口 |
| 80 | 护理任务状态使用魔法数字 `1`（6 处） | NursingTaskServiceImpl/BillServiceImpl/OrderServiceImpl | 可读性差 | 抽取 NursingTaskStatus 枚举 |
| 81 | 床位/房间状态使用魔法数字 `2`（4 处） | BedServiceImpl/RoomServiceImpl | 语义不明 | 统一使用 BedStatus 枚举 |
| 82 | ContractStatusEnum/TradingStateEnum/RefundStatusEnum 无单元测试 | 测试目录 | 枚举变更无回归保护 | 补充冒烟测试 |
| 83 | 预约状态前后端标签不一致（待报道 vs 待上门） | `ReservationStatus.java`/`list.vue` | 业务用语不统一 | 统一标签用语 |
| 84 | 仅 OrderStatus 有 lookup() 静态方法 | 其他 10 个枚举 | 查找需遍历 | 全部添加 lookup() |
| 85 | ElderDto 缺少后端校验注解（姓名/身份证/手机号无校验） | `ElderDto.java` | 脏数据入库 | 添加 @NotBlank + 格式校验 |
| 86 | 手机号正则在前端 3+ 文件重复定义 | `DialogForm.vue` 等 | 维护困难 | 抽取到 `utils/validators.ts` |
| 87 | 部分 @ApiOperation 仅有 value 无 notes | `BillController.java` 等 | Swagger 文档可读性差 | 补充 notes |
| 88 | 部分 @RequestParam 缺少 @ApiParam 描述 | `BillController.java:86-90` | 调用方无法了解参数 | 补充 @ApiParam |
| 89 | ElderDto/OrderDto 缺少 @ApiModel 注解 | `ElderDto.java`/`OrderDto.java` | Swagger 模型文档缺失 | 添加 @ApiModel |
| 90 | 前端表单验证触发时机不一致（blur/change 混用） | 多个表单文件 | 用户体验不统一 | 统一触发时机 |
| 91 | 前端错误提示文案风格不一致（4 种风格） | 多个表单文件 | 用户体验不统一 | 制定文案规范 |
| 92 | 无 API 版本管理策略 | 全局 | API 升级无法平滑过渡 | URL 版本 `/api/v1/` |
| 93 | 取消原因/退款原因校验规则不一致 | `Cancel.vue`/`Refund.vue` | 同类业务规则不统一 | 统一校验规则 |
| 94 | 邮箱正则复杂度过高且仅一处使用 | `DialogForm.vue:383` | 维护困难 | 抽取到 validators |
| 95 | `initRoutes()` 每次路由跳转都调用，存在性能损耗 | `permission.ts:28` | 性能损耗 | 改为仅首次加载调用 |
| 96 | 路由无权限校验（仅菜单过滤），用户可直接访问未授权 URL | `permission.ts` | 越权访问 | 添加路由 meta 权限校验 |
| 97 | `components.ts` 和 `others.ts` 全部路由已注释（死代码） | `router/modules/` | 代码冗余 | 删除或移至独立模块 |
| 98 | 无移动端/平板响应式适配 | 全局 less | 平板/手机无法使用 | 添加移动端断点 |
| 99 | 无骨架屏组件 | 全局 | 加载体验差 | 引入 TDesign `t-skeleton` |
| 100 | 消息提示文案不一致（"删除成功!" vs "操作成功"） | 多个文件 | 用户体验不统一 | 制定文案规范 |
| 101 | 无国际化（i18n）支持 | 全局 | 无法支持多语言 | 引入 `vue-i18n` |
| 102 | 无无障碍（a11y）支持 | 全局 | 残障用户无法使用 | 添加 ARIA 属性 |
| 103 | 标签页无数量限制 | `tabsRouter.ts` | 内存泄漏风险 | 限制最大标签数 |
| 104 | `_roles` 参数未使用 | `permission.ts:124` | 代码冗余 | 清理无用参数 |
| 105 | 主题切换媒体查询语法错误（应为 `prefers-color-scheme:dark`） | `setting.ts:36` | 暗色模式检测失败 | 修正媒体查询语法 |
| 106 | userStore actions 全为 async 但无 await | `user.ts:36-94` | 误导开发者 | 移除 async |
| 107 | userStore 状态字段过多（16 个），类型大量 any | `user.ts:10-29` | 可维护性差 | 拆分模块、定义接口 |
| 108 | SearchForm/TableList 组件重复 15+ 份 | `pages/*/components/` | 维护困难 | 抽取通用组件 |
| 109 | DialogFrom/DialogForm 命名不一致 | 多个文件 | 混淆开发者 | 统一命名 |
| 110 | 自定义组件无文档 | 全部组件 | 使用成本高 | 添加 JSDoc |
| 111 | token 持久化在 localStorage，存在 XSS 风险 | `global.ts:5` | token 泄露 | 加密存储或 HttpOnly Cookie |
| 112 | JSON.parse(JSON.stringify()) 深拷贝 21 处 | 19 个文件 | 性能差 | 使用 structuredClone |
| 113 | 路由组件无懒加载 | `router/modules/` | 首屏加载慢 | defineAsyncComponent |
| 114 | 图片无懒加载 | 全局 | 首屏加载慢 | loading="lazy" |
| 115 | 事件监听清理不完整（5+ 处） | 多个文件 | 内存泄漏 | 添加 removeEventListener |
| 116 | TDesign 样式大量覆盖 | `czriComponents/index.less` | 升级风险 | 使用 CSS 变量 |
| 117 | 原子化 CSS 类与 TDesign 功能重复 | `default.less:87-504` | 样式冗余 | 移除重复类 |
| 118 | URL 参数未编码（37 处，覆盖 10 个文件） | `checkin.ts`/`serve.ts`/`leave.ts`/`synergy.ts`/`appointment.ts`/`liveIn.ts`/`intelligence.ts`/`oldMan.ts`/`order.ts`/`permission.ts` | URL 解析错误、XSS | 改用 `params` 对象或 `encodeURIComponent` |
| 119 | API 函数参数类型缺失（`params` 无类型） | `api/order.ts`、`api/user.ts` 等 | 类型不安全 | 添加参数类型注解 |
| 120 | 重试机制对 401/403 也会重试 | `utils/request/index.ts` | 无意义重试 | 添加状态码判断，401/403 不重试 |
| 121 | PUT/PATCH 响应直接返回 res 而非 res.data | `utils/request/index.ts:25-27` | 调用方无法获取 data | 返回 res.data |
| 122 | 并发 401 去重标志分散在两处 | `Axios.ts`、`index.ts` | 维护困难 | 合并为单一标志统一管理 |
| 123 | localStorage 读取未缓存（每次请求都读取） | `utils/request/index.ts:128` | 性能损耗 | 从 Pinia Store 读取 token |
| 124 | 按钮权限码硬编码在模板中 | 多个页面 | 维护困难 | 抽取为常量 `PERMISSIONS` |
| 125 | 无错误边界组件（Vue ErrorBoundary） | 全局 | 组件渲染错误无法捕获、白屏 | 添加 ErrorBoundary 组件 |
| 126 | 无图片懒加载（管理端 + uniapp 端） | 全局 | 首屏加载慢、流量浪费 | 添加 `loading="lazy"` / `lazy-load` |
| 127 | 无骨架屏组件 | 全局 | 加载体验差 | 引入 `t-skeleton` 或自定义 |
| 128 | 完全无 ARIA 支持 | 全局 | 视障用户无法使用 | 添加 ARIA 属性 |
| 129 | 完全无 i18n 支持 | 全局 | 无法支持多语言 | 引入 `vue-i18n` |
| 130 | `others.ts` 全部路由已注释（死代码） | `router/modules/others.ts` | 代码冗余 | 删除或清空导出 |
| 131 | moment 与 dayjs 重复依赖 | `package.json` | 打包体积增大 200KB | 移除 moment |
| 132 | 测试脚本为空壳 | `package.json` | 无实际测试 | 引入 Vitest |
| 133 | 无代码分割配置 | `vite.config.js` | 首屏加载慢 | 配置 `manualChunks` |
| 134 | uniapp `notToLoginApiUrl` 为空 | `utils/env.js` | 所有接口都需要登录 | 添加公开接口 |
| 135 | uniapp 健康数据假数据（血压/血氧/体温） | `subPages/healthy/index.vue` | 用户误解 | 对接设备或标注演示 |
| 136 | uniapp 工具函数冗余 | `utils/index.js` | 维护困难 | 合并冗余、使用 date-fns |
| 137 | uniapp `warnBlank` 正则错误 | `utils/index.js:172` | 无法正确过滤空格 | `/s/` → `/\s/` |
| 138 | uniapp `Access-Control-Allow-Origin` 无效 | `utils/request.js:18` | 请求头污染 | 移除（这是响应头） |
| 139 | WebSocket 无心跳检测 | `WebSocketServer.java` | 死连接占用资源 | 添加心跳机制（ping/pong） |
| 140 | WebSocket 无连接数限制 | `WebSocketServer.java` | 恶意连接耗尽资源 | 限制最大连接数 |
| 141 | WebSocket 同步发送阻塞 | `WebSocketServer.java:66-75` | 阻塞消费线程 | 改为异步发送（`getAsyncRemote()`） |
| 142 | 设备数据无幂等性保障 | `AmqpClient.java` | 重复数据 | 添加唯一键（iotId + functionName + alarmTime） |
| 143 | 告警规则无缓存 | `AmqpClient.java:246-248` | 每条消息查 DB | 缓存告警规则到 Redis |
| 144 | 无日志脱敏 | `logback.xml` | 手机号/身份证明文 | 添加脱敏 Layout |
| 145 | 无异步日志 | `logback.xml` | 高并发阻塞风险 | 添加 AsyncAppender |
| 146 | 无 Spring Boot Actuator | 全局 | 缺少标准化健康检查 | 引入 Actuator |
| 147 | 前端 WebSocket 无重连机制 | `smartBed/index.vue` | 断线后无法恢复 | 断线自动重连 |
| 148 | 前端 WebSocket 无心跳检测 | `smartBed/index.vue` | 死连接无法检测 | 添加定时 ping |
| 149 | 前端 WebSocket clientId 随机性不足 | `smartBed/index.vue` | 可能重复 | 使用 UUID |
| 150 | 前端 WebSocket 无错误处理 | `smartBed/index.vue` | 连接失败无提示 |
| 151 | user Store State 字段过多（16 个） | `user.ts` | 职责混杂、维护困难 |
| 152 | user Store any 类型桥接 2 处 | `user.ts:16,24` | 类型不安全 |
| 153 | setUserInfo 直接修改嵌套属性 | `user.ts:52-53` | 响应式追踪不稳定 |
| 154 | initRoutes 每次路由跳转都调用 | `permission.ts:122` | 性能损耗 |
| 155 | initCurrentRoutes 死代码 70+ 行 | `permission.ts:42-94` | 代码冗余 |
| 156 | changeMode 参数未使用 | `setting.ts:35-52` | 调用无效 |
| 157 | requestList 无大小限制 | `setting.ts:12` | 内存泄漏风险 |
| 158 | 标签页无数量限制 | `tabs-router.ts` | 内存泄漏风险 |
| 159 | removeTabRouterList 清空全部 | `tabs-router.ts:76` | 首页被关闭 |
| 160 | JSON.parse(JSON.stringify()) 13 处 | 9 个文件 | 性能差、数据丢失 |
| 161 | Token 明文存储在 localStorage | `request/index.ts:128` | XSS 可窃取 |
| 162 | 持久化数据未加密 | pinia-plugin-persistedstate | 敏感数据泄露 |
| 163 | 无全局错误边界 | 全局 | 组件错误导致白屏 |
| 164 | useChart 图表实例未销毁 | `hooks/index.ts` | 内存泄漏 |
| 165 | login 使用客户端时间 | `user.ts:48` | 时间可被篡改 |
| 166 | 404 路由使用 `/:w+`，多级路径无法匹配 | `router/index.ts:37` | 404 页面无法正确显示 |
| 167 | `import.meta.globEager` 已弃用 | `router/index.ts:11` | Vite 兼容性 |
| 168 | initRoutes 每次路由跳转都调用 | `permission.ts:28` | 性能损耗 |
| 169 | initCurrentRoutes 每次路由切换都调用 | `permission.ts:52` | 性能损耗 |
| 170 | 无路由 meta 权限校验 | `permission.ts` | 用户可直接访问未授权 URL |
| 171 | NProgress.done() 位置不当 | `permission.ts:42` | 异步路由下进度条提前结束 |
| 172 | Keep-Alive 无缓存数量限制 | `Content.vue` | 内存泄漏风险 |
| 173 | 缓存组件 name 可能重复 | 全局 | 缓存失效 |
| 174 | activated/deactivated 未使用 | 全局 | 组件无法感知缓存状态 |
| 175 | scrollBehavior 滚动容器配置错误 | `router/index.ts:79` | 滚动位置错误 |
| 176 | 无滚动位置恢复 | `router/index.ts` | 返回时无法恢复滚动位置 |
| 177 | 无路由预加载配置 | 全局 | 首屏加载慢 |
| 178 | 无 Suspense 或 loading 状态 | 全局 | 加载时无反馈 |
| 179 | roleCode/expanded 元信息未使用 | 全局 | 功能缺失 |
| 180 | fmeta 使用不一致 | 部分路由 | 面包屑显示错误 | 添加 `onerror` 处理 |
| 181 | 兜底异常返回完整堆栈信息 | `GlobalExceptionHandler.java:128` | 内部实现泄露、被用于漏洞扫描 |
| 182 | FileNotFoundException HTTP 500 vs body 400 不一致 | `GlobalExceptionHandler.java:145,147` | 前端判断混乱 |
| 183 | DuplicateKeyException HTTP 200 vs body 500 不一致 | `GlobalExceptionHandler.java:206,208` | 前端误认为成功 |
| 184 | BaseException 固定返回 HTTP 200 | `GlobalExceptionHandler.java:83` | 前端拦截器无法识别失败 |
| 185 | 两套异常体系并存（BaseException/ProjectException） | 全局 | 维护混乱 |
| 186 | ProjectException 无专用处理器 | `GlobalExceptionHandler.java` | 走兜底返回堆栈 |
| 187 | GlobalExceptionHandler 未使用 ResponseResult | `GlobalExceptionHandler.java` | 响应结构不一致、缺失 operationTime |
| 188 | 日志对象重复定义（@Slf4j + 手动） | `GlobalExceptionHandler.java:6,28` | 代码冗余 |
| 189 | BasicEnum 拼写错误（SYSYTEM_FAIL） | `BasicEnum.java:12` | 代码质量 |
| 190 | BaseException 的 module/args 字段未使用 | `BaseException.java:17,26,29` | 设计冗余 |
| 191 | 退款分布式锁超时 10 秒可能不足 | `TradingCacheConstant.java:10` | 微信支付退款超时导致锁过期 |
| 192 | 退款锁粒度不一致（OrderController 未细化到渠道） | `OrderController.java:127` | 跨渠道退款互相阻塞 |
| 193 | 充值事务未指定 rollbackFor | `BillServiceImpl.java:529` | 受检异常不回滚 |
| 194 | 充值读-改-写过程非原子 | `BillServiceImpl.java:538-622` | 极端并发下可能丢失更新 |
| 195 | 部分事务未指定 rollbackFor | `CheckInServiceImpl` / `RoleServiceImpl` / `LeaveServiceImpl` | 受检异常不回滚 |
| 196 | 事务隔离级别未显式配置 | 全局 | 依赖默认 REPEATABLE_READ |
| 197 | 事务传播行为未显式配置 | 全局 | 日志记录可能随主事务回滚 |
| 198 | 分布式锁无看门狗机制 | 3 个退款 Controller | 业务超时导致锁过期 |
| 199 | CAS 失败仅抛异常，无自动重试 | `RetreatMapper` / `CheckInServiceImpl` | 用户需手动重试 |
| 200 | 唯一索引依赖 DDL 已执行 | `BalanceServiceImpl` / `MemberServiceImpl` | 未执行时并发创建重复记录 |
| 201 | 退款状态映射不一致（微信 SUCCESS 映射为本地 SENDING，查询时映射为 SUCCESS） | `WechatCommonPayHandler.java:233,278` | 状态语义混乱、对账困难 | 统一状态映射逻辑 |
| 202 | out_request_no 使用 hashCode，存在碰撞风险 | `WechatCommonPayHandler.java:184` | 退款单号冲突 | 使用 SHA-256 或自增序列 |
| 203 | 两套退款状态码并存（RefundStatusEnum FAIL(3) vs TradingConstant CLOSED(3)） | `RefundStatusEnum.java` / `TradingConstant.java` | 状态语义重叠 | 统一使用一套状态码 |
| 204 | 退住清算退款记录直接标记 SUCCESS，无实际资金流转验证 | `RetreatSettlementServiceImpl.java:404` | 清算退款与微信退款混淆 | 明确区分"清算退款"与"微信退款" |
| 205 | 退住清算退款记录 refundNo 为 null，TradeJob 分片取模可能 NPE | `RetreatSettlementServiceImpl.java:394-407` | 定时任务崩溃 | 设置 refundNo 或使用 id 取模 |
| 206 | 退款记录查询 SQL 使用 `!= ''` 比较 Integer/BIGINT 类型 | `RefundRecordMapper.xml:346-347` | 退住清算退款记录被过滤 | 改为 `IS NOT NULL` |
| 207 | 退款锁粒度不一致（OrderController 仅订单号，CommonPayFeignController 细化到渠道） | `OrderController.java:127` / `CommonPayFeignController.java:71` | 跨渠道退款阻塞 | 统一锁粒度 |
| 208 | 退款超时 10 秒可能不足 | `TradingCacheConstant.REDIS_WAIT_TIME` | 锁释放后业务未完成 | 增加超时时间或心跳续期 |
| 209 | 退款失败时无通知，订单状态停留在退款中 | `TradeJob.java:133-136` | 订单状态不一致 | 添加 FAIL 状态通知逻辑 |
| 210 | 退款中记录无最大轮询次数限制 | `TradeJob.java:112` | 无限期占用资源 | 添加最大轮询次数或超时机制 |
| 211 | 退款记录金额之和与交易单退款金额无一致性校验 | 全局 | 对账不一致 | 添加对账校验 |
| 212 | 退住清算退款无唯一约束 | `refund_record` 表 | 重复退款风险 | 添加唯一约束 |
| 213 | 退款金额精度未标准化（toPlainString() 输出格式不确定） | `WechatCommonPayHandler.java:183` | out_request_no 不稳定 | 使用 `setScale(2)` 标准化 |
| 214 | 金额计算使用浮点数直接相加，存在精度丢失风险（0.1 + 0.2 ≠ 0.3） | `AdjustBill.vue` / `ApproveBill.vue` / `BillDetails.vue` | 金额误差 0.01 元，对账不一致 | 使用整数（分）计算或 Decimal.js |
| 215 | `decimalsReplenish` 函数千分位格式化后立即去除，逻辑冗余 | `utils/index.ts:205-212` | 代码混乱、维护困难 | 简化逻辑 |
| 216 | `decimalsReplenish` 函数未处理 NaN，返回 '0.00' 掩盖错误 | `utils/index.ts:200-201` | 错误数据被静默处理 | 添加 `Number.isNaN()` 检查 |
| 217 | 两个身份证验证函数并存（`validateIdentityCard` / `isCardID`），使用不一致 | `utils/validate.ts:93,167` | 验证强度不一致 | 统一使用 `isCardID` |
| 218 | `isCardID` 校验码验证被注释，无法识别伪造身份证 | `utils/validate.ts:225-241` | 伪造身份证可通过验证 | 启用校验码验证 |
| 219 | 充值金额无上限校验，可输入任意大金额 | `DialogFrom.vue:161-174` | 恶意输入风险 | 添加上限校验 |
| 220 | `t-input-number` 未设置 `max` 属性 | `DialogFrom.vue:59-67` | 可输入任意大金额 | 添加 `max` 属性 |
| 221 | `textBlurPrice` 函数未处理 NaN，`NaN < 0` 返回 false | `DialogFrom.vue:243-252` | 异常输入无法拦截 | 添加 NaN 检查 |
| 222 | 退款按钮前端校验可绕过（`disabled` class 可移除） | `TableList.vue:34-43` | 用户可重复发起退款 | 后端必须校验 |
| 223 | 退款中状态（`refundStatus === 1`）时退款按钮未禁用 | `TableList.vue:34-43` | 用户可重复发起退款 | 添加禁用逻辑 |
| 224 | 文件上传前端校验可绕过（`accept` 和 `size-limit` 可修改） | `DialogFrom.vue:70-83` | 恶意文件上传风险 | 后端必须校验 |
| 225 | 文件上传未校验文件内容（Magic Number） | `DialogFrom.vue` | 伪造图片上传恶意脚本 | 后端校验 Magic Number |
| 226 | 手机号验证空值返回 `true`，单独使用时空值通过 | `utils/validate.ts:59-68` | 验证逻辑缺陷 | 改为返回 false |
| 227 | 手机号正则未覆盖新号段（148、195、197） | `utils/validate.ts:62` | 新号段无法通过验证 | 更新正则 |
| 228 | `v-has-role` 指令无权限时移除 DOM，用户可恢复 | `utils/permission.ts:17-21` | 前端权限被绕过 | 使用 `display: none` |
| 229 | `v-has-role` 指令未监听权限变化 | `utils/permission.ts` | 权限变化不重新渲染 | 添加 `updated` 钩子 |

### 第43轮新增 P2（10 项，护理等级与房间床位管理）

| # | 问题 | 文件 | 风险 | 建议 |
|---|---|---|---|---|
| 230 | 护理任务生成依赖多个前置条件，任一缺失则整月任务缺失 | `NursingTaskServiceImpl.java:221` | 护理任务缺失 | 前置条件缺失时告警并人工跟进 |
| 231 | 护理任务无幂等性保障，重复执行生成重复任务 | `NursingTaskServiceImpl.java` | 任务重复 | 添加唯一索引或幂等校验 |
| 232 | 护理项目执行时间格式解析无校验 | `NursingTaskServiceImpl.java:287` | 任务时间错误 | 添加正则校验 |
| 233 | 护理任务批量生成无事务 | `NursingTaskServiceImpl.java` | 数据不一致 | 添加事务注解 |
| 234 | 床位状态更新无事务保护 | `BedServiceImpl.java` | 数据不一致 | 添加事务注解 |
| 235 | 床位释放无状态校验 | `BedServiceImpl.java` | 重复释放 | 添加状态校验 |
| 236 | 床位编号无唯一索引 | `Bed.java` | 数据混乱 | 添加唯一索引 |
| 237 | 房间删除无关联校验 | `RoomServiceImpl.java:57` | 数据悬空 | 添加关联校验 |
| 238 | 设备数据缓存查询无降级 | `RoomServiceImpl.java:156` | 查询失败 | 添加数据库降级查询 |
| 239 | 护理费用存储在等级表 | `NursingLevel.java` | 费用变更困难 | 改为关联费用表 |

### 第44轮新增 P2（12 项，设备管理与IoT数据消费）

| # | 问题 | 文件 | 风险 | 建议 |
|---|---|---|---|---|
| 240 | 设备注册失败时回滚阿里云设备，但回滚可能也失败，形成孤儿设备 | `DeviceServiceImpl.java:58-68` | 数据不一致 | 添加补偿任务清理孤儿设备 |
| 241 | 设备更新无IDOR防护，攻击者可更新任意设备 | `DeviceServiceImpl.java:74-104` | 越权操作 | 添加归属校验 |
| 242 | 设备删除无关联校验，删除时未检查是否有老人绑定 | `DeviceServiceImpl.java:153-162` | 数据悬空 | 添加关联校验 |
| 243 | 删除告警规则无关联校验，删除时未检查是否有未处理告警 | `AlertRuleServiceImpl.java:34-37` | 告警丢失 | 添加关联校验或逻辑删除 |
| 244 | 告警规则启用/禁用无状态校验，当前状态已是目标状态时仍执行更新 | `AlertRuleServiceImpl.java:69-72` | 无效更新 | 添加状态校验 |
| 245 | 设备数据无幂等性保障，重复消息会重复插入 | `AmqpClient.java:207` | 数据重复 | 添加唯一键 |
| 246 | 告警规则无缓存，每条消息都查询数据库 | `AmqpClient.java:246-248` | 性能瓶颈 | 缓存告警规则到 Redis |
| 247 | Redis 缓存无 TTL（DEVICE_LASTDATA_CACHE_KEY） | `AmqpClient.java:224` | 内存无限增长 | 设置 TTL |
| 248 | 设备数据更新时硬编码 status="3" | `DeviceDataServiceImpl.java:71` | 可读性差 | 抽取为常量 |
| 249 | 设备数据使用 fastjson（已知 CVE 风险） | `DeviceDataServiceImpl.java:66` | 安全漏洞 | 替换为 Jackson |
| 250 | 清理任务失败时无告警通知 | `DeviceDataClearJob.java:58-60` | 清理失败无感知 | 添加告警通知 |
| 251 | 设备查询结果为空时返回 null | `DeviceServiceImpl.java:114` | 调用方需额外判空 | 返回空 PageResponse |

### 第45轮新增 P2（14 项，预约来访与餐饮管理）

| # | 问题 | 文件 | 风险 | 建议 |
|---|---|---|---|---|
| 252 | 来访管理所有操作均无 IDOR 防护（update/cancelVisit/deleteById/findById） | `VisitServiceImpl.java` | 越权操作他人来访记录 | 添加 IDOR 防护 |
| 253 | 预约更新无 IDOR 防护，攻击者可修改他人预约 | `ReservationServiceImpl.java:89-98` | 越权操作 | 添加 IDOR 防护 |
| 254 | 预约取消次数限制硬编码 3 次 | `ReservationServiceImpl.java:68` | 可配置性差 | 改为可配置 |
| 255 | 预约过期时间硬编码 1 小时 | `ReservationServiceImpl.java:232` | 可配置性差 | 改为可配置 |
| 256 | 来访更新无 IDOR 防护 | `VisitServiceImpl.java:56-65` | 越权操作 | 添加 IDOR 防护 |
| 257 | 来访取消无 IDOR 防护 | `VisitServiceImpl.java:70-80` | 越权操作 | 添加 IDOR 防护 |
| 258 | 来访删除无 IDOR 防护 | `VisitServiceImpl.java:85-88` | 越权操作 | 添加 IDOR 防护 |
| 259 | 来访查询无 IDOR 防护 | `VisitServiceImpl.java:93-101` | 越权查看 | 添加 IDOR 防护 |
| 260 | 套餐 dish_ids 使用 VARCHAR 存储（违反 1NF） | `MealPackage.java:31` | 查询困难 | 拆分为关联表 |
| 261 | 删除菜品无关联校验 | `DishServiceImpl.java:50-52` | 数据不一致 | 添加关联校验或逻辑删除 |
| 262 | 删除套餐无关联校验 | `MealPackageServiceImpl.java:49-51` | 数据不一致 | 添加关联校验或逻辑删除 |
| 263 | 点餐记录删除无关联校验 | `DiningOrderServiceImpl.java:83-85` | 财务数据不一致 | 添加关联校验或逻辑删除 |
| 264 | 点餐状态更新无状态机校验 | `DiningOrderServiceImpl.java:75-80` | 状态不一致 | 添加状态机校验 |
| 265 | 预约/来访物理删除 | ReservationServiceImpl / VisitServiceImpl | 无法追溯历史 | 改为逻辑删除 |

### 第46轮新增 P2（11 项，视频监控与AI智能助手）

| # | 问题 | 文件 | 风险 | 建议 |
|---|---|---|---|---|
| 266 | 删除视频监控设备无关联校验 | `VideoDeviceServiceImpl.java` | 监控盲区 | 添加关联校验或逻辑删除 |
| 267 | streamUrl 无加密存储 | `VideoDevice.java` | 播放地址泄露 | 加密存储或签名 URL |
| 268 | apiKey 明文存储在配置文件 | `AiConfigProperties.java` | 密钥泄露 | 环境变量注入或加密存储 |
| 269 | 知识库 keywords 使用 VARCHAR 存储（违反 1NF） | `AiKnowledge.java` | 查询困难 | 拆分为关联表 |
| 270 | 删除知识库条目无关联校验 | `AiKnowledgeServiceImpl.java` | AI 回答质量下降 | 添加关联校验或逻辑删除 |
| 271 | 知识库匹配逻辑简单（字符串包含匹配） | `AiChatServiceImpl.java` | 准确率低 | 引入全文搜索或向量检索 |
| 272 | 无频率限制，恶意用户可大量调用 AI 接口 | `AiChatServiceImpl.java` | 资源耗尽 | 添加频率限制（如每分钟 10 次） |
| 273 | Prompt 注入风险（用户输入直接拼入 prompt） | `AiChatServiceImpl.java` | 安全漏洞 | 对用户输入进行过滤或转义 |
| 274 | 知识库全量加载到内存 | `AiChatServiceImpl.java` | 性能问题 | 添加缓存或分页加载 |
| 275 | 无上下文记忆，无法进行多轮对话 | `AiChatServiceImpl.java` | 用户体验差 | 添加会话管理支持多轮对话 |
| 276 | 视频监控设备删除无状态校验 | `VideoDeviceServiceImpl.java` | 状态不一致 | 添加状态校验 |

### 第47轮新增 P2（12 项，系统管理与安全配置）

| # | 问题 | 文件 | 风险 | 建议 |
|---|---|---|---|---|
| 277 | dataState/dataScope 使用 String 类型，类型不安全 | `User.java`、`Role.java` | 易出错 | 改为 Integer 或枚举 |
| 278 | cmodifyPasswords 方法命名不清晰 | `UserServiceImpl.java` | 可读性差 | 重命名为 `checkPasswordMatches` |
| 279 | 用户删除未清理岗位关联 | `UserServiceImpl.java` | 数据不一致 | 添加岗位关联清理 |
| 280 | 部门删除/更新无事务保护 | `DeptServiceImpl.java` | 数据不一致 | 添加 `@Transactional` |
| 281 | 岗位删除/更新无事务保护 | `PostServiceImpl.java` | 数据不一致 | 添加 `@Transactional` |
| 282 | 资源删除/更新无事务保护 | `ResourceServiceImpl.java` | 数据不一致 | 添加 `@Transactional` |
| 283 | 菜单/按钮本地缓存无上限 | `ResourceServiceImpl.java` | 内存压力 | 添加 LRU 淘汰策略 |
| 284 | 登录失败无频率限制 | `LoginServiceImpl.java` | 暴力破解 | 添加频率限制 |
| 285 | 登录/登出使用 fastjson/hutool-json | `LoginServiceImpl.java`、`LogoutServiceImpl.java` | CVE 风险 | 替换为 Jackson |
| 286 | 登录日志未记录 | `LoginServiceImpl.java` | 无法审计 | 添加登录日志 |
| 287 | 登出失败时抛出异常 | `LogoutServiceImpl.java` | 用户体验差 | 改为返回 false 并记录日志 |
| 288 | CUSTOM 权限每次都查询数据库 | `DataScopeAuthHelper.java` | 性能问题 | 缓存角色部门关联 |

### 第48轮新增 P2（5 项，账单服务深度审计-资金安全核心）

| # | 问题 | 文件 | 风险 | 建议 |
|---|---|---|---|---|
| 289 | 月度账单生成预交款扣减使用 save（覆盖式），并发扣减时可能丢失更新 | `BillServiceImpl.java:226` | 并发资损 | 使用 `incrementPrepaid` 原子操作 |
| 290 | parseRoomFromRemark 解析逻辑脆弱，remark 格式变化导致崩溃 | `BillServiceImpl.java:299-316` | 系统崩溃 | 使用结构化字段替代 |
| 291 | 预交款充值事务未指定 rollbackFor，受检异常不回滚 | `BillServiceImpl.java:530` | 数据不一致 | 改为 `@Transactional(rollbackFor = Exception.class)` |
| 292 | 线上支付关闭外部交易单失败未处理 | `BillServiceImpl.java:700-706` | 旧交易单未关闭 | 添加异常处理 |
| 293 | 关闭余额账户无乐观锁，并发关闭可能导致重复删除 | `BalanceServiceImpl.java:108-129` | 数据不一致 | 添加乐观锁或状态校验 |

### 第49轮新增 P2（10 项，入住与退住流程深度审计-业务流程核心）

| # | 问题 | 文件 | 风险 | 建议 |
|---|---|---|---|---|
| 294 | 入住服务7个事务方法未指定 rollbackFor | `CheckInServiceImpl.java` | 受检异常不回滚 | 统一为 `@Transactional(rollbackFor = Exception.class)` |
| 295 | 退住服务3个事务方法未指定 rollbackFor | `RetreatServiceImpl.java` | 受检异常不回滚 | 统一为 `@Transactional(rollbackFor = Exception.class)` |
| 296 | 请假服务5个事务方法未指定 rollbackFor | `LeaveServiceImpl.java` | 受检异常不回滚 | 统一为 `@Transactional(rollbackFor = Exception.class)` |
| 297 | 合同更新无IDOR防护 | `ContractServiceImpl.java:222-227` | 越权修改 | 添加归属校验 |
| 298 | 合同删除无IDOR防护、无关联校验 | `ContractServiceImpl.java:234-237` | 越权删除 | 添加归属校验和关联校验 |
| 299 | 请假时间冲突检测缺失 | `LeaveServiceImpl.java` | 重复请假 | 添加时间段重叠校验 |
| 300 | 退住流程变量设置 dept.getLeaderId() NPE 风险 | `RetreatServiceImpl.java:249-252` | 系统崩溃 | 添加空值判断 |
| 301 | 入住配置 remark 字段拼接解析脆弱 | `CheckInConfigServiceImpl.java:90-93` | 系统崩溃 | 使用结构化字段替代 |
| 302 | 评估定级异常仅记录日志不告警 | `CheckInServiceImpl.java:616-660` | 定级失败无感知 | 添加告警通知 |
| 303 | 退住月度账单生成失败仅记录日志不告警 | `RetreatServiceImpl.java:146-150` | 账单缺失无感知 | 添加告警通知 |

### 第50轮新增 P2（8 项，护理服务模块深度审计-护理任务/等级/项目/计划）

| # | 问题 | 文件 | 风险 | 建议 |
|---|---|---|---|---|
| 304 | 护理任务取消/改期/执行无操作人记录 | `NursingTaskServiceImpl.java` | 无法审计 | 记录操作人ID |
| 305 | 护理任务改期允许改到过去时间 | `NursingTaskServiceImpl.java:146-164` | 脏任务 | 校验 newTime > now |
| 306 | 月度护理任务生成无幂等性保障 | `NursingTaskServiceImpl.java:221-315` | 重复任务 | 添加唯一索引或幂等校验 |
| 307 | 护理等级 findByName 全量加载到内存 | `NursingLevelServiceImpl.java:92-101` | 性能问题 | 添加 `findByName` SQL 方法 |
| 308 | 护理项目删除无关联校验 | `NursingProjectServiceImpl.java` | 数据不一致 | 添加关联校验或逻辑删除 |
| 309 | 护理项目更新无IDOR防护 | `NursingProjectServiceImpl.java` | 越权修改 | 添加归属校验 |
| 310 | 护理计划添加/更新事务未指定 rollbackFor | `NursingPlanServiceImpl.java` | 受检异常不回滚 | 改为 `@Transactional(rollbackFor = Exception.class)` |
| 311 | 护理计划删除无关联校验 | `NursingPlanServiceImpl.java` | 数据不一致 | 添加关联校验或逻辑删除 |

### 第51轮新增 P2（10 项，前端组件库一致性与设计系统+权限控制+错误处理）

| # | 问题 | 文件 | 风险 | 建议 |
|---|---|---|---|---|
| 312 | switchBar 组件重复 3 份（含页面级 2 份） | `src/components/switchBar/` + 页面级 | 维护困难、样式不一致 | 合并为单一组件 + props 变体 |
| 313 | DialogFrom/DialogForm 命名不一致 | 15+ 个页面 | 混淆开发者 | 统一命名为 `DialogForm` |
| 314 | SearchFormBox 组件重复 10+ 份 | `src/pages/*/components/` | 维护困难 | 抽取通用组件 + 配置化 |
| 315 | TableList 组件重复 15+ 份 | `src/pages/*/components/` | 维护困难 | 抽取 useTableList composable 或统一配置 |
| 316 | v-has-role 权限码硬编码在模板中 | `serve/plan/project/TableList.vue` | 维护困难 | 抽取为常量 `PERMISSIONS` |
| 317 | v-has-role 仅在一处使用 | `serve/plan/project/TableList.vue` | 其他页面无按钮权限控制 | 推广到所有需要权限控制的按钮 |
| 318 | try/finally 无 catch 错误被吞 | `order/order/index.vue` 等 5+ 处 | 用户无法感知失败 | 统一为 try/catch + 兜底文案 |
| 319 | 消息提示文案不一致（9 种风格） | 20+ 个文件 | 用户体验不统一 | 制定文案规范 |
| 320 | 登录失败无频率限制 | `Login.vue` | 暴力破解 | 添加频率限制 |
| 321 | 登录日志未记录 | `Login.vue` | 无法审计 | 添加登录日志记录 |

### 第52轮新增 P2（12 项，前端性能优化深度审查+WebSocket健康检查+深拷贝优化）

| # | 问题 | 文件 | 风险 | 建议 |
|---|---|---|---|---|
| 322 | `import.meta.globEager` 已弃用 | `src/router/index.ts` | Vite 5+ 兼容性 | 改用 `import.meta.glob(..., { eager: true })` |
| 323 | 404 路由使用 `/:w+` | `src/router/index.ts` | 多级路径无法匹配 | 改为 `/:pathMatch(.*)*` |
| 324 | 图片无懒加载 | 全局 | 首屏加载慢、流量浪费 | 表格外图片添加 `loading="lazy"` |
| 325 | 无骨架屏组件 | 全局 | 加载体验差 | 引入 TDesign `t-skeleton` |
| 326 | WebSocket 无心跳检测 | `smartBed/index.vue` | 死连接无法检测 | 添加定时 ping/pong 心跳机制 |
| 327 | WebSocket 无重连机制 | `smartBed/index.vue` | 断线后无法恢复 | 添加断线自动重连（指数退避） |
| 328 | WebSocket clientId 随机性不足 | `smartBed/index.vue` | 可能重复 | 使用 UUID |
| 329 | WebSocket 无错误处理 | `smartBed/index.vue` | 连接失败无提示 | 添加 `onerror` 事件处理 |
| 330 | 12+ 处仍使用 JSON.parse(JSON.stringify()) | 多个文件 | 性能差、不支持复杂类型 | 统一使用 structuredClone |
| 331 | token 明文存储在 localStorage | `utils/request/index.ts` | XSS 可窃取 | 加密存储或 HttpOnly Cookie |
| 332 | localStorage 读取未缓存 | `utils/request/index.ts` | 性能损耗 | 从 Pinia Store 读取 token |
| 333 | WebSocket 无连接超时 | `smartBed/index.vue` | 连接超时无提示 | 添加连接超时检测 |

### 第53轮新增 P2（12 项，退款链路完整性+支付Handler架构+退款回调幂等+资金安全深度审计）

| # | 问题 | 文件 | 风险 | 建议 |
|---|---|---|---|---|
| 334 | 退款状态枚举与常量不一致（FAIL code 不同，CLOSED 状态缺失） | `RefundStatusEnum.java` / `TradingConstant.java` | 状态语义混淆 | 统一枚举定义，添加 CLOSED 状态 |
| 335 | 退款记录查询硬编码 `trading_channel = '小程序支付'` | `RefundRecordMapper.xml:313-319` | 跨渠道退款幂等校验失效 | 移除硬编码条件或添加渠道参数 |
| 336 | 退款查询只处理 SUCCESS 状态，其他状态会抛出异常 | `WechatCommonPayHandler.java:255-292` | 退款查询功能不完整 | 完善退款状态映射，支持查询退款中/关闭/异常状态 |
| 337 | `refundTrading` 方法无事务保护 | `WechatCommonPayHandler.java:154-252` | 微信退款成功但数据库操作失败时对账不一致 | 添加 `@Transactional` 注解 |
| 338 | 退款记录保存无幂等校验 | `WechatCommonPayHandler.java:216-241` | 微信重复回调时可能重复保存退款记录 | 添加退款记录唯一性校验 |
| 339 | 退款幂等校验存在 TOCTOU 并发问题 | `BasicBeforePayHandler.java:54-71` | 并发退款时两个请求都可能通过校验 | 添加数据库唯一索引兜底 |
| 340 | 退款金额校验不完整（未校验累计退款金额） | `BasicBeforePayHandler.java:111-137` | 多次部分退款可能超过交易单金额 | 查询已退款累计金额进行校验 |
| 341 | 金额核对容错过度（金额节点缺失时视为通过） | `WechatCommonPayHandler.java:138-152` | 金额不一致的交易单被错误标记为已结算 | 对旧交易单数据迁移，新交易单强制金额核对 |
| 342 | 退款查询结果可能为 null 导致 NPE | `WechatCommonPayHandler.java:261` | 系统崩溃 | 添加空值判断 |
| 343 | 退款记录查询全量加载到内存过滤 | `RefundRecordServiceImpl.java:98-111` | 数据量大时性能问题 | 添加 SQL 方法直接查询 SENDING 状态记录 |
| 344 | 交易金额回写无乐观锁 | `WechatCommonPayHandler.java:212-214` | 并发退款时可能覆盖退款金额 | 添加乐观锁或原子操作（refund = refund + amount） |
| 345 | 使用已弃用常量 `BigDecimal.ROUND_HALF_UP` | `WechatCommonPayHandler.java:150` | 精度问题 | 改为 `RoundingMode.HALF_UP` |

### 第54轮新增 P2（16 项，前端金额精度与表单验证安全+护理等级与房间床位管理系统深度审计）

| # | 问题 | 文件 | 风险 | 建议 |
|---|---|---|---|---|
| 346 | `decimalsReplenish` 未处理 NaN/Infinity | `src/utils/index.ts:199-225` | 金额格式化异常 | 添加 `isNaN`/`isFinite` 判断 |
| 347 | `decimalsReplenish` 负数处理逻辑冗余 | `src/utils/index.ts:206-208` | 负数格式错误 | 简化逻辑 |
| 348 | `onkeyup` 允许输入多个小数点 | `src/utils/index.ts:226-228` | 金额解析错误 | 添加小数点数量校验 |
| 349 | `onkeyup` 正则语义错误 | `src/utils/index.ts:227` | 过滤不完整 | 改为 `/[^\d.]/g` |
| 350 | 老人插入同名时修改姓名 | `ElderServiceImpl.java:58-64` | 数据混乱 | 身份证号唯一，不应修改姓名 |
| 351 | 老人状态使用魔法数字 | `ElderServiceImpl.java:55` | 可读性差 | 抽取 ElderStatus 枚举 |
| 352 | 床位服务无 IDOR 防护 | `BedServiceImpl.java` | 越权操作 | 添加归属校验 |
| 353 | 楼层服务无 IDOR 防护 | `FloorServiceImpl.java` | 越权操作 | 添加归属校验 |
| 354 | 楼层删除无关联校验 | `FloorServiceImpl.java:45-47` | 数据不一致 | 添加关联校验或逻辑删除 |
| 355 | `getDevice` 方法未设置床位基本信息 | `BedServiceImpl.java:70-82` | 信息不完整 | 查询床位信息并设置 |
| 356 | `BedMapper.getBedsByRoomId` 字段冲突 | `BedMapper.xml:89-102` | 数据覆盖 | 显式指定字段别名 |
| 357 | `FloorMapper.selectAll` GROUP BY 语义不清 | `FloorMapper.xml:77-85` | 查询结果不确定 | 移除不必要 JOIN |
| 358 | `RoomMapper.selectByFloorIdWithNur` N+1 查询 | `RoomMapper.xml:78-83` | 性能问题 | 使用 JOIN 替代嵌套查询 |
| 359 | 关闭余额账户无乐观锁 | `BalanceServiceImpl.java:106-129` | 并发重复删除 | 添加乐观锁或状态校验 |
| 360 | 入住配置 remark 解析脆弱 | `CheckInConfigServiceImpl.java:90-93` | 解析错误 | 使用结构化字段或 JSON |
| 361 | 入住期限校验未校验 null | `CheckInConfigServiceImpl.java:80-83` | NPE | 添加 null 判断 |

### 第55轮新增 P2（16 项，设备管理与IoT数据消费系统+预约来访与餐饮管理系统深度审计）

| # | 问题 | 文件 | 风险 | 建议 |
|---|---|---|---|---|
| 362 | readDeviceData/updateDeviceData/deleteDeviceData 无IDOR防护 | `DeviceDataServiceImpl.java:50-79` | 越权操作设备数据 | 添加归属校验或管理员权限校验 |
| 363 | updateDeviceData 硬编码 status="3" | `DeviceDataServiceImpl.java:71` | 可读性差 | 抽取为常量 |
| 364 | alertFilter 中 AtomicReference 在串行 forEach 中无意义 | `AmqpClient.java:243` | 代码理解成本高 | 改为普通 int 变量 |
| 365 | 告警阈值比较 float vs double 精度问题 | `AmqpClient.java:290` | 精度损失 | 统一使用 BigDecimal |
| 366 | 循环内单条插入设备数据 | `AmqpClient.java:207` | 性能瓶颈 | 改为批量插入 |
| 367 | 循环内调用 WebSocket 推送 | `AmqpClient.java:215` | 多次推送 | 循环结束后统一推送 |
| 368 | 来访服务所有操作均无IDOR防护 | `VisitServiceImpl.java:57-101` | 越权操作他人来访记录 | 添加归属校验 |
| 369 | 来访添加异常处理捕获所有Exception | `VisitServiceImpl.java:48-51` | 掩盖真实错误 | 只捕获 DuplicateKeyException |
| 370 | 来访添加日志不规范 | `VisitServiceImpl.java:49` | 非占位符日志 | 改为占位符格式 |
| 371 | 来访查询findAll无userId过滤 | `VisitServiceImpl.java:110-116` | 隐私泄露 | 添加用户过滤或管理员权限校验 |
| 372 | 预约update/visit无IDOR防护 | `ReservationServiceImpl.java:91-98,255-264` | 越权操作 | 添加归属校验 |
| 373 | 预约取消次数限制硬编码3次 | `ReservationServiceImpl.java:68` | 可配置性差 | 改为可配置 |
| 374 | 预约过期状态更新无null检查 | `ReservationServiceImpl.java:212-225` | NPE风险 | 添加null判断 |
| 375 | 点餐记录操作无IDOR防护 | `DiningOrderServiceImpl.java:75-91` | 越权操作他人点餐记录 | 添加归属校验 |
| 376 | 点餐金额计算未指定舍入模式 | `DiningOrderServiceImpl.java:68` | 精度丢失 | 使用setScale(2, RoundingMode.HALF_UP) |
| 377 | 设备数据服务无IDOR防护（readDeviceData） | `DeviceDataServiceImpl.java:51-57` | 越权查看 | 添加归属校验 |

### 第67轮新增 P2（29 项，护理任务服务+订单服务+前端护理任务详情页+前端用户权限页面深度审计）

| # | 问题 | 文件 | 风险 |
|---|---|---|---|
| 1 | `nursingElderMapper` 未添加依赖注入注解 | `NursingTaskServiceImpl.java:194` | 运行时 NPE |
| 2 | `userService` 未添加依赖注入注解 | `NursingTaskServiceImpl.java:197` | 运行时 NPE |
| 3 | `nursingTaskMapper` 未添加依赖注入注解 | `NursingTaskServiceImpl.java:312` | 运行时 NPE |
| 4 | 依赖注入注解不统一 | `NursingTaskServiceImpl.java` | 代码风格不统一 |
| 5 | 护理任务服务所有方法无 IDOR 防护 | `NursingTaskServiceImpl.java` | 越权操作 |
| 6 | `createOrder` 事务注解缺少 rollbackFor | `OrderServiceImpl.java:95` | 受检异常不回滚 |
| 7 | `createOrder` 调用微信支付非事务方法 | `OrderServiceImpl.java:128` | 数据不一致 |
| 8 | `searchOrders` 分页参数类型不安全 | `OrderServiceImpl.java:251` | ClassCastException |
| 9 | `cancelOrder` 无事务注解 | `OrderServiceImpl.java:160-191` | 数据不一致 |
| 10 | `delete` 无关联校验 | `OrderServiceImpl.java:344-352` | 数据不一致 |
| 11 | `doOrder(String)` 无状态校验 | `OrderServiceImpl.java:193-196` | 状态错乱 |
| 12 | `getById` 无 IDOR 防护 | `OrderServiceImpl.java:230-233` | 越权查看 |
| 13 | 魔法数字 paymentStatus=1 | `OrderServiceImpl.java:117` | 可读性差 |
| 14 | `route.query.id as string` 类型断言不安全 | `serve/task/details.vue:58` | 页面崩溃 |
| 15 | `getBaseData` 无错误处理 | `serve/task/details.vue:63-68` | 用户无感知 |
| 16 | `handleForbiddenSub` 失败无提示 | `serve/task/index.vue:203-214` | 用户无感知 |
| 17 | `dialogDeleteVisible` 无对应模板 | `serve/task/index.vue:270-273` | 点击删除无反应 |
| 18 | `handleReset` 冗余 delete 操作 | `serve/task/index.vue:226-245` | 代码冗余 |
| 19 | `estimatedServerTime` 初始化类型不匹配 | `DialogFormExecute.vue:143` | 时间显示异常 |
| 20 | `dataLoading` 重复赋值 | `permission/user/index.vue:145,162` | 代码冗余 |
| 21 | `getTableData` 错误处理为空 catch | `permission/user/index.vue:172-173` | 用户无感知 |
| 22 | `getTreeData` 无错误处理 | `permission/user/index.vue:177-186` | 用户无感知 |
| 23 | `addUserDeta` 无错误处理 | `permission/user/index.vue:202-211` | 用户无感知 |
| 24 | `delUserHandle` 无错误处理 | `permission/user/index.vue:316-323` | 用户无感知 |
| 25 | `selectedRowKeys` 默认值异常 | `permission/user/components/TableList.vue:169` | 默认选中异常 |
| 26 | `rowKey="index"` | `permission/user/components/TableList.vue:133` | 渲染异常 |
| 27 | `watch(props, ...)` 整个 props 监听 | `permission/user/components/TableList.vue:115-119` | 性能问题 |
| 28 | `sex` 单选框默认值绑定错误 | `permission/user/components/DialogForm.vue:98` | 性别默认值异常 |
| 29 | 依赖注入注解不统一 | `NursingTaskServiceImpl.java` | 代码风格不统一 |

### 第66轮新增 P2（29 项，告警规则服务+设备数据服务+前端设备设施与设备管理页面深度审计）

| # | 问题 | 文件 | 风险 |
|---|---|---|---|
| 1 | `readAlertRule` 无空值判断 | `AlertRuleServiceImpl.java:52-58` | NPE |
| 2 | `deleteAlertRule` 无关联校验 | `AlertRuleServiceImpl.java:35-37` | 数据不一致 |
| 3 | `createAlertRule` 无参数校验 | `AlertRuleServiceImpl.java:62-67` | 脏数据 |
| 4 | `enableOrDisable` 无状态校验 | `AlertRuleServiceImpl.java:70-72` | 重复操作 |
| 5 | 告警规则服务 delete/read 无 IDOR 防护 | `AlertRuleServiceImpl.java` | 越权操作 |
| 6 | `getAlertRulePage` 中 `setProductKey` 疑似冗余 | `AlertRuleServiceImpl.java:27` | 代码冗余 |
| 7 | `readDeviceData` 返回 null 未处理 | `DeviceDataServiceImpl.java:51-57` | 前端 NPE |
| 8 | `updateDeviceData` 使用 fastjson | `DeviceDataServiceImpl.java:66` | 安全漏洞 |
| 9 | `updateDeviceData` 使用魔法数字 "3" | `DeviceDataServiceImpl.java:71` | 可读性差 |
| 10 | `deleteDeviceData` 无关联校验 | `DeviceDataServiceImpl.java:77-79` | 数据不一致 |
| 11 | 设备数据服务所有方法无 IDOR 防护 | `DeviceDataServiceImpl.java` | 越权操作 |
| 12 | `createDeviceData` 无参数校验 | `DeviceDataServiceImpl.java:42-48` | 脏数据 |
| 13 | 分页参数未使用常量 | `DeviceDataServiceImpl.java:82-93` | 可优化 |
| 14 | `dataLoading` 初始化为 false（设施） | `facility/index.vue:77,83` | loading 失效 |
| 15 | `handleSub` 失败无提示 | `facility/index.vue:88-100` | 用户无感知 |
| 16 | `dataLoading` 未绑定到模板 | `facility/index.vue:21-27` | loading 无效 |
| 17 | `rowKey="index"`（设施） | `facility/components/TableList.vue:95` | 渲染异常 |
| 18 | `handleOpen` 按钮样式与逻辑不一致 | `facility/components/TableList.vue:38` | 重复处理 |
| 19 | `dataLoading` 初始化为 false（设备） | `equipment/index.vue:159,170` | loading 失效 |
| 20 | `setTime` 定时器逻辑错误 | `equipment/index.vue:210-216` | 列表不刷新 |
| 21 | `handleAdd`/`handleEditForm` 失败无提示 | `equipment/index.vue:189-207` | 用户无感知 |
| 22 | `handleDelete` 失败无提示 | `equipment/index.vue:254-265` | 用户无感知 |
| 23 | `getProduct` 失败无处理 + productData[0] 可能 NPE | `equipment/index.vue:120-127` | 页面崩溃 |
| 24 | `getDetails` 失败无处理 | `equipment/index.vue:174-187` | 用户无感知 |
| 25 | `handleRadio` 重置表单数据 | `DialogFrom.vue:375-399` | 表单异常 |
| 26 | `getStrArr` 无空值判断 | `DialogFrom.vue:368-373` | 页面崩溃 |
| 27 | `rowKey="index"`（设备） | `equipment/components/TableList.vue:136` | 渲染异常 |
| 28 | URL 参数未编码 | `equipment/components/TableList.vue:155-158` | URL 异常 |
| 29 | `watch(props, ...)` 整个 props 监听 | `equipment/components/TableList.vue:129-131` | 性能问题 |

### 第65轮新增 P2（29 项，护理等级服务+护理项目服务+护理计划服务+护理项目计划服务+前端护理等级页面深度审计）

| # | 问题 | 文件 | 风险 |
|---|---|---|---|
| 1 | `listByPage` 分页参数类型错误 | `NursingLevelServiceImpl.java:61` | 类型不安全 |
| 2 | `getById` 无空值判断 | `NursingLevelServiceImpl.java:40` | NPE |
| 3 | `findByName` 全表扫描 | `NursingLevelServiceImpl.java:97` | 性能问题 |
| 4 | 护理等级服务所有方法无 IDOR 防护 | `NursingLevelServiceImpl.java` | 越权操作 |
| 5 | `insertBatch` 无参数校验 | `NursingLevelServiceImpl.java:32-35` | 可优化 |
| 6 | `enableOrDisable` 无状态校验 | `NursingLevelServiceImpl.java:67-69` | 重复操作 |
| 7 | `getByPage` 使用 `getResult()` | `NursingProjectServiceImpl.java:62-66` | 兼容性差 |
| 8 | `getById` 无空值判断 | `NursingProjectServiceImpl.java:49-53` | NPE |
| 9 | 护理项目服务所有方法无 IDOR 防护 | `NursingProjectServiceImpl.java` | 越权操作 |
| 10 | `add` 无参数校验 | `NursingProjectServiceImpl.java:42-46` | 重复数据 |
| 11 | `deleteById` 无关联校验 | `NursingProjectServiceImpl.java:90-92` | 数据不一致 |
| 12 | `add` 事务未指定 rollbackFor | `NursingPlanServiceImpl.java:48` | 受检异常不回滚 |
| 13 | `update` 事务未指定 rollbackFor | `NursingPlanServiceImpl.java:62` | 受检异常不回滚 |
| 14 | `listByPage` 分页参数类型错误 | `NursingPlanServiceImpl.java:132` | 类型不安全 |
| 15 | `getById` 返回 null 未处理 | `NursingPlanServiceImpl.java:102-108` | 前端 NPE |
| 16 | 护理计划服务所有方法无 IDOR 防护 | `NursingPlanServiceImpl.java` | 越权操作 |
| 17 | `deleteById` 无关联校验 | `NursingPlanServiceImpl.java:92-94` | 数据不一致 |
| 18 | 依赖注入字段名拼写错误 | `NursingProjectPlanServiceImpl.java:21-24` | 代码冗余 |
| 19 | `getById` 无空值判断 | `NursingProjectPlanServiceImpl.java:45-48` | NPE |
| 20 | 护理项目计划服务所有方法无 IDOR 防护 | `NursingProjectPlanServiceImpl.java` | 越权操作 |
| 21 | `addList` 无参数校验 | `NursingProjectPlanServiceImpl.java:51-54` | 可优化 |
| 22 | `dataLoading` 初始化为 false | `grade/index.vue:107,113` | loading 失效 |
| 23 | 无错误处理 | `grade/index.vue:106-122` | 用户无感知 |
| 24 | `statusList[row.status].label` 可能 undefined | `grade/constants.ts:62` | 显示异常 |
| 25 | `rowKey="index"` | `grade/components/TableList.vue:109` | 渲染异常 |
| 26 | `handleForbiddenSub` 失败无提示 | `grade/index.vue:155-166` | 用户无感知 |
| 27 | `getPlanList` 仅判断 code === 200 | `grade/index.vue:117-122` | 扩展性差 |
| 28 | 护理费用格式化问题 | `grade/components/TableList.vue:23` | 金额显示不统一 |
| 29 | `fee` 字段初始化为字符串 '0.00' | `DialogFrom.vue:245` | 类型不一致 |

### 第64轮新增 P2（36 项，房间服务+设备服务+来访服务+预约服务+前端预约来访页面深度审计）

| # | 问题 | 文件 | 风险 |
|---|---|---|---|
| 1 | `getRoomsWithDeviceByFloorId` N+1 查询 | `RoomServiceImpl.java:156,175` | 性能灾难 |
| 2 | `getRoom` 重复计算 `occupiedBeds` | `RoomServiceImpl.java:85-94` | 代码冗余 |
| 3 | `getRoom` 床位状态使用魔法数字 1 | `RoomServiceImpl.java:85,91` | 可读性差 |
| 4 | `addRoom` 无参数校验 | `RoomServiceImpl.java:45-49` | 重复数据 |
| 5 | `deleteRoom` 无关联校验 | `RoomServiceImpl.java:57-59` | 数据不一致 |
| 6 | 房间服务所有方法无 IDOR 防护 | `RoomServiceImpl.java` | 越权操作 |
| 7 | `getRoom` 无空值判断 | `RoomServiceImpl.java:79-83` | NPE |
| 8 | `getRoomsWithDeviceByFloorId` 空值判断缺失 | `RoomServiceImpl.java:171` | NPE |
| 9 | `registerDevice` 阿里云回滚失败无告警 | `DeviceServiceImpl.java:61-66` | 数据不一致 |
| 10 | `updateDevice` 无事务注解 | `DeviceServiceImpl.java:75-104` | 数据不一致 |
| 11 | `updateDevice` 设备不存在时重复设置字段 | `DeviceServiceImpl.java:89,92` | 代码冗余 |
| 12 | 设备服务所有方法无 IDOR 防护 | `DeviceServiceImpl.java` | 越权操作 |
| 13 | `queryDevice` 返回 null | `DeviceServiceImpl.java:114` | 前端 NPE |
| 14 | `deleteDevice` 先删阿里云再删本地 | `DeviceServiceImpl.java:154-162` | 数据不一致 |
| 15 | 来访服务所有方法无 IDOR 防护 | `VisitServiceImpl.java` | 越权操作 |
| 16 | `add` 未校验手机号格式 | `VisitServiceImpl.java:38-52` | 脏数据 |
| 17 | `update` 无状态校验 | `VisitServiceImpl.java:58-66` | 业务逻辑错误 |
| 18 | `cancelVisit` 无状态校验 | `VisitServiceImpl.java:72-81` | 业务逻辑错误 |
| 19 | `findById` 返回 null 未处理 | `VisitServiceImpl.java:95-101` | 前端 NPE |
| 20 | `findAll` 未校验手机号格式 | `VisitServiceImpl.java:110-116` | 查询错误 |
| 21 | `add` 未校验手机号格式 | `ReservationServiceImpl.java:53-85` | 脏数据 |
| 22 | `update` 无 IDOR 防护 | `ReservationServiceImpl.java:91-99` | 越权修改 |
| 23 | `update` 无状态校验 | `ReservationServiceImpl.java:91-99` | 业务逻辑错误 |
| 24 | `convertTimeToStr` 使用 SimpleDateFormat | `ReservationServiceImpl.java:205-207` | 性能问题 |
| 25 | `updateVisitReservationStatusToExpiredIfNotCompleted` 时区问题 | `ReservationServiceImpl.java:213-225` | 时间不一致 |
| 26 | `visit` 无 IDOR 防护 | `ReservationServiceImpl.java:255-264` | 越权操作 |
| 27 | `dataLoading` 初始化为 false（来访） | `comeVisit/index.vue:83,89` | loading 失效 |
| 28 | 无错误处理（来访） | `comeVisit/index.vue:82-98` | 用户无感知 |
| 29 | `statusList[row.type].label` 可能 undefined | `comeVisit/constants.ts:22` | 显示异常 |
| 30 | `rowKey="index"`（来访） | `comeVisit/components/TableList.vue:72` | 渲染异常 |
| 31 | `handleRadio` 重置表单数据 | `DialogFrom.vue:240-244` | 表单异常 |
| 32 | 手机号未脱敏展示（来访） | `comeVisit/constants.ts:32-34` | 敏感信息泄露 |
| 33 | `dataLoading` 初始化为 false（预约） | `subscribe/index.vue:77,83` | loading 失效 |
| 34 | 无错误处理（预约） | `subscribe/index.vue:76-85` | 用户无感知 |
| 35 | 手机号未脱敏展示（预约） | `subscribe/constants.ts` | 敏感信息泄露 |
| 36 | `handleSubmit` 仅判断 code === 200 | `subscribe/index.vue:87-98` | 扩展性差 |

### 第63轮新增 P2（36 项，入住配置服务+床位服务+楼层服务+前端入住申请与退住申请页面深度审计）

| # | 问题 | 文件 | 风险 |
|---|---|---|---|
| 1 | `checkIn` 未指定 rollbackFor | `CheckInConfigServiceImpl.java:76` | 数据不一致 |
| 2 | `checkIn` 床位信息拼接使用 `:` 分隔 | `CheckInConfigServiceImpl.java:92-93` | 解析困难 |
| 3 | `bedById.setBedNumber(bedById.getBedNumber())` 自赋值 | `CheckInConfigServiceImpl.java:104` | 代码冗余 |
| 4 | `checkIn` 无 IDOR 防护 | `CheckInConfigServiceImpl.java:78-146` | 越权操作资金/床位 |
| 5 | `applyNursingLevel` 预建最小配置无唯一约束保护 | `CheckInConfigServiceImpl.java:187-193` | 重复数据 |
| 6 | `checkIn` 中 `elderMapper.selectByPrimaryKey` 无空值判断 | `CheckInConfigServiceImpl.java:111-114` | NPE |
| 7 | `checkIn` 中 `checkInMapper.selectByPrimaryKey` 无空值判断 | `CheckInConfigServiceImpl.java:117-125` | NPE |
| 8 | `addBed` 使用魔法数字 0 | `BedServiceImpl.java:28` | 可读性差 |
| 9 | `updateBed` 无 IDOR 防护 | `BedServiceImpl.java:33-42` | 越权修改 |
| 10 | `deleteBedById` 无 IDOR + 无关联校验 | `BedServiceImpl.java:45-47` | 越权删除 |
| 11 | `getBedById` 无 IDOR 防护 | `BedServiceImpl.java:51-53` | 越权查看 |
| 12 | `getDevice` 设备查询范围确认 | `BedServiceImpl.java:72` | 设备查询不完整 |
| 13 | `getDevice` 设备状态判断逻辑语义不清 | `BedServiceImpl.java:73-79` | 状态含义不明 |
| 14 | `addFloor` 无参数校验 | `FloorServiceImpl.java:35-39` | 重复数据 |
| 15 | `deleteFloor` 无关联校验 | `FloorServiceImpl.java:45-47` | 数据不一致 |
| 16 | `getFloor` 无空值判断 | `FloorServiceImpl.java:63-68` | NPE |
| 17 | 楼层服务所有方法无 IDOR 防护 | `FloorServiceImpl.java` | 越权操作 |
| 18 | `dataLoading` 初始化为 false（入住列表） | `enter/index.vue:58,64` | loading 失效 |
| 19 | 无错误处理（入住列表） | `enter/index.vue:57-66` | 用户无感知 |
| 20 | `rowKey="index"`（入住 TableList） | `TableList.vue:90` | 渲染异常 |
| 21 | `route.query.* as string` 类型断言不安全 | `enter/details.vue:409-411` | 页面崩溃 |
| 22 | `apply.value.clientHeight` 可能 NPE | `RightApply.vue:111` | 页面崩溃 |
| 23 | `height()` 函数名与变量名冲突 | `enter/details.vue:427-441` | 可读性差 |
| 24 | scroll 监听器使用 className 判断 | `enter/details.vue:512-519` | 滚动判断失效 |
| 25 | `approveData.value.retreat.id` 类型转换 | `enter/details.vue:533` | 数据错误 |
| 26 | 大量 `JSON.parse` 无 try/catch | `enter/details.vue:575,589,603,615` | 页面崩溃 |
| 27 | `approveData` 初始化导致大量 `retreat?.` 判断 | `enter/details.vue` | 代码冗余 |
| 28 | `handleIsChick` 定时器逻辑错误 | `enter/details.vue:679-683` | 代码冗余 |
| 29 | 步骤条点击逻辑判断顺序问题 | `enter/details.vue:950-966` | 逻辑混乱 |
| 30 | userStore 存储身份证号/手机号明文 | `enter/details.vue` | 敏感数据泄露 |
| 31 | 状态机复杂（isShowSave/isShowTab3） | `enter/details.vue` | 维护困难 |
| 32 | `signDate` 格式拼接依赖前端时区 | `enter/details.vue:822-824` | 时间不一致 |
| 33 | `dataLoading` 初始化为 false（退住列表） | `quit/index.vue:55,61` | loading 失效 |
| 34 | 无错误处理（退住列表） | `quit/index.vue:54-63` | 用户无感知 |
| 35 | `handleClear` 赋值为空字符串而非 delete | `quit/index.vue:97-105` | 空字符串传递 |
| 36 | `rowKey="index"`（退住 TableList） | `quit/components/TableList.vue:84` | 渲染异常 |

### 第62轮新增 P2（19 项，余额服务+老人服务资金安全核心+前端余额查询与房间类型管理页面深度审计）

| # | 问题 | 文件 | 风险 |
|---|---|---|---|
| 1 | `save` 无事务注解 | `BalanceServiceImpl.java:55-77` | 并发资损 |
| 2 | `page` N+1 查询确认 | `BalanceServiceImpl.java:87-97` | 性能问题 |
| 3 | `selectByElderId` 无 IDOR 防护 | `BalanceServiceImpl.java:36-38` | 越权查看 |
| 4 | `close` 无 IDOR 防护 | `BalanceServiceImpl.java:108-129` | 越权操作 |
| 5 | 重名处理逻辑可疑（修改姓名） | `ElderServiceImpl.java:57-64` | 数据混乱 |
| 6 | `selectByPrimaryKey` 无 IDOR 防护 | `ElderServiceImpl.java:82-85` | 越权查看 |
| 7 | `updateByPrimaryKey` 无 IDOR 防护 | `ElderServiceImpl.java:113-116` | 越权修改 |
| 8 | `updateByPrimaryKeySelective` 无 IDOR 防护 | `ElderServiceImpl.java:91-107` | 越权修改 |
| 9 | `deleteByPrimaryKey` 无 IDOR + 无关联校验 | `ElderServiceImpl.java:43-45` | 越权删除 |
| 10 | `insert` 状态使用魔法数字 4 | `ElderServiceImpl.java:55` | 可读性差 |
| 11 | `selectListForJob` 事务边界确认 | `ElderServiceImpl.java:144-148` | 无实际影响 |
| 12 | `dataLoading` 初始化为 false | `financing/balance/index.vue:47,54` | loading 失效 |
| 13 | 无错误处理 | `financing/balance/index.vue:46-55` | 用户无感知 |
| 14 | 金额字段未格式化 | `financing/balance/constants.ts:22-28` | 显示不友好 |
| 15 | `getFloorId` 调用 `getAllFloorList` 潜在无限循环 | `houseType/index.vue:469-483` | 页面卡死 |
| 16 | `tabData.value[0].id]` 无空判断 | `houseType/index.vue:256` | 页面崩溃 |
| 17 | 删除房间/床位失败无提示 | `houseType/index.vue:371-377,420-426` | 用户无感知 |
| 18 | 楼层删除逻辑复杂 | `houseType/index.vue:321-332` | 维护困难 |
| 19 | `dataLoading` 未在模板中使用 | `houseType/index.vue:173` | loading 无效 |

### 第61轮新增 P2（17 项，退住结算服务资金安全核心+前端护理计划与护理项目页面深度审计）

| # | 问题 | 文件 | 风险 |
|---|---|---|---|
| 1 | `retreatClearingBill` 无事务注解 | `RetreatSettlementServiceImpl.java:119-149` | 资金不一致 |
| 2 | `prepaidAmountToArrearage` 无事务 | `RetreatSettlementServiceImpl.java:277-289` | 资金不一致 |
| 3 | `dueBackToPrepaidAmount` 无事务 | `RetreatSettlementServiceImpl.java:415-511` | 资金不一致 |
| 4 | `retreatSettlement` 无 IDOR 防护 | `RetreatSettlementServiceImpl.java:72-116` | 越权查看财务数据 |
| 5 | `retreatClearingBill` 无 IDOR 防护 | `RetreatSettlementServiceImpl.java:119-149` | 越权操作资金 |
| 6 | 删除护理任务在资金操作之后 | `RetreatSettlementServiceImpl.java:142-148` | 数据不一致 |
| 7 | `balanceService.save` 覆盖式更新 | `RetreatSettlementServiceImpl.java:288,506` | 并发资损 |
| 8 | `insertBatch` 无幂等校验（退款记录） | `RetreatSettlementServiceImpl.java:285-287,510` | 重复记录 |
| 9 | `insertBatch` 无幂等校验（交易单） | `RetreatSettlementServiceImpl.java:283-284` | 重复记录 |
| 10 | `new BigDecimal(0)` 仍存在 | `RetreatSettlementServiceImpl.java:319,335` | 代码不一致 |
| 11 | `dataLoading` 初始化为 false（护理计划） | `serve/plan/nurse/index.vue:119,125` | loading 失效 |
| 12 | `getAllProject` 未处理失败 | `serve/plan/nurse/index.vue:130-134` | 用户无感知 |
| 13 | `handleClose` 重复刷新 | `serve/plan/nurse/index.vue:195-198` | 性能浪费 |
| 14 | `handleForbiddenSub` 失败无提示（护理计划） | `serve/plan/nurse/index.vue:167-178` | 用户无感知 |
| 15 | `dataLoading` 初始化为 false（护理项目） | `serve/plan/project/index.vue:103,110` | loading 失效 |
| 16 | `handleClose` 不刷新列表 | `serve/plan/project/index.vue:171-174` | 数据不刷新 |
| 17 | `handleForbiddenSub` 失败无提示（护理项目） | `serve/plan/project/index.vue:144-155` | 用户无感知 |

### 第60轮新增 P2（22 项，AI智能助手+微信服务+看板统计+知识库服务+前端AI助手/看板/护理任务详情页面深度审计）

| # | 问题 | 文件 | 风险 |
|---|---|---|---|
| 1 | `matchKnowledge` 全表扫描 | `AiChatServiceImpl.java:110` | 性能问题 |
| 2 | `isHit` 逻辑包含"标题包含问题"误判 | `AiChatServiceImpl.java:128-131` | 匹配精度下降 |
| 3 | `buildMockAnswer` 重复拼接内容 | `AiChatServiceImpl.java:154-161` | 用户体验 |
| 4 | `callDashScope` 返回内容未清洗 | `AiChatServiceImpl.java:202` | 回答冗余 |
| 5 | `HttpUtil.get/post` 未配置超时 | `WechatServiceImpl.java:46,63,92` | 线程阻塞 |
| 6 | `getOpenid` 返回完整 JSONObject（含 session_key） | `WeChatServiceImpl.java:53` | 敏感信息泄露 |
| 7 | `getOpenid` 错误码判断不完整 | `WeChatServiceImpl.java:49-51` | 无法区分正常/异常 |
| 8 | `getToken` 双重解析 JSON | `WeChatServiceImpl.java:65-70` | 性能浪费 |
| 9 | 每次请求执行 9 次 DB 查询 | `DashboardServiceImpl.java:50-81` | 性能问题 |
| 10 | `fillPoints` hour/day 解析可能越界无日志 | `DashboardServiceImpl.java:155` | 数据静默丢失 |
| 11 | 月窗上界语义需确认 | `DashboardServiceImpl.java:56-59` | 数据不一致 |
| 12 | `delete` 无 IDOR 防护 | `AiKnowledgeServiceImpl.java:49-51` | 越权删除 |
| 13 | `detail` 可能返回 null NPE | `AiKnowledgeServiceImpl.java:54-57` | 500 |
| 14 | `messages` 使用 index 作为 key | `ai/assistant/index.vue:29` | 渲染异常 |
| 15 | 未限制发送频率（连点） | `ai/assistant/index.vue:87-113` | 重复发送 |
| 16 | 错误处理仅 MessagePlugin | `ai/assistant/index.vue:107-108` | 用户无法感知具体错误 |
| 17 | `sourceText` 初始值硬编码 | `ai/assistant/index.vue:75` | 模式显示不一致 |
| 18 | `roleLabels.forEach` 未做空值判断 | `dashboard/base/index.vue:34` | 首页崩溃 |
| 19 | `constants.ts` 硬编码模拟数据 | `dashboard/base/constants.ts:17-414` | 数据不真实 |
| 20 | `constants.ts` 手机号明文 | `dashboard/base/constants.ts:486-887` | 敏感信息泄露 |
| 21 | `route.query.id as string` 类型断言不安全 | `serve/task/details.vue:58` | 页面崩溃 |
| 22 | 未处理接口调用失败 | `serve/task/details.vue:63-68` | 空白页 |

### 第59轮新增 P2（22 项，订单服务+护理任务服务+前端订单与护理任务页面深度审计）

| # | 问题 | 文件 | 风险 |
|---|---|---|---|
| 1 | `createOrder` 事务未指定 rollbackFor | `OrderServiceImpl.java:95` | 数据不一致 |
| 2 | `cancelOrder` 无事务注解 | `OrderServiceImpl.java:160-191` | 数据不一致 |
| 3 | `cancelOrder` 微信关闭交易失败无补偿 | `OrderServiceImpl.java:189` | 状态不一致 |
| 4 | `createOrderCheck` 返回 null | `OrderServiceImpl.java:366-375` | 前端 NPE |
| 5 | `searchOrders` 未校验权限 | `OrderServiceImpl.java:250` | 潜在越权 |
| 6 | `selectByPrimaryKey` 护理等级为空时仅日志 | `NursingTaskServiceImpl.java:86-97` | 用户体验 |
| 7 | `createMonthTask` 执行时间格式校验不完整 | `NursingTaskServiceImpl.java:278-281` | 解析失败 |
| 8 | `createMonthTask` 执行时间解析可能越界 | `NursingTaskServiceImpl.java:287` | 时间错误 |
| 9 | `createTaskByMonth` span 计算逻辑复杂 | `NursingTaskServiceImpl.java:322-323` | 可读性差 |
| 10 | `getTasksByPage` 未确认 status 使用 | `NursingTaskServiceImpl.java:206-211` | 查询不准 |
| 11 | `dataLoading` 初始化为 false | `order/index.vue:90,96` | loading 失效 |
| 12 | `handleRefundSubmit` 成功后调用错误关闭方法 | `order/index.vue:176` | 弹窗不关闭 |
| 13 | `statusList[row.status].label` 可能 undefined | `order/constants.ts:80` | 状态异常 |
| 14 | `statusList[row.paymentStatus].label` 可能 undefined | `order/constants.ts:106` | 状态异常 |
| 15 | `baseData.refundRecordVo.refundStatus` 可能 NPE | `details.vue:65,78,104` | 条件异常 |
| 16 | `baseData.tradingVo.updateTime` 可能 NPE | `details.vue:13` | 时间异常 |
| 17 | `route.query.id as string` 类型断言不安全 | `details.vue:158` | 页面崩溃 |
| 18 | 步骤条 current 直接等于 status | `details.vue:167` | 步骤条异常 |
| 19 | `dataLoading` finally 重复赋值 | `serve/task/index.vue:126,132` | 代码冗余 |
| 20 | `handleReset` 先赋值再 delete | `serve/task/index.vue:234-241` | 代码冗余 |
| 21 | `handleSearch` 时间戳格式 | `serve/task/index.vue:219-220` | 格式不匹配 |
| 22 | 三套 COLUMNS 定义重复 | `serve/task/constants.ts` | 代码重复 |

### 第58轮新增 P2（30 项，入住退住流程核心服务+合同/护理等级/护理计划/护理项目服务+前端客户与合同页面深度审计）

| # | 问题 | 文件 | 风险 |
|---|---|---|---|
| 1 | `createCheckIn` 事务未指定 rollbackFor | `CheckInServiceImpl.java:81` | 数据不一致 |
| 2 | `getCheckIn` remark 解析无防护 | `CheckInServiceImpl.java:258-262` | NPE |
| 3 | `getCheckIn` contract 可能 NPE | `CheckInServiceImpl.java:376-382` | NPE |
| 4 | 重复 `getRecoreVo` 方法 | `CheckInServiceImpl.java:205-208` | 代码重复 |
| 5 | `setVariables` dept.getLeaderId() 可能 NPE | `RetreatServiceImpl.java:256-259` | NPE |
| 6 | `setVariables` jsDept.getLeaderId() 可能 NPE | `RetreatServiceImpl.java:272-275` | NPE |
| 7 | 重复 `getRecoreVo` 方法 | `RetreatServiceImpl.java:237-240` | 代码重复 |
| 8 | `selectByPage` 分页后未做数据权限过滤确认 | `RetreatServiceImpl.java:511-517` | 潜在越权 |
| 9 | `page` 方法 N+1 查询（300 次/100 条） | `MemberServiceImpl.java:226-234` | 性能灾难 |
| 10 | `login` 新用户 save 无事务 | `MemberServiceImpl.java:65-75` | 孤儿记录 |
| 11 | `getById` 无 IDOR 防护 | `ContractServiceImpl.java:87-90` | 越权查看 |
| 12 | `deleteById` 无 IDOR 防护 + 无关联校验 | `ContractServiceImpl.java:234-237` | 越权删除 |
| 13 | `update` 无 IDOR 防护 | `ContractServiceImpl.java:222-227` | 越权修改 |
| 14 | `sign` taskId 归属权未校验 | `ContractServiceImpl.java:184` | 越权完成 |
| 15 | `findByName` 全表扫描 | `NursingLevelServiceImpl.java:97-100` | 性能问题 |
| 16 | 无 IDOR 防护（护理等级） | `NursingLevelServiceImpl.java` | 越权操作 |
| 17 | `add` 事务未指定 rollbackFor | `NursingPlanServiceImpl.java:48` | 数据不一致 |
| 18 | `update` 事务未指定 rollbackFor | `NursingPlanServiceImpl.java:62` | 数据不一致 |
| 19 | `deleteById` 无关联校验 | `NursingPlanServiceImpl.java:91-94` | 数据不一致 |
| 20 | `enableOrDisable` 无状态校验 | `NursingPlanServiceImpl.java:150-152` | 状态误操作 |
| 21 | 无 IDOR 防护（护理项目） | `NursingProjectServiceImpl.java` | 越权操作 |
| 22 | `enableOrDisable` 无状态校验 | `NursingProjectServiceImpl.java:95-97` | 状态误操作 |
| 23 | `dataLoading` 初始化为 false | `client/index.vue:47,53` | loading 失效 |
| 24 | `rowKey` 使用 index | `TableList.vue:88` | 渲染异常 |
| 25 | 手机号明文展示 | `constants.ts:17-20` | 敏感信息泄露 |
| 26 | 身份证号明文展示（潜在） | `constants.ts` | 敏感信息泄露 |
| 27 | `dataLoading` 初始化为 false | `contract/index.vue:48,54` | loading 失效 |
| 28 | `target="black"` 拼写错误 | `details.vue:75,112` | 用户体验差 |
| 29 | 身份证号明文展示 | `details.vue:21` | 敏感信息泄露 |
| 30 | 返回路径硬编码 | `details.vue:165-167` | 路由跳转失败 |

### 第57轮新增 P2（18 项，Activiti工作流与审批模块+房间类型管理深度审计）

| # | 问题 | 文件 | 风险 |
|---|---|---|---|
| 1 | `getNextAssignee` 无 null 防御（assignee 可能为 null） | `ActFlowCommServiceImpl.java:67-76` | NPE |
| 2 | `closeProcess` 取首任务无空判断 | `ActFlowCommServiceImpl.java:407` | IndexOutOfBoundsException |
| 3 | 删除历史任务使用魔法数字 | `ActFlowCommServiceImpl.java:349-351` | 可读性差 |
| 4 | 撤回/驳回共用 `anyJump` 但删除节点语义混淆 | `ActFlowCommServiceImpl.java:494-518` | 误删节点 |
| 5 | `getRejectTargetActivity` first 模式无空判断 | `ActFlowCommServiceImpl.java:666-668` | IndexOutOfBoundsException |
| 6 | 撤回/驳回操作缺少任务归属校验 | `ActFlowCommServiceImpl.java:494-518` | 越权操作 |
| 7 | `submitRetreat` taskId 归属权未校验 | `RetreatApprovalServiceImpl.java:84-301` | 越权审批 |
| 8 | 撤回/驳回/撤销操作缺少任务归属校验 | `RetreatApprovalServiceImpl.java:303-487` | 越权操作 |
| 9 | `revocation` 删除解除协议 PDF 时机错误 | `RetreatApprovalServiceImpl.java:369-373` | 数据残留 |
| 10 | 撤回操作释放床位但未删除入住配置 | `CheckInApprovalServiceImpl.java:136-148` | 脏数据 |
| 11 | 撤回/撤销操作缺少任务归属校验 | `CheckInApprovalServiceImpl.java:122-240` | 越权操作 |
| 12 | `cancel` 先减状态再置 CLOSED 存在状态错乱风险 | `CheckInApprovalServiceImpl.java:219-222` | 状态不一致 |
| 13 | `approverNameRole` 字段语义不清（实际存 IP） | `AccraditationRecordServiceImpl.java:65-66` | 语义误解 |
| 14 | `userRoleVoList.get(0)` 无空判断 | `AccraditationRecordServiceImpl.java:60-63` | IndexOutOfBoundsException |
| 15 | `removeRoomType` 无关联校验 + 图片删除前置 | `RoomTypeServiceImpl.java:48-56` | 数据不一致 |
| 16 | `findRoomTypeById` 可能返回 null 导致 NPE | `RoomTypeServiceImpl.java:52-53` | NPE |
| 17 | `enableOrDisable` 无状态校验 | `RoomTypeServiceImpl.java:117-119` | 状态误操作 |
| 18 | `convertToVOList` 使用 `==` 比较枚举 | `RoomTypeServiceImpl.java:127` | 潜在比较错误 |

### 第56轮新增 P2（14 项，请假流程与退住账单系统+IoT设备与告警规则系统+护理项目计划系统深度审计）

| # | 问题 | 文件 | 风险 | 建议 |
|---|---|---|---|---|
| 378 | submitLeave/auditReject/revocation/disapprove/cancel 5个事务方法未指定rollbackFor | `LeaveServiceImpl.java:274,333,373,417,449` | Activiti受检异常时不回滚 | 改为@Transactional(rollbackFor=Exception.class) |
| 379 | setVariables 中 leave/dept 可能为null导致NPE | `LeaveServiceImpl.java:191,198` | 系统崩溃 | 添加null判断 |
| 380 | 老人状态使用魔法数字（1=在院，2=请假中） | `LeaveServiceImpl.java:106,147` | 可读性差 | 抽取ElderStatus枚举 |
| 381 | assigneeId 直接 Long.valueOf 无格式校验 | `LeaveServiceImpl.java:229` | 非数字时抛异常 | 添加格式校验 |
| 382 | updateDevice 无IDOR防护 | `DeviceServiceImpl.java:74-104` | 越权操作 | 添加归属校验 |
| 383 | deleteDevice 无关联校验 | `DeviceServiceImpl.java:153-162` | 数据悬空 | 添加关联校验或逻辑删除 |
| 384 | queryDeviceDetail 无IDOR防护 | `DeviceServiceImpl.java:135-151` | 越权查看 | 添加归属校验 |
| 385 | deleteAlertRule 无关联校验 | `AlertRuleServiceImpl.java:34-37` | 告警丢失 | 添加关联校验或逻辑删除 |
| 386 | enableOrDisable 无状态校验 | `AlertRuleServiceImpl.java:70-72` | 无效更新 | 添加状态校验 |
| 387 | delete 无关联校验 | `MealPackageServiceImpl.java:50-52` | 数据不一致 | 添加关联校验或逻辑删除 |
| 388 | 护理项目计划所有操作无IDOR防护 | `NursingProjectPlanServiceImpl.java:27-54` | 越权操作 | 添加归属校验 |
| 389 | addList 批量操作无事务 | `NursingProjectPlanServiceImpl.java:51-54` | 数据不一致 | 添加@Transactional |
| 390 | uploadRefundVoucher 无事务保护 | `RetreatBillServiceImpl.java:33-50` | 数据不一致 | 添加@Transactional |
| 391 | getRetreatBill 无IDOR防护 | `RetreatBillServiceImpl.java:58-61` | 越权查看 | 添加归属校验 |

### 安全专项发现（OWASP Top 10）

| # | 问题 | 文件 | 风险 | 建议 |
|---|---|---|---|---|
| 🔒1 | IDOR 越权（10 个 Service 无归属校验） | Visit/Bed/Floor/AlertRule/AiKnowledge/Contract/Device/Dish/DiningOrder/MealPackage ServiceImpl | 越权删除/查看/修改他人数据 | 添加归属校验（参考 OrderServiceImpl.assertOwnedByCurrentMember） |
| 🔒2 | 配置文件明文密钥 | `application.yml:30-107` | 数据库/OSS/Redis/微信密钥泄露 | 环境变量注入（`${MYSQL_PASSWORD:}` 模式） |
| 🔒3 | 响应体敏感数据未脱敏 | ChoiceElderVo/MemberVo/ElderVo | 手机号/身份证泄露 | 添加 `@JsonSerialize` 脱敏序列化器 |
| 🔒4 | Swagger 生产环境暴露 | `application.yml:64` | API 文档泄露、在线测试接口 | Profile 区分或生产关闭 |
| 🔒5 | fastjson 1.2.83 CVE | JwtAuthorizationManager 等 15 个文件 | 反序列化远程代码执行 | 升级至 1.2.83_noneautotype 或替换 Jackson |

### 发现 Bug（2 项）

| # | 问题 | 文件 | 影响 | 建议 |
|---|---|---|---|---|
| 🐛1 | `setToken` mutation 重复定义 | `store/modules/user.js:42-48` | token 未正确保存，影响登录态 | 第二个改为 `setNickName` |
| 🐛2 | uniapp `setToken` mutation 重复定义 | `project-zhyl-xcx-uniapp-java/store/modules/user.js:42-48` | token 被昵称覆盖，登录态丢失 | 第二个改为 `setNickName` |

### 架构级建议（4 项）

| # | 建议 | 文件 | 说明 |
|---|---|---|---|
| ⚠️1 | BillServiceImpl 777行（已拆分退住清算），建议继续拆分 | `BillServiceImpl.java` | 拆分为 6 个 Service（Query/Create/Payment/Refund/Prepaid/Retreat），每个 <300行 |
| ⚠️2 | RetreatServiceImpl 997行，建议拆分 | `RetreatServiceImpl.java` | 拆分为查询/审批/清算 3个 Service |
| ⚠️3 | prepaidAmountToArrearage 方法过长（>100行） | `BillServiceImpl.java` | 拆分为余额查询/欠费计算/抵扣执行 3个子方法 |
| ⚠️4 | retreatSettlement 方法过长（>150行） | `BillServiceImpl.java` | 拆分为费用计算/退款计算/账单更新 3个子方法 |

### 架构级观察（非缺陷，6 项）

| # | 观察 | 说明 |
|---|---|---|
| 1 | 无 `@PreAuthorize` 注解 | 采用编程式安全（DataScopeAuthHelper + ElderOwnershipGuard），功能等效但分散 |
| 2 | DataScope `${}` 注入风险低 | 服务端枚举控制，非用户输入，已做 `<if>` 包裹 |
| 3 | 无导出导入功能 | 需根据业务优先级后续实现 |
| 4 | 无限流机制 | 需引入 Redis + Lua 或 Sentinel |
| 5 | 无 CORS 显式配置 | 需确认 Nginx 或增加 CorsFilter |
| 6 | 通知系统最小化 | 仅 TradeJob 有通知调用 |
| 7 | 无密钥管理服务 | 建议引入 KMS/Vault |
| 8 | 无配置中心 | 当前使用本地 YAML，后期可引入 Nacos/Apollo |
| 9 | 无性能基准测试 | 建议引入 JMeter/Gatling |
| 10 | 无 APM 监控 | 建议引入 SkyWalking/Pinpoint |
| 11 | 无 JaCoCo 覆盖率配置 | 建议添加覆盖率报告 |
| 12 | 无 H2 内存数据库配置 | Mapper 层测试需要 |
| 13 | 无 Spring Boot Actuator | 缺少标准化健康检查与指标端点 |
| 14 | 无 ELK 日志收集 | 日志分散在本地，无法集中检索 |
| 15 | 无前端错误监控 | 建议引入 Sentry/ARMS |
| 16 | 无告警通知渠道 | 无邮件/短信/钉钉/企业微信告警 |

---

## 三、已修复验证（15 项）

以下问题已在 `457a4244`（全项目审查修复批）及后续修复中完成，代码可验证：

| # | 修复项 | 文件 |
|---|---|---|
| 1 | 退款幂等校验（`findRefundRecordByProductOrderNoAndSending`） | RefundRecordServiceImpl |
| 2 | 订单 IDOR 防护（`assertOwnedByCurrentMember`） | OrderServiceImpl |
| 3 | 护理任务状态机校验（cancelTask/rescheduleTask/executeTask） | NursingTaskServiceImpl |
| 4 | MiddleChart 图表内存泄漏（`monitorChart?.dispose()`） | MiddleChart.vue |
| 5 | 管理端权限闭环（`permission.ts` 去除 `roles=['all']`） | permission.ts |
| 6 | PageHelper 分页泄漏（`startPage` 移到查询前） | BillServiceImpl |
| 7 | 账单取消状态校验（仅 UN_PAY 可取消） | BillServiceImpl |
| 8 | 退住清算负数截断保护（`refundAmount` / `subtract` 负数归零） | BillServiceImpl |
| 9 | 退款请求号稳定派生（交易单号+退款金额） | WechatCommonPayHandler |
| 10 | 退款金额校验（不超过可退余额，部分退款支持） | WechatCommonPayHandler |
| 11 | 退款累计退款金额回写 | WechatCommonPayHandler |
| 12 | 支付金额核对（微信返回实付金额 vs 本地交易单金额） | WechatCommonPayHandler |
| 13 | 退款回调幂等处理（仅处理 PAY 态账单） | BillServiceImpl |
| 14 | 退款预交款回滚 | BillServiceImpl |
| 15 | 充值原子增量提交（delta = 最终余额 - 快照余额） | BillServiceImpl |

---

## 四、各模块审查结论

### 4.1 后端核心业务逻辑

| 模块 | 评级 | 关键发现 |
|---|---|---|
| **账单服务** (BillServiceImpl) | ⭐⭐⭐⭐ | 退住清算已拆分（777行），充值前快照+原子增量提交优秀，退款回调幂等完善，**建议继续拆分** |
| **订单服务** (OrderServiceImpl) | ⭐⭐⭐⭐ | IDOR 防护完整，取消订单事务边界待补 |
| **护理任务** (NursingTaskServiceImpl) | ⭐⭐⭐⭐⭐ | 状态机完整，魔法值已抽取常量 |
| **余额服务** (BalanceServiceImpl) | ⭐⭐⭐⭐⭐ | 并发安全（DuplicateKeyException 兜底），更新用 Selective 避免覆盖 |
| **老人服务** (ElderServiceImpl) | ⭐⭐⭐ | 插入逻辑可疑（同名时修改姓名），建议改为身份证号唯一校验 |
| **合同服务** (ContractServiceImpl) | ⭐⭐⭐⭐ | 混合使用 BeanUtils/BeanUtil，事务完整 |
| **入住服务** (CheckInServiceImpl) | ⭐⭐⭐⭐ | 混合 fastjson/hutool-json，防空处理完善 |
| **会员绑定** (MemberElderServiceImpl) | ⭐⭐⭐⭐⭐ | 显式判重 + 唯一索引兜底，IDOR 防护完整 |
| **设备数据** (DeviceDataServiceImpl) | ⭐⭐⭐⭐ | 使用 fastjson，status 硬编码"3"应改为常量，无IDOR防护 |
| **微信服务** (WechatServiceImpl) | ⭐⭐⭐⭐⭐ | 配置外置，日志脱敏（不打印 token） |
| **交易服务** (TradingServiceImpl) | ⭐⭐⭐⭐⭐ | 简洁清晰，count 上限保护 |
| **退款服务** (RefundRecordServiceImpl) | ⭐⭐⭐⭐⭐ | 幂等校验已修复 |
| **退住服务** (RetreatServiceImpl) | ⭐⭐⭐⭐ | 7步审批流程完整，状态机完善，操作记录详细，**997行建议拆分** |
| **AI 服务** (AiChatServiceImpl) | ⭐⭐⭐⭐⭐ | 可配置 provider，优雅降级，RAG 实现 |
| **视频设备** (VideoDeviceServiceImpl) | ⭐⭐⭐⭐⭐ | IDOR 防护，默认值处理 |
| **菜品服务** (DishServiceImpl) | ⭐⭐⭐⭐⭐ | IDOR 防护，标准 CRUD |
| **预约服务** (ReservationServiceImpl) | ⭐⭐⭐⭐ | IDOR 防护完善（cancel/delete/findById），归属校验清晰，但更新无防护 |
| **来访服务** (VisitServiceImpl) | ⭐⭐ | 所有操作均无 IDOR 防护，异常处理捕获所有Exception |
| **菜品服务** (DishServiceImpl) | ⭐⭐⭐⭐ | 更新已添加 IDOR 防护，但删除无关联校验 |
| **套餐服务** (MealPackageServiceImpl) | ⭐⭐⭐⭐ | 更新已添加 IDOR 防护，但删除无关联校验、dish_ids 违反 1NF |
| **点餐服务** (DiningOrderServiceImpl) | ⭐⭐⭐⭐⭐ | 单价后端回填、金额后端计算，防止前端篡改，但无IDOR防护 |
| **请假服务** (LeaveServiceImpl) | ⭐⭐⭐⭐ | createLeave事务完整、换老人状态恢复完善，但5个事务方法未指定rollbackFor、NPE风险 |
| **设备服务** (DeviceServiceImpl) | ⭐⭐⭐⭐ | 注册失败回滚阿里云设备，但update/delete/detail无IDOR防护 |
| **告警规则服务** (AlertRuleServiceImpl) | ⭐⭐⭐⭐ | update已修复IDOR，但delete/read无关联校验、enableOrDisable无状态校验 |
| **设备数据服务** (DeviceDataServiceImpl) | ⭐⭐⭐ | createDeviceData null防御/updateDeviceData处理人回填优秀，但使用fastjson（安全漏洞）、所有方法无IDOR防护、返回null未处理 |
| **护理任务服务** (NursingTaskServiceImpl) | ⭐⭐⭐⭐ | 状态机完整（cancel/reschedule/execute均校验）、createMonthTask多重防空+时间计算修正优秀，但3个Mapper未注入（运行时NPE）、所有方法无IDOR防护 |
| **订单服务** (OrderServiceImpl) | ⭐⭐⭐⭐ | IDOR防护完整（elderOwnershipGuard+assertOwnedByCurrentMember）、订单状态机清晰、payOrder/refundOrder幂等保护优秀，但createOrder事务未指定rollbackFor、cancelOrder无事务、searchOrders分页类型不安全 |
| **护理项目计划** (NursingProjectPlanServiceImpl) | ⭐⭐⭐ | 所有操作无IDOR防护，addList批量操作无事务 |
| **护理等级/项目/计划服务** (NursingLevel/NursingProject/NursingPlan) | ⭐⭐⭐ | 护理计划事务保护/update字段补全/评估定级联动优秀，但事务未指定rollbackFor、所有方法无IDOR防护、findByName全表扫描、依赖注入重复 |
| **退住账单** (RetreatBillServiceImpl) | ⭐⭐⭐ | 无事务保护、无IDOR防护 |

### 4.2 前端页面设计

| 页面 | 评级 | 关键发现 |
|---|---|---|
| **权限控制** (permission.ts) | ⭐⭐⭐⭐ | 动态路由过滤，但无路由级权限校验 |
| **路由守卫** (permission.ts) | ⭐⭐⭐⭐ | beforeEach + afterEach，initRoutes 重复调用 |
| **响应式设计** | ⭐⭐ | 仅桌面端适配，无移动端/平板支持 |
| **用户体验** | ⭐⭐⭐⭐ | NProgress + MessagePlugin，但文案不一致 |
| **国际化** | ⭐ | 无 i18n 支持 |
| **无障碍** | ⭐ | 无 a11y 支持 |
| **TDesign 使用** | ⭐⭐⭐⭐⭐ | 1990 处规范使用 |
| **主题系统** | ⭐⭐⭐ | 变量完整但仅一套主题 |
| **Store 设计** | ⭐⭐⭐ | 分层清晰但 any 泛滥 |
| **组件复用** | ⭐⭐⭐ | 自定义组件良好，基础组件重复 |
| **类型安全** | ⭐⭐ | 668 处 any（已降至 668，需继续治理） |
| **性能优化** | ⭐⭐ | 无懒加载、无代码分割 |
| **智能床** (smartBed) | ⭐⭐⭐ | WebSocket 未关闭（P1） |
| **AI 助手** (ai/assistant) | ⭐⭐⭐⭐ | UI 显示 mock 标识 |
| **Dashboard** (dashboard) | ⭐⭐⭐ | 全部假数据（P2） |
| **视频监控** (video) | ⭐⭐⭐⭐⭐ | 结构完整，搜索+表格+弹窗 |
| **设备报警** (intelligence/facility) | ⭐⭐⭐⭐⭐ | 组件复用良好 |
| **护理任务** (serve/task) | ⭐⭐⭐⭐ | 错误处理模式不一致 |
| **入住申请** (enterQuit/enter) | ⭐⭐⭐⭐ | URL 参数未编码 |
| **退住申请** (enterQuit/quit) | ⭐⭐⭐⭐ | 标准列表页，handleClear 清空逻辑不一致 |
| **来访登记** (appointment/comeVisit) | ⭐⭐⭐⭐ | 手机号未脱敏、loading 失效 |
| **预约登记** (appointment/subscribe) | ⭐⭐⭐⭐ | URL 参数未编码 |
| **护理等级** (serve/plan/grade) | ⭐⭐⭐ | 标准列表页模式、多弹窗分离，但 dataLoading 失效、无错误处理、statusList 可能 undefined |
| **设备报警** (intelligence/facility) | ⭐⭐⭐ | 标准列表页、Tab 状态筛选，但 dataLoading 未绑定模板、handleSub 失败无提示 |
| **设备管理** (intelligence/equipment) | ⭐⭐⭐⭐ | 产品筛选、接入类别切换、楼层房间床位级联、表单校验完整，但 setTime 定时器逻辑错误、多个操作失败无提示 |
| **护理任务** (serve/task) | ⭐⭐⭐⭐ | 组件化拆分、条件渲染、dataLoading初始化正确、多弹窗分离，但 dialogDeleteVisible 无对应模板、handleForbiddenSub 失败无提示 |
| **用户权限** (permission/user) | ⭐⭐⭐⭐ | 左树右表布局、多弹窗分离、表单校验完整、禁用当前用户自动登出，但多个方法无错误处理、sex 默认值绑定错误 |
| **余额查询** (financing/balance) | ⭐⭐⭐⭐⭐ | 标准列表页 |
| **账单管理** (financing/bill) | ⭐⭐⭐⭐⭐ | Tab + 多弹窗（生成/支付/取消） |
| **用户权限** (permission/user) | ⭐⭐⭐⭐⭐ | 左树右表布局，功能完整 |
| **订单管理** (order/order) | ⭐⭐⭐⭐ | URL 参数未编码 + 错误处理缺失 |
| **预约登记** (appointment/subscribe) | ⭐⭐⭐⭐ | URL 参数未编码 |
| **待办事项** (synergy/backlog) | ⭐⭐⭐⭐⭐ | Tab + 列表 |
| **uniapp 登录** (login) | ⭐⭐⭐⭐ | wx.login 应改为 uni.login |
| **uniapp 请求** (request.js) | ⭐⭐⭐⭐⭐ | 401/500 处理已修复 |
| **uniapp 配置** (env.js) | ⭐⭐⭐⭐⭐ | 动态 setBaseUrl 已修复 |

---

## 五、新增模块质量评估

| 模块 | 代码质量 | 安全性 | 测试 | 备注 |
|---|---|---|---|---|
| AI 智能助手 | ⭐⭐⭐⭐⭐ | ⭐⭐⭐⭐⭐ | ⭐⭐⭐ | 可配置 provider、优雅降级、简化版 RAG |
| 视频监控 | ⭐⭐⭐⭐⭐ | ⭐⭐⭐⭐⭐ | ⭐⭐⭐ | IDOR 防护、默认值处理 |
| 餐饮管理 | ⭐⭐⭐⭐⭐ | ⭐⭐⭐⭐⭐ | ⭐⭐⭐ | IDOR 防护、标准 CRUD |

---

## 六、关键命令备忘

```bash
# 全量编译
export JAVA_HOME="/d/Program Files/Java/jdk-17.0.19"
mvn -o -s "D:/devops/apache-maven-3.9.1/conf/settings.xml" \
  -pl zzyl-common,zzyl-framework,zzyl-security,zzyl-pay,zzyl-service,zzyl-web \
  clean install -DskipTests

# 单测（纯逻辑）
mvn -o -s "D:/devops/apache-maven-3.9.1/conf/settings.xml" \
  -pl zzyl-common,zzyl-service test -DskipTests=false

# 前端类型检查
cd zzyl-ui/project-zhyl-admin-vue3-java && npx vue-tsc --noEmit
```

---

## 七、建议优先级排序

### 立即处理（部署前必须）
1. **JWT 密钥验证**：运行 `JwtUtilTest`，确认密钥长度 ≥ 32 字节
2. **smartBed WebSocket 修复**：避免生产环境连接泄漏
3. **MonitorController 认证加固**：防止服务器信息泄露
4. **GlobalExceptionHandler 堆栈泄露修复**：防止内部实现泄露
5. **异常状态码一致性修复**：FileNotFoundException/DuplicateKeyException（🆕 第36轮）
6. **SQL 日志生产环境关闭**：防止性能下降和敏感数据泄露

### 短期（1-2 周）
1. request 重试逻辑修复
2. 取消订单事务边界修复
3. AI 助手 UI mock 标识清理
4. uniapp `wx.login` → `uni.login`
5. 老人插入逻辑审查（身份证号唯一性）
6. **前端 URL 参数编码修复**（20+ 处，防止参数注入）
7. **错误处理模式统一**（try/catch + 兜底文案）
8. **MonitorController redisTemplate.keys() → SCAN**（生产性能）
9. **CheckInController 补 @Valid`**（核心入口校验）
10. **HTTP 状态码一致性修复**（FileNotFound/DuplicateKey/BaseException）（🆕 第36轮）
11. **统一异常体系**（废弃 ProjectException，统一 BaseException）（🆕 第36轮）
12. **GlobalExceptionHandler 统一返回 ResponseResult**（🆕 第36轮）
13. **删除日志对象重复定义**（@Slf4j + 手动）（🆕 第36轮）
14. **引入 Spring Boot Actuator**（标准化健康检查）
15. **定时任务失败告警**
16. **WebSocket 心跳与连接数限制**
17. **设备数据消费幂等去重**
18. **告警规则缓存**
19. **Druid 监控配置**

### 中期（1-2 月）
1. Dashboard 假数据治理（后端聚合接口）
2. 后端重复代码抽取（getRecoreVo / defaultStatus / convertToVO）
3. Service 层单元测试补充
4. 密钥外置（环境变量注入）
5. fastjson 升级/替换评估
6. **前端组件重复治理**（TableList/SearchFormBox）
7. **前端测试脚本补充**（Vitest）
8. **WebSocketServer 异步广播 + 超时控制**
9. **permission.ts 死代码清理**
10. **前端 composables 抽取**（useTableList 等）
11. **RoomServiceImpl Redis N+1 查询优化**（Pipeline 批量查询）
12. **老人状态魔法数字治理**（抽取 ElderStatus 枚举）
13. **请假时间冲突检测**（业务规则完整性）
14. **事务注解统一**（rollbackFor = Exception.class）
15. **cancelOrder 补偿机制**（外部调用失败补偿）
16. **OssStorageServiceImpl setBucketAcl 优化**（启动时设置一次）
17. **BigDecimal 弃用 API 替换**（RoundingMode.HALF_UP）
18. **new BigDecimal(0) 替换为 BigDecimal.ZERO**
19. **枚举设计风格统一**（code 字段 + LOOKUP map）
20. **前端 API 参数编码修复**（orderCancel/checkin/appointment 等）
21. **定时任务框架统一**（@Scheduled → @XxlJob）
22. **前端组件重复治理**（SearchFormBox/TableList/DialogFrom）
23. **错误处理模式统一**（try/catch + 兜底文案）
24. **try/finally 添加 catch 块**（错误提示）
25. **表单校验补充**（必填项校验）
26. **dish_ids 关联表拆分**（违反 1NF）
27. **elder_name 冗余清理**（关联查询）
28. **设备数据 Hash TTL**（内存管理）
29. **前端字典结构统一**（id/value vs label/value）
30. **SQL 日志生产环境关闭**（性能 + 安全）
31. **BillServiceImpl 拆分**（1202行 → 6个 Service）
32. **RetreatServiceImpl 拆分**（997行 → 3个 Service）
33. **BillAmountCalc 完善**（抽取所有金额计算逻辑）
34. **ELK 日志收集**
35. **Prometheus + Grafana 监控**
36. **日志脱敏**
37. **异步日志**
38. **前端 WebSocket 重连机制**
39. **设备数据批量插入**
40. **建立错误码规范**（按模块划分错误码段）（🆕 第36轮）
41. **异常消息国际化**（使用 MessageSource）（🆕 第36轮）
42. **废弃 AjaxResultBuild**（统一使用 ResponseResult）（🆕 第36轮）

### 长期
1. Controller 层接口测试
2. `@PreAuthorize` 声明式安全纵深防御
3. BigDecimal 精度统一（`RoundingMode.HALF_UP`）
4. BillServiceImpl.prepaidAmountToArrearage 大方法重构
5. **switchBar 组件合并**
6. **前端依赖升级**（TDesign/TypeScript/Vite）
7. **导出导入功能实现**
8. **限流机制引入**
9. **CORS 显式配置**
10. **统一日志风格**（全部使用 SLF4J 参数化）
11. **统一异常处理**（考虑全局异常枚举）
12. **SkyWalking 链路追踪**
13. **Sentry 前端监控**
14. **Alertmanager 告警通知**

---

## 八、审查产出文档

| 文档 | 内容 | 提交 |
|---|---|---|
| `docs/archive/review-2026-08/REVIEW_ROUND1.md` | 第一轮（业务逻辑 + 页面设计 + 数据流 + 安全配置） | `adb46fc0` |
| `docs/archive/review-2026-08/REVIEW_ROUND2.md` | 第二轮（前端验证 + 重复代码 + 安全配置） | `b5eff94f` |
| `docs/archive/review-2026-08/REVIEW_ROUND3.md` | 第三轮（安全机制 + 支付模块 + Dashboard 假数据） | `9d5f9bff` |
| `docs/archive/review-2026-08/REVIEW_ROUND4.md` | 第四轮（新增模块 + SQL 注入 + 测试覆盖 + 控制器规范） | `0fd7088b` |
| `docs/archive/review-2026-08/REVIEW_ROUND5.md` | 第五轮（老人/余额/会员/设备/微信 + fastjson 审计） | `7712dbbd` |
| `docs/archive/review-2026-08/REVIEW_ROUND6.md` | 第六轮（预约/协同/订单/服务计划 + 后端剩余服务） | 待提交 |
| `docs/archive/review-2026-08/REVIEW_ROUND7.md` | 第七轮（组件复用 + API一致性 + URL注入 + 错误处理 + 构建配置） | 待提交 |
| `docs/archive/review-2026-08/REVIEW_ROUND8.md` | 第八轮（Controller规范 + 路由守卫 + WebSocket/定时任务 + 监控面板） | 待提交 |
| `docs/archive/review-2026-08/REVIEW_ROUND9.md` | 第九轮（全局异常处理 + 数据库设计 + 缓存策略 + Pinia Store） | 待提交 |
| `docs/archive/review-2026-08/REVIEW_ROUND10.md` | 第十轮（uniapp小程序端 + DataScope数据权限 + 文件上传安全 + N+1查询 + 日志脱敏） | 待提交 |
| `docs/archive/review-2026-08/REVIEW_ROUND11.md` | 第十一轮（核心业务流程完整性 + 状态机一致性 + 业务规则校验 + 余额与押金管理） | 待提交 |
| `docs/archive/review-2026-08/REVIEW_ROUND12.md` | 第十二轮（支付模块深度 + 事务边界 + 存储抽象层 + 枚举标准化 + 前端路由与API规范） | 待提交 |
| `docs/archive/review-2026-08/REVIEW_ROUND13.md` | 第十三轮（定时任务完整性 + 前端组件设计模式 + 错误处理一致性 + AI助手实现 + 表单校验规范） | 待提交 |
| `docs/archive/review-2026-08/REVIEW_ROUND14.md` | 第十四轮（数据库设计与索引优化 + API文档规范 + 配置管理策略 + 缓存失效模式 + 前端数据字典） | 待提交 |
| `docs/archive/review-2026-08/REVIEW_ROUND15.md` | 第十五轮（C端客户门户 + WebSocket实现 + 请求拦截器 + MyBatis-Plus迁移 + 日志配置） | 待提交 |
| `docs/archive/review-2026-08/REVIEW_ROUND16.md` | 第十六轮（前端内存泄漏 + 声明式安全缺失 + 功能完整性审计 + 事务边界复查 + BaseController设计） | 待提交 |
| `docs/archive/review-2026-08/REVIEW_ROUND17.md` | 第十七轮（uniapp小程序端深度 + Vuex Store设计 + 请求拦截器 + 健康数据模块 + 工具函数规范） | 待提交 |
| `docs/archive/review-2026-08/REVIEW_ROUND18.md` | 第十八轮（Activiti工作流引擎 + 护理任务模块 + 设备数据消费 + IoT集成） | 待提交 |
| `docs/archive/review-2026-08/REVIEW_ROUND19.md` | 第十九轮（代码复杂度与可维护性分析 + 退住流程深度 + 账单服务重构建议） | 待提交 |
| `docs/archive/review-2026-08/REVIEW_ROUND20.md` | 第二十轮（配置中心与密钥治理 + 部署安全 + 前端构建优化 + 数据库连接池 + 日志配置） | 待提交 |
| `docs/archive/review-2026-08/REVIEW_ROUND21.md` | 第二十一轮（性能优化与查询效率 + SQL索引分析 + N+1查询 + 缓存策略 + 前端懒加载） | 待提交 |
| `docs/archive/review-2026-08/REVIEW_ROUND22.md` | 第二十二轮（测试覆盖率与质量保障 + 单元测试 + 集成测试 + Mock策略 + 测试最佳实践） | 待提交 |
| `docs/archive/review-2026-08/REVIEW_ROUND23.md` | 第二十三轮（监控告警与可观测性体系 + 日志治理 + 定时任务监控 + WebSocket健康 + 前端错误处理） | 待提交 |
| `docs/archive/review-2026-08/REVIEW_ROUND24.md` | 第二十四轮（接口幂等性与分布式事务 + 支付安全 + 并发控制 + 消息消费幂等 + 状态机一致性） | 待提交 |
| `docs/archive/review-2026-08/REVIEW_ROUND25.md` | 第二十五轮（安全渗透测试 OWASP Top 10 + 注入攻击 + 认证失效 + 访问控制 + 敏感数据泄露 + 文件上传安全 + API 安全） | 待提交 |
| `docs/archive/review-2026-08/REVIEW_ROUND26.md` | 第二十六轮（缓存一致性与防护策略 + 缓存穿透击穿雪崩 + Redis 使用规范 + N+1 查询优化 + 本地缓存与分布式缓存一致性） | 待提交 |
| `docs/archive/review-2026-08/REVIEW_ROUND27.md` | 第二十七轮（数据字典与枚举治理 + 前后端枚举一致性 + 魔法数字审计 + 数据字典管理） | 待提交 |
| `docs/archive/review-2026-08/REVIEW_ROUND28.md` | 第二十八轮（API文档规范与Swagger注解完整性 + 前端表单验证规范 + 前后端校验一致性） | 待提交 |
| `docs/archive/review-2026-08/REVIEW_ROUND29.md` | 第二十九轮（前端路由守卫与权限控制 + 用户体验与交互设计 + 响应式适配 + 国际化支持） | 待提交 |
| `docs/archive/review-2026-08/REVIEW_ROUND30.md` | 第三十轮（前端组件库一致性与设计系统 + 前端状态管理最佳实践 + 前端性能优化 + 前端类型安全） | 待提交 |
| `docs/archive/review-2026-08/REVIEW_ROUND31.md` | 第三十一轮（前端数据流与API调用模式 + 前端表单与表格设计模式 + 前端权限控制实现 + 前端错误处理机制） | 待提交 |
| `docs/archive/review-2026-08/REVIEW_ROUND32.md` | 第三十二轮（前端性能优化深度 + 前端无障碍与国际化 + uniapp小程序端深度） | 待提交 |
| `docs/archive/review-2026-08/REVIEW_ROUND33.md` | 第三十三轮（IoT设备数据模块深度审查 + WebSocket实现与健康检查 + 护理任务状态机与Activiti + 后端日志与监控审计） | 待提交 |
| `docs/archive/review-2026-08/REVIEW_ROUND34.md` | 第三十四轮（前端状态管理Pinia Store与响应式系统深度审计） | 待提交 |
| `docs/archive/review-2026-08/REVIEW_ROUND35.md` | 第三十五轮（前端路由与导航系统深度审计） | 待提交 |
| `docs/archive/review-2026-08/REVIEW_ROUND36.md` | 第三十六轮（后端异常处理与错误码体系深度审计） | 待提交 |
| `docs/archive/review-2026-08/REVIEW_ROUND37.md` | 第三十七轮（后端并发控制与事务边界深度审计） | 待提交 |
| `docs/archive/review-2026-08/REVIEW_ROUND38.md` | 第三十八轮（退款与对账机制 + 资金安全深度审计） | 待提交 |
| `docs/archive/review-2026-08/REVIEW_ROUND39.md` | 第三十九轮（前端金额精度与表单验证安全深度审计） | 待提交 |
| `docs/archive/review-2026-08/REVIEW_ROUND40.md` | 第四十轮（数据库设计与SQL查询优化深度审计） | 待提交 |
| `docs/archive/review-2026-08/REVIEW_ROUND41.md` | 第四十一轮（业务流程完整性深度审计） | 待提交 |
| `docs/archive/review-2026-08/REVIEW_ROUND42.md` | 第四十二轮（会员管理与预交款充值系统深度审计） | 待提交 |
| `docs/archive/review-2026-08/REVIEW_ROUND43.md` | 第四十三轮（护理等级与房间床位管理系统深度审计） | 待提交 |
| `docs/archive/review-2026-08/REVIEW_ROUND44.md` | 第四十四轮（设备管理与IoT数据消费系统深度审计） | 待提交 |
| `docs/archive/review-2026-08/REVIEW_ROUND45.md` | 第四十五轮（预约来访与餐饮管理系统深度审计） | 待提交 |
| `docs/archive/review-2026-08/REVIEW_ROUND46.md` | 第四十六轮（视频监控与AI智能助手系统深度审计） | 待提交 |
| `docs/archive/review-2026-08/REVIEW_ROUND47.md` | 第四十七轮（系统管理与安全配置深度审计） | 待提交 |
| `docs/archive/review-2026-08/REVIEW_ROUND48.md` | 第四十八轮（账单服务深度审计-资金安全核心） | 待提交 |
| `docs/archive/review-2026-08/REVIEW_ROUND49.md` | 第四十九轮（入住与退住流程深度审计-业务流程核心） | 待提交 |
| `docs/archive/review-2026-08/REVIEW_ROUND50.md` | 第五十轮（护理服务模块深度审计-护理任务/等级/项目/计划） | 待提交 |
| `docs/archive/review-2026-08/REVIEW_ROUND51.md` | 第五十一轮（前端组件库一致性与设计系统+权限控制+错误处理） | 待提交 |
| `docs/archive/review-2026-08/REVIEW_ROUND52.md` | 第五十二轮（前端性能优化深度审查+WebSocket健康检查+深拷贝优化） | 待提交 |
| `docs/archive/review-2026-08/REVIEW_ROUND55.md` | 第五十五轮（设备管理与IoT数据消费系统+预约来访与餐饮管理系统深度审计） | 待提交 |
| `docs/archive/review-2026-08/REVIEW_ROUND65.md` | 第六十五轮（护理等级服务+护理项目服务+护理计划服务+护理项目计划服务+前端护理等级页面深度审计） | 待提交 |
| `docs/archive/review-2026-08/REVIEW_ROUND67.md` | 第六十七轮（护理任务服务+订单服务+前端护理任务详情页+前端用户权限页面深度审计） | 待提交 |
| `docs/archive/review-2026-08/REVIEW_ROUND66.md` | 第六十六轮（告警规则服务+设备数据服务+前端设备设施与设备管理页面深度审计） | 待提交 |
| `docs/archive/review-2026-08/REVIEW_ROUND64.md` | 第六十四轮（房间服务+设备服务+来访服务+预约服务+前端预约来访页面深度审计） | 待提交 |
| `docs/archive/review-2026-08/REVIEW_ROUND63.md` | 第六十三轮（入住配置服务+床位服务+楼层服务+前端入住申请与退住申请页面深度审计） | 待提交 |
| `docs/archive/review-2026-08/REVIEW_ROUND62.md` | 第六十二轮（余额服务+老人服务资金安全核心+前端余额查询与房间类型管理页面深度审计） | 待提交 |
| `docs/archive/review-2026-08/REVIEW_ROUND61.md` | 第六十一轮（退住结算服务资金安全核心+前端护理计划与护理项目页面深度审计） | 待提交 |
| `docs/archive/review-2026-08/REVIEW_ROUND60.md` | 第六十轮（AI智能助手+微信服务+看板统计+知识库服务+前端AI助手/看板/护理任务详情页面深度审计） | 待提交 |
| `docs/archive/review-2026-08/REVIEW_ROUND59.md` | 第五十九轮（订单服务+护理任务服务+前端订单与护理任务页面深度审计） | 待提交 |
| `docs/archive/review-2026-08/REVIEW_ROUND58.md` | 第五十八轮（入住退住流程核心服务+合同/护理等级/护理计划/护理项目服务+前端客户与合同页面深度审计） | 待提交 |
| `docs/archive/review-2026-08/REVIEW_ROUND57.md` | 第五十七轮（Activiti工作流与审批模块+房间类型管理深度审计） | 待提交 |
| `docs/archive/review-2026-08/REVIEW_ROUND56.md` | 第五十六轮（请假流程与退住账单系统+IoT设备与告警规则系统+护理项目计划系统深度审计） | 待提交 |
| `docs/REVIEW_SUMMARY.md` | 本文档（汇总，已更新至第67轮） | 待提交 |

---

## 九、审查总结

### 整体评价

| 维度 | 评分 | 说明 |
|---|---|---|
| **代码规范** | ⭐⭐⭐⭐⭐ | 命名清晰、注释完整、结构统一 |
| **安全性** | ⭐⭐⭐ | IDOR 10 个 Service 无防护、Swagger 生产暴露、明文密钥、敏感数据未脱敏 |
| **数据一致性** | ⭐⭐⭐⭐ | 事务边界基本完整，少数待补 |
| **并发控制** | ⭐⭐⭐⭐ | 分布式锁/CAS/原子操作/唯一索引四层防护，但锁粒度不一致、超时可能不足 |
| **事务管理** | ⭐⭐⭐ | 部分未指定 rollbackFor，隔离级别/传播行为未配置 |
| **测试覆盖** | ⭐⭐⭐ | 工具类有测试，Service/Controller 缺失 |
| **前端质量** | ⭐⭐⭐ | TDesign 规范使用，组件复用良好，Axios 封装完善，路由懒加载 100%，但 switchBar/Dialog/SearchForm/TableList 大量重复（15+ 份）、3 种错误处理模式并存、try/finally 无 catch 错误被吞、消息提示文案 9 种风格、v-has-role 仅一处使用、图片无懒加载、无骨架屏、WebSocket 无心跳/重连、12+ 处仍使用 JSON 深拷贝 |
| **API 架构** | ⭐⭐⭐⭐ | Axios 封装清晰、拦截器完善、重试与取消机制齐备，但 URL 参数编码、PUT/PATCH 响应、并发标志分散待修 |
| **uniapp 架构** | ⭐⭐⭐ | 子包配置合理、请求拦截器完善，但 Store 设计有 Bug、工具函数冗余、健康数据部分假数据 |
| **前端状态管理** | ⭐⭐⭐⭐ | Pinia Store 模块划分清晰、持久化策略完善、生命周期清理完整，但 user Store 过大、13 处深拷贝待修复、无全局错误边界 |
| **前端路由导航** | ⭐⭐⭐⭐ | 路由懒加载 100%、动态路由过滤完善、多级菜单设计合理，但 404 配置不完整、initRoutes 调用频率过高、无滚动位置恢复 |
| **架构设计** | ⭐⭐⭐⭐ | 分层清晰，模块职责明确，部分 Service 过大 |
| **可维护性** | ⭐⭐⭐⭐ | 注释质量优秀，修改点标记清晰，空值防御完善 |
| **配置管理** | ⭐⭐⭐⭐⭐ | 环境变量化完善，Properties 类规范 |
| **部署安全** | ⭐⭐⭐ | 需加固 Docker/Nginx，补充连接池配置 |
| **性能优化** | ⭐⭐⭐ | N+1 查询待优化，索引待补充，缓存策略待完善，21处LIKE全表扫描，深度分页待优化 |
| **测试覆盖** | ⭐⭐ | 工具类覆盖高，Service/Controller/Mapper 缺失 |
| **监控告警** | ⭐⭐ | 有自定义 MonitorController，但无 Actuator/Prometheus/ELK/告警 |
| **IoT/设备数据** | ⭐⭐⭐⭐ | AMQP 消费链路完善（多连接、手动确认、告警过滤），但无幂等性保障、WebSocket 无心跳、日志无脱敏 |
| **幂等性** | ⭐⭐⭐⭐ | 支付/退款/退住审批幂等优秀，护理任务/设备数据消费待完善 |
| **分布式事务** | ⭐⭐⭐ | 关键路径有事务保护，取消订单/退款需补偿机制，退住清算无事务保护 |
| **安全性** | ⭐⭐⭐ | IDOR 10 个 Service 无防护、Swagger 生产暴露、明文密钥、敏感数据未脱敏、2处${}数据权限注入风险 |
| **文件上传** | ⭐⭐⭐⭐⭐ | 白名单+内容校验+UUID重命名+大小限制，优秀 |
| **缓存策略** | ⭐⭐⭐ | 设备数据无 TTL、N+1 查询、无穿透/击穿/雪崩防护 |
| **数据库设计** | ⭐⭐⭐ | 缺少高频查询字段索引、无外键/CHECK约束、敏感数据明文存储、保留字未转义 |
| **业务流程** | ⭐⭐⭐⭐ | 入住/退住/请假流程完整，CAS防护，状态机校验完善，但退住清算无事务、护理任务无幂等 |
| **会员与预交款** | ⭐⭐⭐⭐ | 会员登录安全，IDOR防护完善，余额并发安全，但余额关闭无乐观锁 |
| **护理等级与房间床位** | ⭐⭐⭐ | 评估体系完整（50分制），护理任务状态机校验完善，但任务生成无幂等、床位状态无事务、房间删除无校验、护理等级findByName全量加载、护理项目/计划删除无关联校验 |
| **设备管理与IoT** | ⭐⭐⭐ | AMQP消费可靠（CLIENT_ACKNOWLEDGE），告警过滤逻辑完整，但设备更新无IDOR防护、设备数据无幂等、告警规则无缓存、DeviceDataServiceImpl无IDOR防护 |
| **预约来访与餐饮** | ⭐⭐⭐ | 预约管理IDOR防护完善，点餐单价后端回填防止篡改，但来访管理所有操作均无IDOR防护、点餐记录无IDOR防护 |
| **视频监控与AI助手** | ⭐⭐⭐⭐ | 视频监控IDOR防护完善，AI双模式架构（mock/dashscope）优雅降级，但AI接口无频率限制、存在Prompt注入风险、知识库匹配全表扫描、微信服务未配置超时 |
| **微信服务与看板** | ⭐⭐⭐⭐ | 微信服务日志脱敏完善，看板三时间窗设计合理，但微信服务未配置超时、getOpenid 返回完整 JSON 含 session_key、看板每次请求 9 次 DB 查询 |
| **退住结算** | ⭐⭐⭐⭐ | 负数退款/负净额保护完善，月摊销公式固化，欠费转应退联动，但 3 个核心方法无事务保护、无 IDOR 防护、无幂等校验 |
| **余额与老人服务** | ⭐⭐⭐⭐ | 余额 save 并发安全（DuplicateKeyException 兜底），incrementPrepaid 原子增量优秀，close 事务保护完善，但老人服务重名处理逻辑可疑、多个方法无 IDOR 防护 |
| **入住配置与床位楼层服务** | ⭐⭐⭐ | 入住配置时间校验严格、事务保护（未指定 rollbackFor）、评估定级联动优秀、合同编号生成、流程状态自动推进；但 checkIn 无 IDOR 防护、床位/楼层服务多个方法无 IDOR 防护、楼层删除无关联校验、床位状态使用魔法数字 |
| **来访预约服务** | ⭐⭐⭐⭐ | 预约服务 IDOR 防护优秀（C端/管理端双模式）、取消次数限制、老人状态校验、超时自动过期、到院创建来访联动；但来访服务全部无 IDOR 防护、预约 update/visit 无 IDOR 防护、未校验手机号格式 |
| **房间与设备服务** | ⭐⭐ | 房间入住率计算、设备数据缓存、设备注册失败回滚；但房间服务 N+1 查询性能灾难、设备服务无事务/无 IDOR 防护、设备删除顺序错误 |
| **请假与退住账单** | ⭐⭐⭐⭐ | 请假createLeave事务完整、换老人状态恢复完善，但5个事务方法未指定rollbackFor；退住账单无事务保护 |
| **IoT设备与告警** | ⭐⭐⭐ | 设备注册失败回滚完善，告警规则update已修复IDOR，但设备更新/删除/查询无IDOR防护 |
| **护理项目计划** | ⭐⭐⭐ | 所有操作无IDOR防护，批量操作无事务 |
| **系统管理与安全** | ⭐⭐⭐⭐ | 用户/角色/资源管理权限控制完善，部门归属校验完整，但部门/岗位/资源操作无事务保护、登录无频率限制 |
| **账单与余额** | ⭐⭐⭐⭐ | 充值前快照+原子增量提交优秀，退款回调幂等完善，余额并发安全（唯一索引+DuplicateKeyException兜底），但月度账单生成预交款扣减使用覆盖式save存在并发风险 |
| **护理服务** | ⭐⭐⭐⭐ | 护理任务状态机校验完善（cancelTask/rescheduleTask/executeTask），月度护理任务生成算法正确（日/周/月频次、跨年修复、当月最后一天修复），评估定级联动完整，但护理等级findByName全量加载、护理项目/计划删除无关联校验、护理任务操作无记录操作人 |
| **入住与退住** | ⭐⭐⭐⭐ | 入住/退住/请假流程完善（Activiti工作流），CAS并发控制优秀，评估自动定级联动，状态撤回/驳回守卫完善，但部分事务未指定rollbackFor |
| **请假流程** | ⭐⭐⭐⭐ | 请假createLeave事务完整、换老人状态恢复完善，但5个事务方法未指定rollbackFor、setVariables有NPE风险 |

### 关键数据

- **审查轮次**：62 轮
- **覆盖配置项**：20+ 个环境变量
- **覆盖 Properties 类**：7 个
- **覆盖 SQL 脚本**：11 个
- **覆盖 XML Mapper**：41 个
- **覆盖索引建议**：23 个（新增 11 个：高频查询字段索引）
- **覆盖测试文件**：19 个
- **覆盖 Service**：23+ 个（新增 5 个：AiChatServiceImpl/WechatServiceImpl/DashboardServiceImpl/AiKnowledgeServiceImpl/VideoDeviceServiceImpl）
- **覆盖 Controller**：38 个（含 8 个 C 端控制器）
- **覆盖前端页面**：17+ 个管理端 + 15+ 个uniapp页面
- **覆盖 uniapp 页面**：21 个（8 个主包 + 13 个子包）
- **覆盖 uniapp Store 模块**：2 个
- **覆盖 uniapp 工具函数**：16 个
- **覆盖 XML Mapper**：41 个（新增 2 处 ${} SQL注入风险点）
- **覆盖异常处理**：4 个核心类（BaseException/ProjectException/GlobalExceptionHandler/ResponseResult）+ 20+ 个使用文件
- **覆盖定时任务**：6 个
- **覆盖 Activiti 工作流**：1 个核心服务
- **覆盖 AMQP 消费**：1 个消费者（AmqpClient.java 513 行全量审计）
- **覆盖设备数据服务**：1 个服务（DeviceDataServiceImpl.java 94 行全量审计）
- **覆盖来访服务**：1 个服务（VisitServiceImpl.java 141 行全量审计）
- **覆盖预约服务**：1 个服务（ReservationServiceImpl.java 270 行全量审计）
- **覆盖菜品服务**：1 个服务（DishServiceImpl.java 65 行全量审计）
- **覆盖请假服务**：1 个服务（LeaveServiceImpl.java 507 行全量审计）
- **覆盖设备服务**：1 个服务（DeviceServiceImpl.java 163 行全量审计）
- **覆盖告警规则服务**：1 个服务（AlertRuleServiceImpl.java 73 行全量审计）
- **覆盖套餐服务**：1 个服务（MealPackageServiceImpl.java 65 行全量审计）
- **覆盖护理项目计划服务**：1 个服务（NursingProjectPlanServiceImpl.java 55 行全量审计）
- **覆盖退住账单服务**：1 个服务（RetreatBillServiceImpl.java 62 行全量审计）
- **覆盖点餐服务**：1 个服务（DiningOrderServiceImpl.java 131 行全量审计）
- **覆盖 WebSocket 服务**：1 个（WebSocketServer.java 全量审计）
- **覆盖护理任务状态机**：1 个（NursingTaskServiceImpl.java 434 行全量审计）
- **覆盖护理等级/项目/计划**：4 个（NursingLevelServiceImpl 102行/NursingProjectServiceImpl 103行/NursingPlanServiceImpl 154行/NursingProjectPlanServiceImpl 55行 全量审计）
- **覆盖设备数据清理任务**：1 个（DeviceDataClearJob.java）
- **覆盖支付 Handler**：6 个
- **覆盖退款链路**：3 个核心文件（BasicBeforePayHandler/WechatCommonPayHandler/BillServiceImpl）
- **覆盖退住清算**：1 个核心服务（RetreatSettlementServiceImpl）
- **覆盖 OWASP Top 10 安全维度**：10 个（新增）
- **覆盖 IDOR 风险服务**：13 个（10 个无防护、3 个已修复）
- **覆盖缓存使用场景**：10+ 个（新增）
- **覆盖 API 函数**：272 个（19 个文件）
- **覆盖 URL 参数编码问题**：37 处（10 个文件）
- **覆盖路由懒加载**：100%（7 个路由文件）
- **覆盖金额格式化函数**：1 个（decimalsReplenish，50+ 处使用）
- **覆盖表单验证函数**：12 个（validate.ts）
- **覆盖按钮级权限指令**：1 个（v-has-role）
- **覆盖文件上传组件**：10+ 处（t-upload）
- **覆盖 XSS 防护**：1 处（v-html + HTML 转义）
- **覆盖 LIKE 查询**：21 处（全表扫描风险）
- **覆盖批量操作**：10+ 处（foreach）
- **覆盖 JOIN 查询**：20+ 处（LEFT JOIN）
- **覆盖入住流程**：2 个核心服务（CheckInServiceImpl/CheckInConfigServiceImpl 全量审计）
- **覆盖请假流程**：1 个核心服务（LeaveServiceImpl 全量审计）
- **覆盖合同签约**：1 个核心服务（ContractServiceImpl 全量审计）
- **覆盖床位管理**：2 个核心服务（BedServiceImpl 86行/FloorServiceImpl 94行 全量审计）
- **覆盖入住配置**：1 个核心服务（CheckInConfigServiceImpl 196行 全量审计）
- **覆盖入住退住**：4 个核心服务（CheckInServiceImpl 782行/CheckInConfigServiceImpl 195行/RetreatServiceImpl ~800行/LeaveServiceImpl 506行/ContractServiceImpl 293行 全量审计）
- **覆盖护理服务**：5 个核心服务（NursingTaskServiceImpl 434行/NursingLevelServiceImpl 102行/NursingProjectServiceImpl 103行/NursingPlanServiceImpl 154行/NursingProjectPlanServiceImpl 55行 全量审计）
- **覆盖入住申请流程**：3 个核心页面（enterQuit/enter/index.vue + details.vue + quit/index.vue 全量审计）
- **覆盖来访预约管理**：2 个核心服务（VisitServiceImpl/ReservationServiceImpl 全量审计）
- **覆盖房间管理**：1 个核心服务（RoomServiceImpl 全量审计）
- **覆盖设备管理**：1 个核心服务（DeviceServiceImpl 全量审计）
- **覆盖护理等级项目计划**：4 个核心服务（NursingLevelServiceImpl/NursingProjectServiceImpl/NursingPlanServiceImpl/NursingProjectPlanServiceImpl 全量审计）
- **覆盖告警规则与设备数据**：2 个核心服务（AlertRuleServiceImpl/DeviceDataServiceImpl 全量审计）+ 2 个核心页面（intelligence/facility + intelligence/equipment 全量审计）
- **覆盖护理任务与订单**：2 个核心服务（NursingTaskServiceImpl/OrderServiceImpl 全量审计）+ 2 个核心页面（serve/task + permission/user 全量审计）
- **发现 P1 问题**：14 项（新增 1 项：来访管理所有操作均无 IDOR 防护）
- **发现 P2 问题**：678 项（新增 29 项：护理任务服务+订单服务+前端护理任务详情页+前端用户权限页面深度审计）
- **发现安全专项**：5 项（OWASP Top 10）
- **发现缓存专项**：6 项（新增）
- **发现 Bug**：2 项（新增 1 项 uniapp Store Bug）
- **架构建议**：24 项（新增：资金对账系统、风控系统、审计日志系统）
- **已修复验证**：8 项
- **产出文档**：60 份（含第67轮）

### 核心建议

1. **部署前必须**：验证 JWT 密钥、修复 smartBed WebSocket、修改 MySQL/Redis 密码、关闭 Swagger/SQL 日志、配置 HTTPS、**MonitorController 添加认证**、**GlobalExceptionHandler 关闭堆栈返回**、**异常状态码一致性修复**、**取消订单补充事务**、**IDOR 防护补全（来访管理所有操作均无 IDOR 防护🔴、预约更新无 IDOR 防护）**、**密钥外置**、**设备数据 Hash 添加 TTL**、**RoomServiceImpl N+1 修复**、**WebSocket 添加心跳与连接数限制**、**日志脱敏**、**拆分 user Store**、**useChart 图表销毁**、**删除 initCurrentRoutes 死代码**、**验证唯一索引已创建**、**增加退款锁超时时间**、**统一退款锁粒度**、**退住清算添加事务注解**、**添加高频查询字段索引**、**敏感数据加密存储**、**修复金额计算精度（使用整数分计算）**、**修复退款按钮状态（退款中/退款成功时禁用）**、**添加充值金额上限校验**
2. **短期优先**：补事务边界、清理 mock 标识、修复 wx.login、加固 Docker 权限、补充 Nginx 配置、显式配置连接池、**引入 Spring Boot Actuator**、**定时任务失败告警**、**设备数据消费幂等去重**、**护理任务唯一索引**、**响应体脱敏**、**fastjson 升级**、**频率限制启用**、**缓存穿透/击穿/雪崩防护**、**Redis 连接池配置**、**initRoutes 调用优化**、**路由权限校验补充**、**死代码清理**、**消息文案规范**、**标签页数量限制**、**主题切换媒体查询修复**、**userStore async 移除**、**事件监听泄漏清理**、**SearchForm/TableList 组件统一**、**DialogFrom/DialogForm 命名统一**、**URL 参数编码修复（37 处）**、**重试机制修复（401/403 不重试）**、**PUT/PATCH 响应修复（返回 res.data）**、**并发去重标志统一**、**按钮权限码常量化**、**API 参数类型补充**、**图片懒加载添加**、**骨架屏组件引入**、**moment 依赖移除**、**uniapp setToken Bug 修复**、**uniapp warnBlank 正则修复**、**uniapp 工具函数去重**、**优化 LIKE 查询（引入 Elasticsearch 或全文索引）**、**优化深度分页（游标分页）**、**减少 OrderMapper JOIN 数量**、**添加批量插入数量限制（500-1000条/批）**、**leave 表名加反引号**、**统一身份证验证（启用校验码验证）**、**修复 decimalsReplenish 函数（NaN检查、千分位逻辑）**、**更新手机号正则（覆盖新号段）**、**修复 v-has-role 指令（display:none 替代移除DOM）**、**验证 DataScopeAuthHelper 安全性**
3. **中期治理**：假数据、重复代码、测试覆盖、密钥外置、**ELK 日志收集**、**Prometheus + Grafana 监控**、**日志脱敏**、**异步日志**、**退款补偿任务**、**HTTP 安全头配置**、**操作日志审计**、**缓存预热机制**、**布隆过滤器**、**RedisTemplate 统一配置**、**前端骨架屏引入**、**响应式断点统一**、**国际化框架搭建**、**无障碍支持**、**TypeScript 类型覆盖率提升至 90%+**、**路由懒加载**、**图片懒加载**、**组件文档站点**、**错误边界组件引入**、**uniapp Store 重构**、**uniapp 工具函数统一**、**uniapp 健康数据对接**、**代码分割配置**、**添加外键约束**、**添加 CHECK 约束**、**敏感数据脱敏展示**、**添加数据库监控（慢查询日志、索引使用情况）**
4. **长期优化**：声明式安全、大方法重构、fastjson 替换、BillServiceImpl/RetreatServiceImpl 拆分、**SkyWalking 链路追踪**、**Sentry 前端监控**、**Alertmanager 告警通知**、**Seata 分布式事务**、**KMS 密钥管理**、**定期渗透测试**、**Redis 集群**、**缓存治理平台**、**分库分表（大数据量表）**、**读写分离**、**数据归档**

---

_审查人：Claude Opus 4.8_
_审查完成时间：2026-08-11_
_审查轮次：65 轮（已完成）_
_第六十五轮审查完成时间：2026-08-12_
_第六十四轮审查完成时间：2026-08-12_
_第六十三轮审查完成时间：2026-08-12_
_第六十二轮审查完成时间：2026-08-12_
_第六十一轮审查完成时间：2026-08-11_
_第六十轮审查完成时间：2026-08-11_
_第五十九轮审查完成时间：2026-08-11_
_第五十八轮审查完成时间：2026-08-11_
_第五十七轮审查完成时间：2026-08-11_
_第五十六轮审查完成时间：2026-08-11_
_第五十一轮审查完成时间：2026-08-11_
_第五十轮审查完成时间：2026-08-11_
_第四十九轮审查完成时间：2026-08-11_
_第四十八轮审查完成时间：2026-08-11_
_第四十七轮审查完成时间：2026-08-11_
_第四十六轮审查完成时间：2026-08-11_
_第三十七轮审查完成时间：2026-08-11_
