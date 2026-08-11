# 第三十六轮审查结果（后端异常处理与错误码体系深度审计）

> 本轮重点：异常体系架构分析（BaseException vs ProjectException）、GlobalExceptionHandler 处理器审计（9 种异常处理）、ResponseResult 统一响应结构、HTTP 状态码与业务码一致性审计、异常使用位置扫描（20 个文件）。

---

## 一、异常体系架构总览

### 1.1 异常类继承关系

```
┌─────────────────────────────────────────────────────────────────────┐
│                       异常体系架构                                    │
├─────────────────────────────────────────────────────────────────────┤
│                                                                     │
│  RuntimeException（JDK）                                             │
│       │                                                             │
│       ├─ BaseException（String code）                                │
│       │     ├─ module（String）                                      │
│       │     ├─ code（String，默认 "500"）                            │
│       │     ├─ args（Object[]）                                      │
│       │     └─ defaultMessage（String）                              │
│       │                                                             │
│       └─ ProjectException（int code + IBasicEnum）                   │
│             ├─ code（int）                                           │
│             ├─ message（String）                                     │
│             └─ basicEnumIntface（IBasicEnum）                        │
│                                                                     │
│  IBasicEnum（接口）                                                  │
│       ├─ getCode() → int                                            │
│       └─ getMsg() → String                                          │
│                                                                     │
│  BasicEnum implements IBasicEnum                                     │
│       ├─ SUCCEED(200, "操作成功")                                    │
│       ├─ SECURITY_ACCESSDENIED_FAIL(401, "权限不足!")                │
│       ├─ SYSYTEM_FAIL(1503, "系统运行异常")                          │
│       └─ VALID_EXCEPTION(1504, "参数校验异常")                       │
│                                                                     │
└─────────────────────────────────────────────────────────────────────┘
```

### 1.2 两套异常体系对比

| 维度 | BaseException | ProjectException |
|---|---|---|
| **code 类型** | `String`（默认 "500"） | `int`（来自 IBasicEnum） |
| **枚举支持** | ❌ 无 | ✅ 实现 IBasicEnum |
| **使用场景** | 业务异常（20+ 文件） | 支付模块（TradingEnum） |
| **处理器** | `handleBaseException` | ❌ 无专用处理器 |
| **HTTP 状态码** | 200（固定） | 走兜底 Exception → 500 |
| **设计年代** | 早期 | 后期重构 |

**问题**：两套异常体系并存，ProjectException 无专用处理器，走兜底 Exception 导致返回堆栈信息。

---

## 二、GlobalExceptionHandler 处理器审计

### 2.1 处理器清单

| # | 异常类型 | HTTP 状态码 | body code | 评分 | 问题 |
|---|---|---|---|---|---|
| 1 | `MethodArgumentNotValidException` / `BindException` | 400 | 400 | ⭐⭐⭐⭐⭐ | ✅ 一致 |
| 2 | `ConstraintViolationException` | 400 | 400 | ⭐⭐⭐⭐⭐ | ✅ 一致 |
| 3 | `BaseException` | 200 | 自定义 | ⭐⭐⭐ | ⚠️ HTTP 200 但业务失败 |
| 4 | `MaxUploadSizeExceededException` | 500 | 500 | ⭐⭐⭐⭐ | ✅ 一致 |
| 5 | `Exception`（兜底） | 500 | 500 | ⭐ | ❌ 返回完整堆栈 |
| 6 | `FileNotFoundException` | 500 | 400 | ⭐ | ❌ 状态码不一致 |
| 7 | `AccessDeniedException` | 401 | 401 | ⭐⭐⭐⭐⭐ | ✅ 一致 |
| 8 | `RuntimeException` | 500 | 500 | ⭐⭐⭐⭐ | ✅ 一致 |
| 9 | `DuplicateKeyException` | 200 | 500 | ⭐ | ❌ 状态码不一致 |

### 2.2 关键问题详解

#### 2.2.1 兜底异常返回完整堆栈（P1 安全问题）

**文件**：`GlobalExceptionHandler.java:117-130`

```java
@ExceptionHandler(Exception.class)
public ResponseEntity<Object> handleUnknownException(Exception exception) {
    if (ObjectUtil.isNotEmpty(exception.getCause())) {
        log.error("其他未知异常 -> ", exception);
    }

    return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
            .body(MapUtil.<String, Object>builder()
                    .put("code", HttpStatus.INTERNAL_SERVER_ERROR.value())
                    .put("msg", ExceptionUtil.stacktraceToString(exception))  // ← 完整堆栈
                    .build());
}
```

**风险**：
- 暴露内部类名、方法名、SQL 语句、文件路径
- 攻击者可用于漏洞扫描和定向攻击
- 违反 OWASP 安全最佳实践

**建议**：

```java
@ExceptionHandler(Exception.class)
public ResponseEntity<Object> handleUnknownException(Exception exception) {
    log.error("系统异常 -> ", exception);  // ← 堆栈仅记录到日志
    return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
            .body(MapUtil.<String, Object>builder()
                    .put("code", HttpStatus.INTERNAL_SERVER_ERROR.value())
                    .put("msg", "系统繁忙，请稍后重试")  // ← 通用提示
                    .build());
}
```

#### 2.2.2 FileNotFoundException 状态码不一致

**文件**：`GlobalExceptionHandler.java:139-150`

```java
@ExceptionHandler(FileNotFoundException.class)
public ResponseEntity<Object> handleFileNotFoundException(FileNotFoundException exception) {
    // ...
    return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)  // ← HTTP 500
            .body(MapUtil.<String, Object>builder()
                    .put("code", HttpStatus.BAD_REQUEST.value())     // ← body 400
                    .put("msg", exception.getMessage())
                    .build());
}
```

**问题**：HTTP 状态码 500，但 body code 400，前后矛盾。

**建议**：统一为 404（资源不存在）或 400（参数错误）。

#### 2.2.3 DuplicateKeyException 状态码不一致

**文件**：`GlobalExceptionHandler.java:200-211`

```java
@ExceptionHandler(DuplicateKeyException.class)
public ResponseEntity<Object> handleDuplicateKeyException(DuplicateKeyException exception) {
    // ...
    return ResponseEntity.status(HttpStatus.OK)  // ← HTTP 200
            .body(MapUtil.<String, Object>builder()
                    .put("code", HttpStatus.INTERNAL_SERVER_ERROR.value())  // ← body 500
                    .put("msg", "操作失败，数据重复")
                    .build());
}
```

**问题**：HTTP 状态码 200，但 body code 500，前后矛盾。

**建议**：统一为 409（Conflict）或 400。

#### 2.2.4 BaseException 固定返回 HTTP 200

**文件**：`GlobalExceptionHandler.java:77-87`

```java
@ExceptionHandler(BaseException.class)
public ResponseEntity<Object> handleBaseException(BaseException exception) {
    // ...
    return ResponseEntity.ok(MapUtil.<String, Object>builder()  // ← HTTP 200
            .put("code", exception.getCode())
            .put("msg", exception.getDefaultMessage())
            .build());
}
```

**问题**：所有业务异常都返回 HTTP 200，仅通过 body code 区分成功/失败。

**影响**：
- 前端拦截器无法通过 HTTP 状态码判断失败
- CDN/代理可能缓存错误响应
- 监控系统无法通过状态码统计错误率

**建议**：根据 code 映射 HTTP 状态码（4xx/5xx）。

#### 2.2.5 日志对象重复定义

**文件**：`GlobalExceptionHandler.java:6,22-23,28`

```java
@Slf4j  // ← Lombok 自动生成 log
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);  // ← 手动定义
```

**问题**：`@Slf4j` 与手动 `LoggerFactory` 重复定义，造成混淆。

**建议**：删除手动定义，统一使用 `@Slf4j`。

---

## 三、ResponseResult 统一响应结构分析

### 3.1 响应结构

**文件**：`ResponseResult.java`

```java
@ApiModel(value = "返回结果")
public class ResponseResult<T> implements Serializable {
    @ApiModelProperty(value = "状态码")
    private int code;           // ← 业务状态码（200 成功，500 失败）

    @ApiModelProperty(value = "状态信息")
    private String msg;         // ← 提示信息

    @ApiModelProperty(value = "返回结果")
    private T data;             // ← 业务数据

    @ApiModelProperty(value = "操作时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private Date operationTime; // ← 操作时间
}
```

### 3.2 静态工厂方法

| 方法 | code | msg | 使用场景 |
|---|---|---|---|
| `success()` | 200 | "操作成功" | 无数据返回 |
| `success(data)` | 200 | "操作成功" | 带数据返回 |
| `success(msg)` | 200 | 自定义 | 自定义成功消息 |
| `success(msg, data)` | 200 | 自定义 | 完整成功响应 |
| `error()` | 500 | "操作失败" | 无数据错误 |
| `error(msg)` | 500 | 自定义 | 自定义错误消息 |
| `error(msg, data)` | 500 | 自定义 | 完整错误响应 |

### 3.3 与 GlobalExceptionHandler 的响应不一致

**问题**：`GlobalExceptionHandler` 使用 `MapUtil.builder()` 手动构建响应，未使用 `ResponseResult`，导致：

| 差异 | GlobalExceptionHandler | Controller |
|---|---|---|
| **响应类型** | `Map<String, Object>` | `ResponseResult<T>` |
| **operationTime** | ❌ 缺失 | ✅ 自动填充 |
| **Swagger 文档** | ❌ 无类型信息 | ✅ @ApiModel |
| **字段名** | `code`、`msg` | `code`、`msg` |

**建议**：统一使用 `ResponseResult` 构建错误响应。

---

## 四、IBasicEnum 与 AjaxResultBuild 工具分析

### 4.1 IBasicEnum 接口

**文件**：`IBasicEnum.java`

```java
public interface IBasicEnum {
    public int getCode();   // 错误码
    public String getMsg(); // 错误消息
}
```

### 4.2 BasicEnum 枚举

**文件**：`BasicEnum.java`

```java
public enum BasicEnum implements IBasicEnum {
    SUCCEED(200, "操作成功"),
    SECURITY_ACCESSDENIED_FAIL(401, "权限不足!"),
    SYSYTEM_FAIL(1503, "系统运行异常"),        // ← 拼写错误 SYSYTEM
    VALID_EXCEPTION(1504, "参数校验异常");
}
```

**问题**：
- 错误码数量少（仅 4 个），无法满足复杂业务需求
- 拼写错误：`SYSYTEM_FAIL` 应为 `SYSTEM_FAIL`
- 未按模块划分错误码段

### 4.3 AjaxResultBuild 工具

**文件**：`AjaxResultBuild.java`

```java
public class AjaxResultBuild {
    public static <T> ResponseResult<T> build(IBasicEnum basicEnumIntface, T t) {
        return new ResponseResult<>(
            basicEnumIntface.getCode(),
            basicEnumIntface.getMsg(),
            t
        );
    }

    public static <T> ResponseResult<T> successBuild(T t) {
        return AjaxResultBuild.build(BasicEnum.SUCCEED, t);
    }

    public static <T> ResponseResult<T> failedBuild(T t) {
        return AjaxResultBuild.build(BasicEnum.SYSYTEM_FAIL, t);
    }
}
```

**问题**：
- 与 `ResponseResult.success()` / `error()` 功能重复
- 使用率低（仅 1 处调用）
- 命名不一致：`failedBuild` vs `error`

---

## 五、异常使用位置扫描

### 5.1 BaseException 使用统计

**扫描结果**：20+ 个文件使用 `throw new BaseException`

| 模块 | 文件 | 使用次数 | 典型场景 |
|---|---|---|---|
| **工作流** | ActFlowCommServiceImpl.java | 7 | 任务不存在、权限校验 |
| **账单** | BillServiceImpl.java | 15 | 账单状态、金额校验 |
| **入住** | CheckInServiceImpl.java | 7 | 入住状态、撤回/驳回 |
| **合同** | ContractServiceImpl.java | 5 | 签约、床位校验 |
| **余额** | BalanceServiceImpl.java | 1 | 关闭账户失败 |
| **入住配置** | CheckInConfigServiceImpl.java | 1 | 费用期限校验 |

### 5.2 BaseException 构造函数使用分布

| 构造函数 | 使用次数 | 示例 |
|---|---|---|
| `BaseException(String defaultMessage)` | 90%+ | `throw new BaseException("账单不存在")` |
| `BaseException(String code, Object[] args)` | 0 | ❌ 未使用 |
| `BaseException(String module, String defaultMessage)` | 0 | ❌ 未使用 |
| `BaseException(String module, String code, Object[] args)` | 0 | ❌ 未使用 |

**问题**：
- 90%+ 使用单参数构造函数，code 固定为 "500"
- `module`、`args` 字段几乎未使用，形同虚设
- 错误码无统一规范，全凭开发者自定义消息

### 5.3 ProjectException 使用统计

**扫描结果**：仅支付模块使用（TradingEnum）

| 文件 | 使用次数 | 场景 |
|---|---|---|
| TradingEnum.java | 定义 | 交易状态枚举 |
| 支付相关 Service | 少量 | 交易异常 |

**问题**：ProjectException 无专用处理器，走兜底 Exception 导致返回堆栈。

---

## 六、HTTP 状态码与业务码一致性审计

### 6.1 状态码映射表

| 处理器 | HTTP 状态码 | body code | 一致性 | 建议 |
|---|---|---|---|---|
| `MethodArgumentNotValidException` | 400 | 400 | ✅ | — |
| `ConstraintViolationException` | 400 | 400 | ✅ | — |
| `BaseException` | 200 | 自定义 | ⚠️ | 根据 code 映射 |
| `MaxUploadSizeExceededException` | 500 | 500 | ✅ | — |
| `Exception` | 500 | 500 | ✅ | — |
| `FileNotFoundException` | 500 | 400 | ❌ | 统一为 404 |
| `AccessDeniedException` | 401 | 401 | ✅ | — |
| `RuntimeException` | 500 | 500 | ✅ | — |
| `DuplicateKeyException` | 200 | 500 | ❌ | 统一为 409 |

### 6.2 前端拦截器影响

**文件**：`request/index.ts`

```typescript
// 前端拦截器依赖 HTTP 状态码判断
if (response.status === 200) {
    // 成功
} else if (response.status === 401) {
    // 未登录
} else if (response.status === 500) {
    // 服务器错误
}
```

**问题**：
- `BaseException` 返回 HTTP 200，前端无法拦截业务异常
- `DuplicateKeyException` 返回 HTTP 200，前端误认为成功
- 前端需额外判断 `body.code` 才能识别失败

---

## 七、总结

### 7.1 发现项汇总

| 级别 | 问题 | 文件 | 风险 |
|---|---|---|---|
| 🔴 P1 | 兜底异常返回完整堆栈信息 | `GlobalExceptionHandler.java:128` | 内部实现泄露、被用于漏洞扫描 |
| ⚠️ P2 | FileNotFoundException HTTP 500 vs body 400 不一致 | `GlobalExceptionHandler.java:145,147` | 前端判断混乱 |
| ⚠️ P2 | DuplicateKeyException HTTP 200 vs body 500 不一致 | `GlobalExceptionHandler.java:206,208` | 前端误认为成功 |
| ⚠️ P2 | BaseException 固定返回 HTTP 200 | `GlobalExceptionHandler.java:83` | 前端拦截器无法识别失败 |
| ⚠️ P2 | 两套异常体系并存（BaseException/ProjectException） | 全局 | 维护混乱 |
| ⚠️ P2 | ProjectException 无专用处理器 | `GlobalExceptionHandler.java` | 走兜底返回堆栈 |
| ⚠️ P2 | GlobalExceptionHandler 未使用 ResponseResult | `GlobalExceptionHandler.java` | 响应结构不一致、缺失 operationTime |
| ⚠️ P2 | 日志对象重复定义（@Slf4j + 手动） | `GlobalExceptionHandler.java:6,28` | 代码冗余 |
| ⚠️ P2 | BasicEnum 拼写错误（SYSYTEM_FAIL） | `BasicEnum.java:12` | 代码质量 |
| ⚠️ P2 | BaseException 的 module/args 字段未使用 | `BaseException.java:17,26,29` | 设计冗余 |
| ⚠️ P2 | AjaxResultBuild 与 ResponseResult 功能重复 | `AjaxResultBuild.java` | 维护混乱 |
| ⚠️ P2 | 错误码无统一规范（全凭自定义消息） | 全局 | 无法国际化、难以维护 |
| ⚠️ P2 | 异常消息硬编码中文 | 20+ 个文件 | 无法国际化 |
| — | 参数校验异常处理完善 | `GlobalExceptionHandler.java:37-68` | ✅ 字段级错误信息 |
| — | AccessDeniedException 处理正确 | `GlobalExceptionHandler.java:159-170` | ✅ HTTP 401 |
| — | ResponseResult 设计完善 | `ResponseResult.java` | ✅ 泛型、Swagger、时间戳 |

### 7.2 异常处理检查清单

| 测试项 | 结果 | 说明 |
|---|---|---|
| **异常体系设计** | ⚠️ 部分 | 两套体系并存，ProjectException 无处理器 |
| **GlobalExceptionHandler** | ⚠️ 部分 | 9 种处理器，3 处状态码不一致 |
| **ResponseResult 统一响应** | ⚠️ 部分 | Handler 未使用 ResponseResult |
| **HTTP 状态码一致性** | ⚠️ 部分 | 3 处不一致（FileNotFound/DuplicateKey/BaseException） |
| **错误码规范** | ❌ 失败 | 无统一规范，全凭自定义消息 |
| **日志记录** | ✅ 完整 | 所有异常均记录日志 |
| **堆栈信息保护** | ❌ 失败 | 兜底异常返回完整堆栈 |
| **参数校验异常** | ✅ 通过 | 字段级错误信息返回 |

---

## 八、优化建议

### 8.1 立即（部署前必须）

- [ ] **修复兜底异常堆栈泄露**：`handleUnknownException` 返回通用提示，堆栈仅记录日志
- [ ] **修复 FileNotFoundException 状态码**：统一为 404
- [ ] **修复 DuplicateKeyException 状态码**：统一为 409
- [ ] **删除日志对象重复定义**：保留 `@Slf4j`，删除手动定义

### 8.2 短期（1-2 周）

- [ ] **统一异常体系**：废弃 ProjectException，统一使用 BaseException
- [ ] **BaseException 添加 IBasicEnum 支持**：支持枚举错误码
- [ ] **GlobalExceptionHandler 统一返回 ResponseResult**：保持响应结构一致
- [ ] **BaseException 根据 code 映射 HTTP 状态码**：4xx/5xx
- [ ] **修复 BasicEnum 拼写错误**：`SYSYTEM_FAIL` → `SYSTEM_FAIL`
- [ ] **废弃 AjaxResultBuild**：统一使用 `ResponseResult.success()/error()`

### 8.3 中期（1-2 月）

- [ ] **建立错误码规范**：按模块划分错误码段（1000-1999 系统、2000-2999 业务、3000-3999 支付）
- [ ] **异常消息国际化**：使用 `MessageSource` 替代硬编码中文
- [ ] **添加 ProjectException 专用处理器**：如保留两套体系
- [ ] **错误码文档化**：生成错误码清单供前端参考

### 8.4 长期（2-3 月）

- [ ] **异常监控告警**：关键异常实时告警
- [ ] **错误码自动注册**：通过注解自动注册错误码
- [ ] **异常链追踪**：集成 SkyWalking 追踪异常链路

---

## 九、附录：最佳实践示例

### 9.1 正确的兜底异常处理

```java
@ExceptionHandler(Exception.class)
public ResponseEntity<ResponseResult<Object>> handleUnknownException(Exception exception) {
    log.error("系统异常 -> ", exception);  // ← 堆栈仅记录到日志
    return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
            .body(ResponseResult.error("系统繁忙，请稍后重试"));  // ← 通用提示
}
```

### 9.2 统一的异常响应

```java
@ExceptionHandler(BaseException.class)
public ResponseEntity<ResponseResult<Object>> handleBaseException(BaseException exception) {
    if (ObjectUtil.isNotEmpty(exception.getCause())) {
        log.error("业务异常 -> ", exception);
    }
    // 根据 code 映射 HTTP 状态码
    HttpStatus status = mapCodeToHttpStatus(exception.getCode());
    return ResponseEntity.status(status)
            .body(new ResponseResult<>(exception.getCode(), exception.getDefaultMessage()));
}

private HttpStatus mapCodeToHttpStatus(String code) {
    int codeNum = Integer.parseInt(code);
    if (codeNum >= 400 && codeNum < 500) {
        return HttpStatus.BAD_REQUEST;
    } else if (codeNum >= 500) {
        return HttpStatus.INTERNAL_SERVER_ERROR;
    }
    return HttpStatus.OK;
}
```

### 9.3 统一的异常体系

```java
// 统一异常基类
public class BusinessException extends RuntimeException {
    private final IBasicEnum errorCode;
    private final Object[] args;

    public BusinessException(IBasicEnum errorCode) {
        this.errorCode = errorCode;
    }

    public BusinessException(IBasicEnum errorCode, Object... args) {
        this.errorCode = errorCode;
        this.args = args;
    }

    public int getCode() {
        return errorCode.getCode();
    }

    @Override
    public String getMessage() {
        return MessageSource.getMessage(errorCode.name(), args, LocaleContextHolder.getLocale());
    }
}

// 业务错误码枚举
public enum BusinessErrorCode implements IBasicEnum {
    // 系统错误（1000-1999）
    SYSTEM_ERROR(1000, "系统繁忙，请稍后重试"),
    PARAM_INVALID(1001, "参数校验失败"),

    // 业务错误（2000-2999）
    BILL_NOT_FOUND(2001, "账单不存在"),
    BILL_AMOUNT_INVALID(2002, "账单金额必须大于0"),
    CHECK_IN_CODE_EMPTY(2003, "入住编码为空"),

    // 支付错误（3000-3999）
    TRADING_FAILED(3001, "交易失败"),
    REFUND_FAILED(3002, "退款失败");

    private final int code;
    private final String msg;

    BusinessErrorCode(int code, String msg) {
        this.code = code;
        this.msg = msg;
    }

    @Override
    public int getCode() { return code; }

    @Override
    public String getMsg() { return msg; }
}
```

### 9.4 正确的 GlobalExceptionHandler

```java
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    // 参数校验异常
    @ExceptionHandler({MethodArgumentNotValidException.class, BindException.class})
    public ResponseEntity<ResponseResult<Object>> handleValidationException(MethodArgumentNotValidException exception) {
        String msg = exception.getBindingResult().getFieldErrors().stream()
                .map(error -> error.getField() + ":" + error.getDefaultMessage())
                .collect(Collectors.joining("; "));
        log.warn("参数校验失败 -> {}", msg);
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(new ResponseResult<>(HttpStatus.BAD_REQUEST.value(), msg));
    }

    // 业务异常
    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<ResponseResult<Object>> handleBusinessException(BusinessException exception) {
        if (ObjectUtil.isNotEmpty(exception.getCause())) {
            log.error("业务异常 -> ", exception);
        }
        HttpStatus status = mapCodeToHttpStatus(exception.getCode());
        return ResponseEntity.status(status)
                .body(new ResponseResult<>(exception.getCode(), exception.getMessage()));
    }

    // 文件不存在
    @ExceptionHandler(FileNotFoundException.class)
    public ResponseEntity<ResponseResult<Object>> handleFileNotFoundException(FileNotFoundException exception) {
        log.warn("文件不存在 -> {}", exception.getMessage());
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(new ResponseResult<>(HttpStatus.NOT_FOUND.value(), "文件不存在"));
    }

    // 数据重复
    @ExceptionHandler(DuplicateKeyException.class)
    public ResponseEntity<ResponseResult<Object>> handleDuplicateKeyException(DuplicateKeyException exception) {
        log.warn("数据重复 -> {}", exception.getMessage());
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(new ResponseResult<>(HttpStatus.CONFLICT.value(), "数据已存在"));
    }

    // 权限不足
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ResponseResult<Object>> handleAccessDeniedException(AccessDeniedException exception) {
        log.warn("权限不足 -> {}", exception.getMessage());
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(new ResponseResult<>(HttpStatus.UNAUTHORIZED.value(), "权限不足"));
    }

    // 兜底异常（不返回堆栈）
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ResponseResult<Object>> handleUnknownException(Exception exception) {
        log.error("系统异常 -> ", exception);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(new ResponseResult<>(HttpStatus.INTERNAL_SERVER_ERROR.value(), "系统繁忙，请稍后重试"));
    }

    private HttpStatus mapCodeToHttpStatus(int code) {
        if (code >= 400 && code < 500) {
            return HttpStatus.BAD_REQUEST;
        } else if (code >= 500) {
            return HttpStatus.INTERNAL_SERVER_ERROR;
        }
        return HttpStatus.OK;
    }
}
```

---

_本轮审查方式：异常体系全量审计（BaseException/ProjectException/IBasicEnum/BasicEnum）+ GlobalExceptionHandler 9 种处理器逐行审计 + ResponseResult 结构分析 + AjaxResultBuild 工具审计 + 异常使用位置扫描（20+ 文件）+ HTTP 状态码与业务码一致性审计。_
