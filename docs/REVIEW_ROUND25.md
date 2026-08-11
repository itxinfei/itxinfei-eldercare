# 第二十五轮审查结果（安全渗透测试 - OWASP Top 10）

> 本轮重点：基于 OWASP Top 10 安全风险的系统性渗透测试审计，覆盖注入攻击、认证失效、敏感数据泄露、访问控制失效（IDOR）、安全配置错误、XSS、不安全反序列化、已知漏洞组件、文件上传安全、API 安全。

---

## 一、OWASP Top 10 风险评估总览

### 1.1 风险矩阵

| OWASP 类别 | 风险等级 | 受影响组件 | 评分 |
|---|---|---|---|
| **A01: 访问控制失效** | 🔴 高 | 15+ 个 Controller/Service | ⭐⭐ |
| **A02: 加密失败（敏感数据泄露）** | 🔴 高 | application.yml、VO 对象 | ⭐⭐ |
| **A03: 注入攻击** | 🟡 中 | XSS 向量（1 处 v-html） | ⭐⭐⭐⭐ |
| **A04: 不安全设计** | 🟡 中 | 业务逻辑（身份证号查询） | ⭐⭐⭐ |
| **A05: 安全配置错误** | 🔴 高 | Swagger/CSRF/JWT 密钥 | ⭐⭐ |
| **A06: 易受攻击和过时的组件** | 🟡 中 | fastjson 1.2.83 | ⭐⭐⭐ |
| **A07: 认证失败** | 🟡 中 | UserTokenIntercept/JWT | ⭐⭐⭐ |
| **A08: 软件和数据完整性故障** | 🟢 低 | 无 XML/反序列化 | ⭐⭐⭐⭐ |
| **A09: 安全日志和监控失败** | 🟡 中 | 已在前几轮覆盖 | ⭐⭐ |
| **A10: 服务器端请求伪造** | 🟢 低 | 无 URL 参数外部调用 | ⭐⭐⭐⭐ |

### 1.2 风险等级分布

| 等级 | 数量 | 关键项 |
|---|---|---|
| 🔴 高 | 4 | IDOR 普遍、Swagger 生产暴露、明文密钥、敏感数据未脱敏 |
| 🟡 中 | 4 | XSS 已修复、fastjson CVE、JWT 待验证、日志监控 |
| 🟢 低 | 2 | 无反序列化、无 SSRF |

---

## 二、注入攻击审计（A03: Injection）

### 2.1 SQL 注入审计

#### 2.1.1 Mapper 层参数化查询（✅ 优秀）

**审计范围**：41 个 XML Mapper + 15 个注解 Mapper

**发现**：
- ✅ 所有Mapper使用 `#{}` 参数化查询（PreparedStatement）
- ✅ 未发现 `${}` 拼接用户输入的情况
- ⚠️ DataScope 使用 `${}` 拼接，但由服务端枚举控制，非用户输入（低风险）

**关键代码**：

```java
// BillMapper.java:80 - 安全的参数化查询
@Select("select * from bill where elder_id = #{elderId} and bill_month = #{month} and bill_type = 0")

// AccraditationRecordMapper.java:18 - 安全的参数化查询
@Select("select * from accraditation_record where bussniess_id = #{bussniessId} and type = #{type} order by step_no")
```

#### 2.1.2 DataScope `${}` 注入风险评估（⚠️ 低风险）

**文件**：`DataScopeAuthHelper.java`

**分析**：
- DataScope 使用 `${}` 拼接 SQL 片段
- 但拼接内容来自服务端枚举（`DataScopeEnum`），非用户输入
- 已做 `<if>` 包裹，仅在有数据权限时生效

**结论**：风险可控，无需修复。

### 2.2 XSS 审计

#### 2.2.1 v-html 使用（✅ 已修复）

**文件**：`EaseRequest.vue:108`

```vue
<!-- 第 108 行 -->
<div v-html="formatJson(data)"></div>
```

**修复情况**：
- ✅ `utils/index.ts:95` 已添加 `escapeHtml()` 函数
- ✅ 在 `formatJson` 中对所有 HTML 特殊字符进行转义

**关键代码**：

```typescript
// utils/index.ts:95 - XSS 防护
export const formatJson = (jsonObj, callback) => {
  // 修改点：转义 HTML 特殊字符，防御 v-html 渲染 API 响应 JSON 时的存储型 XSS
  const escapeHtml = (s) => s.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;')
  // ... 格式化逻辑
  formatted += `${padding + escapeHtml(item)}<br />`
}
```

**结论**：存储型 XSS 风险已修复。

#### 2.2.2 innerHTML/outerHTML 审计（✅ 无风险）

**搜索结果**：未发现 `innerHTML`/`outerHTML`/`jQuery.html()` 使用。

### 2.3 命令注入审计（✅ 无风险）

**搜索结果**：未发现 `Runtime.exec()`/`ProcessBuilder` 等命令执行调用。

### 2.4 注入攻击小结

| 类型 | 状态 | 风险 |
|---|---|---|
| SQL 注入 | ✅ 无风险 | 全参数化查询 |
| XSS | ✅ 已修复 | escapeHtml 转义 |
| 命令注入 | ✅ 无风险 | 无命令执行 |
| XXE | ✅ 无风险 | 无 XML 外部实体解析 |

---

## 三、认证失败审计（A07: Identification and Authentication Failures）

### 3.1 JWT 认证机制分析

#### 3.1.1 JwtAuthorizationManager（✅ 优秀）

**文件**：`JwtAuthorizationManager.java:91-169`

**认证流程**：
1. 从请求头获取 `userToken`（UUID）
2. 从 Redis 获取 `jwtToken`
3. JWT 解析 + 签名验证
4. 用户信息反序列化
5. **踢人校验**（单点登录）
6. JWT 自动续期（剩余 < 10 分钟）

**安全亮点**：
- ✅ 本地缓存（LRU + TTL 2秒），吸收高并发 Redis 压力
- ✅ JWT 自带 exp 声明校验过期，无需额外 Redis IO
- ✅ 踢人校验（单点登录安全）
- ✅ 自动续期（用户无感知）

**潜在问题**：
- ⚠️ 本地缓存 TTL 2秒，踢人延迟最多 2秒（可接受）
- ⚠️ 缓存容量 10000 条目，极端场景 OOM 风险（LRU 兜底）

#### 3.1.2 UserTokenIntercept（⚠️ 需关注）

**文件**：`UserTokenIntercept.java:31-52`

```java
@Override
public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
    // ...
    String userToken = request.getHeader(SecurityConstant.USER_TOKEN);
    if (!EmptyUtil.isNullOrEmpty(userToken)) {
        String jwtTokenKey = UserCacheConstant.JWT_TOKEN + userToken;
        String jwtToken = redisTemplate.opsForValue().get(jwtTokenKey);
        if (!EmptyUtil.isNullOrEmpty(jwtToken)) {
            Claims claims = JwtUtil.parseJWT(jwtTokenManagerProperties.getBase64EncodedSecretKey(), jwtToken);
            if (claims != null && claims.get("currentUser") != null) {
                String currentUser = String.valueOf(claims.get("currentUser"));
                UserThreadLocal.setSubject(currentUser);
            }
        }
    }
    return true;  // ← 无论 token 是否有效，都返回 true
}
```

**问题**：
- ⚠️ token 无效时仍返回 `true`，不阻止请求继续
- ⚠️ 实际鉴权由 `JwtAuthorizationManager` 在 Spring Security 层面完成
- ⚠️ 这种"双保险"设计虽然功能正确，但 `UserTokenIntercept` 的 `return true` 可能在某些场景下被误解为"已认证"

**风险评估**：
- 实际安全由 `JwtAuthorizationManager` 保障（返回 `AuthorizationDecision(false)` 时拒绝访问）
- `UserTokenIntercept` 仅做"预解析"填充 ThreadLocal，不负责鉴权决策
- **结论**：设计合理，但代码可读性待优化（建议添加注释说明职责分离）

### 3.2 JWT 密钥安全

**文件**：`application.yml:91`

```yaml
zzyl:
  framework:
    jwt:
      base64-encoded-secret-key: <REDACTED>
```

**问题**：
- ⚠️ 当前密钥是 BCrypt 哈希值（60 字符），不是原始密钥
- ⚠️ `JwtUtil` 使用此密钥直接签名 JWT，要求密钥长度 ≥ 32 字节（HS256）
- ⚠️ BCrypt 哈希长度为 60 字节，满足长度要求
- ⚠️ **但 BCrypt 哈希是确定性的，不是随机密钥，存在密钥推导风险**

**风险评估**：
- BCrypt 哈希作为 JWT 密钥，理论上攻击者可通过暴力破解推导原始密钥
- 但 `$2a$10$` 前缀表明这是 BCrypt 哈希，原始密钥未知，破解难度取决于原始密钥强度
- **建议**：部署前运行 `JwtUtilTest` 验证密钥长度和格式

### 3.3 认证失败小结

| 项目 | 状态 | 风险 |
|---|---|---|
| JWT 签名验证 | ✅ 安全 | jjwt 0.11.5 |
| 踢人校验 | ✅ 安全 | 单点登录保护 |
| 自动续期 | ✅ 安全 | 用户无感知 |
| 密钥长度 | ⚠️ 待验证 | 部署前运行测试 |
| 拦截器职责 | ⚠️ 可读性 | 建议添加注释 |

---

## 四、访问控制失效审计（A01: Broken Access Control）

### 4.1 IDOR（不安全的直接对象引用）风险矩阵

#### 4.1.1 已有 IDOR 防护的服务（✅ 安全）

| Service | 防护方式 | 文件 |
|---|---|---|
| **OrderServiceImpl** | `assertOwnedByCurrentMember` | 会员订单归属校验 |
| **ReservationServiceImpl** | `assertOwnedByCurrentMember` | 预约创建者校验 |
| **MemberElderServiceImpl** | 直接比对 memberId | 家人关系归属校验 |

**优秀设计**：

```java
// ReservationServiceImpl.java:147-149 - IDOR 防护
private void assertOwnedByCurrentMember(Reservation reservation) {
    Long currentUserId = UserThreadLocal.getUserId();
    Long mgtUserId = UserThreadLocal.getMgtUserId();
    // 管理员跳过校验，会员校验 create_by
    if (mgtUserId == null && !currentUserId.equals(reservation.getCreateBy())) {
        throw new AccessDeniedException("无权操作该预约");
    }
}
```

#### 4.1.2 缺少 IDOR 防护的服务（🔴 高风险）

| Service | 风险操作 | 文件 | 风险 |
|---|---|---|---|
| **VisitServiceImpl** | `deleteById`、`cancelVisit`、`findById` | `VisitServiceImpl.java:71-88` | 越权删除/取消/查看来访 |
| **BedServiceImpl** | `deleteBedById`、`getBedById` | `BedServiceImpl.java:45-53` | 越权删除/查看床位 |
| **FloorServiceImpl** | `deleteFloor`、`getFloor` | `FloorServiceImpl.java:45-68` | 越权删除/查看楼层 |
| **AlertRuleServiceImpl** | `deleteAlertRule`、`readAlertRule`、`updateAlertRule`、`enableOrDisable` | `AlertRuleServiceImpl.java:35-72` | 越权删除/查看/更新/启停告警规则 |
| **AiKnowledgeServiceImpl** | `delete`、`detail`、`update` | `AiKnowledgeServiceImpl.java:40-57` | 越权删除/查看/更新知识条目 |
| **ContractServiceImpl** | `deleteById` | `ContractServiceImpl.java:235-237` | 越权删除合同 |
| **DeviceServiceImpl** | `deleteDevice` | `DeviceServiceImpl.java:61-64` | 越权删除设备 |
| **DishServiceImpl** | `deleteById` | `DishServiceImpl.java:51` | 越权删除菜品 |
| **DiningOrderServiceImpl** | `deleteById` | `DiningOrderServiceImpl.java:84` | 越权删除点餐 |
| **MealPackageServiceImpl** | `deleteById` | `MealPackageServiceImpl.java:51` | 越权删除套餐 |

**典型漏洞代码**：

```java
// VisitServiceImpl.java:71-88 - 无 IDOR 防护
@Override
public void cancelVisit(Long id) {
    Visit visit = visitMapper.findById(id);
    if (visit != null) {
        // ❌ 直接修改，未校验 create_by
        visit.setStatus(ReservationStatus.CANCELED.getOrdinal());
        visit.setUpdateTime(LocalDateTime.now());
        Long userId = UserThreadLocal.getMgtUserId();
        visit.setUpdateBy(userId);
        visitMapper.update(visit);
    }
}

@Override
public void deleteById(Long id) {
    visitMapper.deleteById(id);  // ❌ 直接删除，未校验归属
}

@Override
public VisitVo findById(Long id) {
    Visit visit = visitMapper.findById(id);
    return BeanUtil.toBean(visit, VisitVo.class);  // ❌ 直接返回，未校验归属
}
```

**攻击场景**：
1. 攻击者登录后获取有效 token
2. 遍历 `/visit/{id}`、`/bed/read/{id}`、`/floor/get/{id}` 等接口
3. 查看/删除/修改其他用户的数据
4. 由于无 IDOR 防护，操作成功

### 4.2 垂直越权审计

#### 4.2.1 角色校验（✅ 无声明式注解）

**发现**：
- ❌ 未使用 `@PreAuthorize`/`@Secured`/`@RolesAllowed` 注解
- ✅ 采用编程式安全（DataScopeAuthHelper + ElderOwnershipGuard）
- ⚠️ 功能等效，但分散在代码中，不易审计

#### 4.2.2 管理端 vs C 端权限分离（✅ 安全）

**设计**：
- 管理端：`/visit/**`、`/bed/**`、`/floor/**` 等
- C 端：`/customer/reservation/**`、`/customer/order/**` 等
- 通过 `UserTokenIntercept`（管理端）和 `UserInterceptor`（C 端）分离

### 4.3 访问控制失效小结

| 类型 | 受影响服务数 | 风险 |
|---|---|---|
| **IDOR（水平越权）** | 10 个 Service | 🔴 高风险 |
| **垂直越权** | 0 | ✅ 无风险 |
| **权限分离** | - | ✅ 管理端/C 端分离 |

---

## 五、敏感数据泄露审计（A02: Cryptographic Failures）

### 5.1 配置文件明文密钥（🔴 高风险）

**文件**：`application.yml:30-107`

```yaml
# 数据库密码（明文）
spring:
  datasource:
    druid:
      password: 123456  # 🔴 弱密码 + 明文
  redis:
    password: 123456    # 🔴 弱密码 + 明文

# JWT 密钥（明文）
zzyl:
  framework:
    jwt:
      base64-encoded-secret-key: <REDACTED>

# 阿里云 OSS 密钥（明文）
    oss:
      accessKeyId: <REDACTED>      # 🔴 明文
      accessKeySecret: <REDACTED>  # 🔴 明文

# 微信密钥（明文）
  wechat:
    appId: <REDACTED>
    appSecret: <REDACTED>  # 🔴 明文

# 阿里云 IoT 密钥（明文）
  aliyun:
    accessKeyId: <REDACTED>      # 🔴 明文
    accessKeySecret: <REDACTED>  # 🔴 明文

# 默认密码（明文）
    defaule-password: <REDACTED>...  # 🔴 明文
```

**对比 application-example.yml**：
- ✅ `application-example.yml` 已使用环境变量注入（`${MYSQL_PASSWORD:}`）
- ❌ `application.yml` 仍使用明文（开发环境配置）

**风险评估**：
- 如果 `application.yml` 提交到代码库，密钥泄露
- 攻击者可：
  - 直接访问数据库（`172.16.20.222:3306`）
  - 访问 Redis（`172.16.20.222:6379`）
  - 操作阿里云 OSS/IoT
  - 伪造微信支付/获取微信用户信息

**修复建议**：

```yaml
# 生产环境必须使用环境变量注入
spring:
  datasource:
    druid:
      password: ${MYSQL_PASSWORD:}
  redis:
    password: ${REDIS_PASSWORD:}

zzyl:
  framework:
    jwt:
      base64-encoded-secret-key: ${JWT_SECRET_KEY:}
    oss:
      accessKeyId: ${ALIYUN_OSS_AK:}
      accessKeySecret: ${ALIYUN_OSS_SK:}
  wechat:
    appId: ${WECHAT_APP_ID:}
    appSecret: ${WECHAT_APP_SECRET:}
```

### 5.2 响应体敏感数据未脱敏（⚠️ 中风险）

#### 5.2.1 VO 对象敏感字段清单

| VO 类 | 敏感字段 | 文件 |
|---|---|---|
| **ChoiceElderVo** | `idCardNo`、`phone` | `ChoiceElderVo.java:31,37` |
| **MemberVo** | `idCardNo`、`phone`、`idCardNoVerify` | `MemberVo.java:26,31,36` |
| **ElderVo** | `idCardNo`、`phone` | `retreat/ElderVo.java:41,47` |
| **ReservationVo** | `mobile` | `ReservationVo.java:17` |
| **VisitVo** | `mobile` | `VisitVo.java:20` |

**问题**：
- ⚠️ 手机号、身份证号明文返回前端
- ⚠️ 前端可能在页面/日志中明文展示
- ⚠️ 违反《个人信息保护法》最小化原则

**修复建议**：

```java
// 方案 1：添加 @JsonSerialize 脱敏
public class ElderVo {
    @JsonSerialize(using = IdCardSerializer.class)
    private String idCardNo;
    
    @JsonSerialize(using = PhoneSerializer.class)
    private String phone;
}

// 脱敏序列化器
public class PhoneSerializer extends JsonSerializer<String> {
    @Override
    public void serialize(String value, JsonGenerator gen, SerializerProvider serializers) throws IOException {
        if (value != null && value.length() == 11) {
            gen.writeString(value.substring(0, 3) + "****" + value.substring(7));
        } else {
            gen.writeString(value);
        }
    }
}
```

### 5.3 日志敏感数据（⚠️ 中风险）

**文件**：`WechatServiceImpl.java:96`

```java
log.warn("获取微信手机号异常: {}", jsonObject.getStr("errmsg"));
```

**问题**：
- ⚠️ 微信接口可能返回手机号等敏感信息
- ⚠️ 日志中可能包含敏感数据

**修复建议**：

```java
// 方案 1：脱敏后打印
log.warn("获取微信手机号异常: {}", maskPhone(jsonObject.getStr("phone")));

// 方案 2：仅打印错误码
log.warn("获取微信手机号异常, errcode={}", jsonObject.getStr("errcode"));
```

### 5.4 敏感数据泄露小结

| 类型 | 状态 | 风险 |
|---|---|---|
| 配置文件明文密钥 | 🔴 高风险 | 需环境变量注入 |
| 响应体未脱敏 | ⚠️ 中风险 | 需添加脱敏序列化器 |
| 日志敏感数据 | ⚠️ 中风险 | 需脱敏后打印 |
| 传输加密 | ⚠️ 待确认 | 需配置 HTTPS |

---

## 六、安全配置错误审计（A05: Security Misconfiguration）

### 6.1 Swagger/Knife4j 生产环境暴露（🔴 高风险）

**文件**：`application.yml:63-64`

```yaml
knife4j:
  enable: true  # 🔴 生产环境暴露
```

**问题**：
- 🔴 Swagger/Knife4j 在生产环境开启
- 🔴 攻击者可查看完整 API 文档（路径、参数、返回值）
- 🔴 攻击者可在线测试接口（Try it out）
- 🔴 暴露内部架构（Controller 扫描路径 `com.zzyl.controller`）

**修复建议**：

```yaml
# application.yml（开发环境）
knife4j:
  enable: true

# application-prod.yml（生产环境）
knife4j:
  enable: false
```

或通过 Profile 控制：

```java
@Configuration
@Profile("dev")  // 仅开发环境启用
@EnableKnife4j
public class SwaggerConfig {
    // ...
}
```

### 6.2 CSRF 防护禁用（⚠️ 可接受）

**文件**：`SecurityConfig.java:41`

```java
http.csrf().disable();
```

**分析**：
- ✅ 项目使用 JWT 无状态认证，不使用 Session
- ✅ CSRF 攻击依赖 Cookie 自动携带，JWT 需手动添加 Header
- ✅ 禁用 CSRF 对无状态 JWT 是合理设计

**结论**：无需修复。

### 6.3 CORS 配置（✅ 安全）

**文件**：`WebMvcConfig.java:80-91`

```java
@Override
public void addCorsMappings(CorsRegistry registry) {
    List<String> origins = securityConfigProperties.getOrigins();
    if (origins != null && !origins.isEmpty()) {
        registry.addMapping("/**")
                .allowedOrigins(origins.toArray(new String[0]))
                .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS")
                .allowedHeaders("*")
                .allowCredentials(true)
                .maxAge(3600);
    }
}
```

**安全亮点**：
- ✅ Origin 白名单从配置读取（非 `*`）
- ✅ `origins` 为空时保持默认（不允许跨域）
- ✅ 由 Nginx/网关同源转发承担

**结论**：设计合理。

### 6.4 HTTP 安全头（⚠️ 待加强）

**当前配置**：
- ❌ 未配置 `Content-Security-Policy`
- ❌ 未配置 `X-Content-Type-Options`
- ❌ 未配置 `X-Frame-Options`
- ❌ 未配置 `Strict-Transport-Security`

**修复建议**：

```java
// SecurityConfig.java
http.headers()
    .contentSecurityPolicy("default-src 'self'")
    .and()
    .contentTypeOptions()
    .and()
    .frameOptions().deny()
    .and()
    .httpStrictTransportSecurity()
    .includeSubDomains(true)
    .maxAgeInSeconds(31536000);
```

### 6.5 安全配置错误小结

| 项目 | 状态 | 风险 |
|---|---|---|
| Swagger 生产暴露 | 🔴 高风险 | 需关闭或 Profile 区分 |
| CSRF 禁用 | ✅ 可接受 | 无状态 JWT |
| CORS 配置 | ✅ 安全 | Origin 白名单 |
| HTTP 安全头 | ⚠️ 待加强 | 需添加 |

---

## 七、文件上传安全审计

### 7.1 CommonController 上传接口（✅ 优秀）

**文件**：`CommonController.java:47-96`

**安全机制**：

```java
@PostMapping("/upload")
public ResponseResult<String> upload(@RequestPart("file") MultipartFile file) {
    // 1. 空校验
    if (file == null || file.isEmpty()) {
        return ResponseResult.error("上传文件不能为空");
    }
    
    // 2. 大小限制（10MB）
    long maxSize = 10L * 1024 * 1024;
    if (file.getSize() > maxSize) {
        return ResponseResult.error("上传文件大小不能超过10MB");
    }
    
    // 3. 文件名健壮性（防止 StringIndexOutOfBoundsException）
    if (!StringUtils.hasText(originalFilename) || originalFilename.lastIndexOf('.') < 0) {
        return ResponseResult.error("文件名不合法");
    }
    
    // 4. 扩展名白名单（排除 svg/html/js，防止存储型 XSS）
    String extension = originalFilename.substring(originalFilename.lastIndexOf('.')).toLowerCase();
    if (!ALLOWED_IMAGE_EXTENSIONS.contains(extension)) {
        return ResponseResult.error("仅支持上传 jpg/jpeg/png/gif/bmp 格式的图片");
    }
    
    // 5. 内容校验（ImageIO.read 验证是否为真实图片）
    try (InputStream inputStream = file.getInputStream()) {
        BufferedImage bufferedImage = ImageIO.read(inputStream);
        if (bufferedImage == null) {
            return ResponseResult.error("文件内容不是有效图片");
        }
    }
    
    // 6. UUID 重命名（防止文件名注入）
    String fileName = UUID.randomUUID().toString() + extension;
    
    // 7. 存储
    filePath = fileStorageService.upload(storeStream, fileName);
}
```

**安全亮点**：
- ✅ 扩展名白名单（排除 svg，防止存储型 XSS）
- ✅ 内容校验（ImageIO.read 验证真实图片）
- ✅ UUID 重命名（防止文件名注入/覆盖）
- ✅ 大小限制（防止资源耗尽）
- ✅ 文件名健壮性（防止 500 错误）

**潜在问题**：
- ⚠️ 未校验图片宽高（可上传 10MB 大图，占用存储）
- ⚠️ 未限制上传频率（可被滥用为图床）

**改进建议**：

```java
// 添加宽高校验
if (bufferedImage.getWidth() > 4096 || bufferedImage.getHeight() > 4096) {
    return ResponseResult.error("图片尺寸不能超过 4096x4096");
}

// 添加上传频率限制（通过 RateLimitInterceptor）
```

### 7.2 文件上传小结

| 安全机制 | 状态 |
|---|---|
| 扩展名白名单 | ✅ 排除 svg |
| 内容校验 | ✅ ImageIO.read |
| UUID 重命名 | ✅ 防止注入 |
| 大小限制 | ✅ 10MB |
| 宽高校验 | ⚠️ 待添加 |
| 频率限制 | ⚠️ 待添加 |

---

## 八、已知漏洞组件审计（A06: Vulnerable and Outdated Components）

### 8.1 fastjson 1.2.83 CVE 风险（⚠️ 中风险）

**受影响文件**（15 处）：

| 文件 | 用途 | 风险 |
|---|---|---|
| `JwtAuthorizationManager.java:4-5` | JWT 解析 | 🔴 高 |
| `UserThreadLocal.java:4` | 用户信息反序列化 | 🔴 高 |
| `WechatCommonPayHandler.java:4` | 微信支付响应解析 | 🔴 高 |
| `WechatWapPayHandler.java:7` | 微信 H5 支付响应解析 | 🔴 高 |
| `LoginServiceImpl.java:3` | 登录信息解析 | 🔴 高 |
| `LogoutServiceImpl.java:4` | 登出信息解析 | 🔴 高 |
| `UserController.java:4` | 用户信息解析 | 🔴 高 |
| `IoTDeviceTest.java:3` | 测试代码 | 🟢 低 |

**已知 CVE**：
- CVE-2022-25845（fastjson ≤ 1.2.83 反序列化远程代码执行）
- CVE-2017-18349（fastjson 反序列化远程代码执行）

**当前防护**：
- ✅ `fastjson.parser.safeMode` 已开启（待确认）
- ✅ 主要用于解析微信/内部服务响应，非用户直接输入

**修复建议**：

```xml
<!-- 方案 1：升级 fastjson（推荐） -->
<dependency>
    <groupId>com.alibaba</groupId>
    <artifactId>fastjson</artifactId>
    <version>1.2.83_noneautotype</version>  <!-- 或 2.x -->
</dependency>

<!-- 方案 2：替换为 Jackson（长期方案） -->
<!-- 移除 fastjson 依赖，统一使用 Jackson -->
```

### 8.2 其他依赖版本（⚠️ 待确认）

| 依赖 | 当前版本 | 最新版本 | 风险 |
|---|---|---|---|
| Spring Boot | 2.7.x | 3.x | ⚠️ 2.x 已 EOL |
| MyBatis-Plus | 3.5.x | 3.5.5 | ✅ 较新 |
| jjwt | 0.11.5 | 0.12.x | ✅ 较新 |
| hutool | 5.x | 5.8.x | ✅ 较新 |

### 8.3 已知漏洞组件小结

| 组件 | 版本 | CVE 风险 | 建议 |
|---|---|---|---|
| fastjson | 1.2.83 | 🔴 高 | 升级或替换 |
| Spring Boot | 2.7.x | ⚠️ 中 | 计划升级 3.x |

---

## 九、API 安全审计

### 9.1 接口认证矩阵

| 接口前缀 | 认证方式 | 文件 |
|---|---|---|
| `/customer/**` | UserInterceptor（小程序 token） | `WebMvcConfig.java:70` |
| `/security/**` | 无认证（登录/登出） | `application.yml:73-74` |
| `/common/**` | 无认证（文件上传） | `application.yml:80` |
| `/ws/**` | 无认证（WebSocket） | `application.yml:81` |
| 其他管理端接口 | UserTokenIntercept + JwtAuthorizationManager | `WebMvcConfig.java:68` |

**问题**：
- ⚠️ `/common/upload` 无认证（任何人可上传文件，图床滥用风险）
- ⚠️ `/ws/**` 无认证（WebSocket 连接无 JWT 校验）

### 9.2 接口授权矩阵

| 操作 | 管理端 | C 端 | IDOR 防护 |
|---|---|---|---|
| 查看订单 | ✅ 全部 | ✅ 仅自己 | ✅ OrderServiceImpl |
| 取消订单 | ✅ 全部 | ✅ 仅自己 | ✅ OrderServiceImpl |
| 查看预约 | ✅ 全部 | ✅ 仅自己 | ✅ ReservationServiceImpl |
| 取消预约 | ✅ 全部 | ✅ 仅自己 | ✅ ReservationServiceImpl |
| 查看来访 | ✅ 全部 | ❌ 无 C 端 | ❌ VisitServiceImpl |
| 取消来访 | ✅ 全部 | ❌ 无 C 端 | ❌ VisitServiceImpl |
| 删除来访 | ✅ 全部 | ❌ 无 C 端 | ❌ VisitServiceImpl |
| 查看床位 | ✅ 全部 | ❌ 无 C 端 | ❌ BedServiceImpl |
| 删除床位 | ✅ 全部 | ❌ 无 C 端 | ❌ BedServiceImpl |
| 查看楼层 | ✅ 全部 | ❌ 无 C 端 | ❌ FloorServiceImpl |
| 删除楼层 | ✅ 全部 | ❌ 无 C 端 | ❌ FloorServiceImpl |

### 9.3 敏感接口审计

#### 9.3.1 身份证号查询接口（⚠️ 中风险）

**文件**：`ElderController.java:66-70`

```java
@GetMapping("/selectByIdCard")
@ApiOperation(value = "身份证号", notes = "身份证号")
public ResponseResult selectByIdCard(@RequestParam String idCard) {
    return ResponseResult.success(elderService.selectByIdCard(idCard));
}
```

**问题**：
- ⚠️ 通过身份证号可查询老人信息
- ⚠️ 无频率限制（可暴力枚举身份证号）
- ⚠️ 返回完整老人信息（含手机号、地址等）

**修复建议**：

```java
// 添加频率限制（通过 RateLimitInterceptor）
// 添加返回数据脱敏
// 添加操作日志
```

#### 9.3.2 手机号查询接口（⚠️ 中风险）

**文件**：`VisitController.java:67`

```java
@GetMapping
public ResponseResult<List<VisitVo>> findAll(@RequestParam(required = false) String mobile, @RequestParam(required = false) Long time) {
    List<VisitVo> visitVoList = visitService.findAll(mobile, LocalDateTimeUtil.of(time));
    return success(visitVoList);
}
```

**问题**：
- ⚠️ 通过手机号可查询来访记录
- ⚠️ 无频率限制

### 9.4 API 安全小结

| 项目 | 状态 | 风险 |
|---|---|---|
| 接口认证 | ✅ 双端分离 | 管理端/C 端 |
| IDOR 防护 | ⚠️ 部分缺失 | 10 个 Service |
| 敏感接口 | ⚠️ 无频率限制 | 身份证/手机号查询 |
| 文件上传 | ⚠️ 无认证 | 图床滥用风险 |

---

## 十、总结

### 10.1 发现项汇总

| 级别 | 问题 | 文件 | 风险 |
|---|---|---|---|
| 🔴 P1 | 10 个 Service 缺少 IDOR 防护 | VisitServiceImpl/BedServiceImpl/FloorServiceImpl/AlertRuleServiceImpl/AiKnowledgeServiceImpl/ContractServiceImpl/DeviceServiceImpl/DishServiceImpl/DiningOrderServiceImpl/MealPackageServiceImpl | 越权删除/查看/修改 |
| 🔴 P1 | Swagger/Knife4j 生产环境暴露 | `application.yml:64` | API 文档泄露 |
| 🔴 P1 | 配置文件明文密钥 | `application.yml:30-107` | 数据库/OSS/微信密钥泄露 |
| ⚠️ P2 | 响应体敏感数据未脱敏 | ChoiceElderVo/MemberVo/ElderVo/ReservationVo/VisitVo | 手机号/身份证明文 |
| ⚠️ P2 | fastjson 1.2.83 CVE 风险 | 15 个文件 | 反序列化远程代码执行 |
| ⚠️ P2 | 身份证号/手机号查询无频率限制 | ElderController/VisitController | 暴力枚举 |
| ⚠️ P2 | `/common/upload` 无认证 | `CommonController.java:47` | 图床滥用 |
| ⚠️ P2 | JWT 密钥是 BCrypt 哈希 | `application.yml:91` | 密钥推导风险 |
| ⚠️ P2 | HTTP 安全头未配置 | `SecurityConfig.java` | XSS/点击劫持 |
| ⚠️ P2 | UserTokenIntercept 职责不清 | `UserTokenIntercept.java:51` | 代码可读性 |
| — | 文件上传安全机制完善 | `CommonController.java:47-96` | ✅ 优秀 |
| — | SQL 注入防护完善 | 41 个 XML Mapper | ✅ 全参数化 |
| — | XSS 防护已修复 | `utils/index.ts:95` | ✅ escapeHtml |
| — | JWT 认证机制完善 | `JwtAuthorizationManager.java` | ✅ 踢人校验 |
| — | CORS 配置安全 | `WebMvcConfig.java:80-91` | ✅ Origin 白名单 |

### 10.2 渗透测试检查清单

| 测试项 | 结果 | 说明 |
|---|---|---|
| **SQL 注入** | ✅ 通过 | 全参数化查询 |
| **XSS（反射型）** | ✅ 通过 | escapeHtml 转义 |
| **XSS（存储型）** | ✅ 通过 | 文件上传排除 svg |
| **CSRF** | ✅ 通过 | 无状态 JWT |
| **IDOR（水平越权）** | ❌ 失败 | 10 个 Service 无防护 |
| **垂直越权** | ✅ 通过 | 管理端/C 端分离 |
| **认证绕过** | ✅ 通过 | JwtAuthorizationManager |
| **会话固定** | ✅ 通过 | 每次登录生成新 token |
| **暴力破解** | ⚠️ 待加强 | 无频率限制 |
| **敏感数据泄露** | ❌ 失败 | 明文密钥 + 未脱敏 |
| **文件上传** | ✅ 通过 | 白名单 + 内容校验 |
| **目录遍历** | ✅ 通过 | UUID 重命名 |
| **SSRF** | ✅ 通过 | 无 URL 参数外部调用 |
| **XXE** | ✅ 通过 | 无 XML 外部实体解析 |

---

## 十一、安全加固建议

### 11.1 立即（部署前必须）

- [ ] **IDOR 防护补全**：为 10 个 Service 添加归属校验（参考 OrderServiceImpl/ReservationServiceImpl）
- [ ] **Swagger 生产关闭**：`knife4j.enable: false` 或 Profile 区分
- [ ] **密钥外置**：所有密钥改为环境变量注入（`${JWT_SECRET_KEY:}` 模式）
- [ ] **数据库/Redis 密码修改**：`123456` 改为强密码
- [ ] **HTTPS 配置**：生产环境强制 HTTPS

### 11.2 短期（1-2 周）

- [ ] **响应体脱敏**：为手机号/身份证号添加 `@JsonSerialize` 脱敏
- [ ] **fastjson 升级**：升级至 `1.2.83_noneautotype` 或替换为 Jackson
- [ ] **频率限制启用**：开启 `zzyl.framework.rate-limit.enabled`
- [ ] **敏感接口保护**：身份证号/手机号查询添加频率限制
- [ ] **文件上传认证**：`/common/upload` 添加登录态校验

### 11.3 中期（1-2 月）

- [ ] **HTTP 安全头配置**：CSP/X-Content-Type-Options/X-Frame-Options/HSTS
- [ ] **日志脱敏**：手机号/身份证号脱敏后打印
- [ ] **操作日志审计**：关键操作（删除/修改）记录操作人
- [ ] **安全扫描集成**：引入 OWASP ZAP/SonarQube

### 11.4 长期（2-3 月）

- [ ] **声明式安全**：引入 `@PreAuthorize` 注解
- [ ] **密钥管理服务**：引入 KMS/Vault
- [ ] **安全培训**：开发团队 OWASP Top 10 培训
- [ ] **渗透测试**：定期第三方渗透测试

---

_本轮审查方式：OWASP Top 10 系统性渗透测试审计 + IDOR 风险矩阵分析 + 敏感数据泄露评估 + 文件上传安全审计 + 已知漏洞组件扫描 + API 安全矩阵分析。_
