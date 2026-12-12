package com.itxinfei.eldercare.exception;

import cn.hutool.core.exceptions.ExceptionUtil;
import cn.hutool.core.map.MapUtil;
import cn.hutool.core.util.ObjectUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import java.io.FileNotFoundException;
import java.nio.file.AccessDeniedException;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /**
     * 处理 @Validated / @Valid 触发的请求体参数校验失败（含 Form 绑定 BindException）。
     * 返回 HTTP 400 与字段级错误信息，避免落入兜底 Exception 处理器泄露内部堆栈。
     *
     * @param exception 方法参数校验异常
     * @return 响应数据，包含错误代码与字段错误消息
     */
    @ExceptionHandler({MethodArgumentNotValidException.class, BindException.class})
    public ResponseEntity<Object> handleMethodArgumentNotValidException(MethodArgumentNotValidException exception) {
        String msg = exception.getBindingResult().getFieldErrors().stream()
                .map(error -> error.getField() + ":" + error.getDefaultMessage())
                .collect(Collectors.joining("; "));
        log.warn("请求参数校验失败 -> {}", msg);
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(MapUtil.<String, Object>builder()
                        .put("code", HttpStatus.BAD_REQUEST.value())
                        .put("msg", msg)
                        .build());
    }

    /**
     * 处理方法级 @Validated 约束（如 Controller 方法参数上的 @NotBlank 等）校验失败。
     * 返回 HTTP 400 与约束违反信息。
     *
     * @param exception 约束违反异常
     * @return 响应数据，包含错误代码与约束错误消息
     */
    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<Object> handleConstraintViolationException(ConstraintViolationException exception) {
        String msg = exception.getConstraintViolations().stream()
                .map(ConstraintViolation::getMessage)
                .collect(Collectors.joining("; "));
        log.warn("方法参数约束校验失败 -> {}", msg);
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(MapUtil.<String, Object>builder()
                        .put("code", HttpStatus.BAD_REQUEST.value())
                        .put("msg", msg)
                        .build());
    }

    /**
     * 处理自定义异常BaseException。
     * 返回自定义异常中的错误代码和错误消息。
     *
     * @param exception 自定义异常
     * @return 响应数据，包含错误代码和错误消息
     */
    @ExceptionHandler(BaseException.class)
    public ResponseEntity<Object> handleBaseException(BaseException exception) {

        if (ObjectUtil.isNotEmpty(exception.getCause())) {
            log.error("自定义异常处理 -> ", exception);
        }
        return ResponseEntity.ok(MapUtil.<String, Object>builder()
                .put("code", exception.getCode())
                .put("msg", exception.getDefaultMessage())
                .build());
    }

    /**
     * 处理文件上传超过最大限制异常。
     * 返回HTTP响应状态码500，包含错误代码和错误消息。
     *
     * @param exception 文件上传异常
     * @return 响应数据，包含错误代码和错误消息
     */
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<Object> handleMaxUploadSizeExceededException(MaxUploadSizeExceededException exception) {

        if (ObjectUtil.isNotEmpty(exception.getCause())) {
            log.error("文件上传超过最大限制异常 -> ", exception);
        }

        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(MapUtil.<String, Object>builder()
                        .put("code", HttpStatus.INTERNAL_SERVER_ERROR.value())
                        .put("msg", "上传图片大小不能超过5M，格式需为jpg、png、gif")
                        .build());
    }

    /**
     * 处理其他未知异常。
     * 返回HTTP响应状态码500，包含错误代码和通用错误信息。
     *
     * @param exception 未知异常
     * @return 响应数据，包含错误代码和通用错误信息
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<Object> handleUnknownException(Exception exception) {

        // 修改点：原实现仅当异常存在 cause 才记录日志，导致 NullPointerException 等
        // 无 cause 的异常完全不落日志、线上无从排障。未知异常一律记录完整堆栈（仅服务端日志，不返回前端）。
        log.error("其他未知异常 -> ", exception);

        // 修改点：原实现将完整堆栈 ExceptionUtil.stacktraceToString(exception) 返回给前端，
        // 泄露内部类名/方法名/SQL/文件路径等敏感信息，被用于漏洞扫描。
        // 改为仅记录日志、返回通用错误信息（具体排查依赖服务端日志）。
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(MapUtil.<String, Object>builder()
                        .put("code", HttpStatus.INTERNAL_SERVER_ERROR.value())
                        .put("msg", "系统繁忙，请稍后重试")
                        .build());
    }

    /**
     * 处理FileNotFoundException异常。
     * 返回HTTP响应状态码400，包含错误代码和错误消息。
     *
     * @param exception 文件未找到异常
     * @return 响应数据，包含错误代码和错误消息
     */
    @ExceptionHandler(FileNotFoundException.class)
    public ResponseEntity<Object> handleFileNotFoundException(FileNotFoundException exception) {

        if (ObjectUtil.isNotEmpty(exception.getCause())) {
            log.error("文件不存在 -> ", exception);
        }
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(MapUtil.<String, Object>builder()
                        .put("code", HttpStatus.BAD_REQUEST.value())
                        .put("msg", exception.getMessage())
                        .build());
    }

    /**
     * 处理没有权限访问接口异常。
     * 返回HTTP响应状态码401，包含错误代码和错误消息。
     *
     * @param exception 权限访问异常
     * @return 响应数据，包含错误代码和错误消息
     */
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<Object> handleAccessDeniedException(AccessDeniedException exception) {

        if (ObjectUtil.isNotEmpty(exception.getCause())) {
            log.error("没有权限访问接口异常 -> ", exception);
        }
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(MapUtil.<String, Object>builder()
                        .put("code", HttpStatus.UNAUTHORIZED.value())
                        .put("msg", "没有权限访问接口")
                        .build());
    }

    /**
     * 处理运行时异常。
     * 返回HTTP响应状态码500，包含错误代码和错误消息。
     *
     * @param exception 运行时异常
     * @return 响应数据，包含错误代码和错误消息
     */
    @ExceptionHandler(RuntimeException.class)
    public ResponseEntity<Object> handleRuntimeException(RuntimeException exception) {

        if (ObjectUtil.isNotEmpty(exception.getCause())) {
            log.error("其他未知异常 -> ", exception);
        }

        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(MapUtil.<String, Object>builder()
                        .put("code", HttpStatus.INTERNAL_SERVER_ERROR.value())
                        .put("msg", exception.getMessage())
                        .build());
    }

    /**
     * 处理key重复异常。
     * 返回HTTP响应状态码200，包含错误代码和错误消息。
     *
     * @param exception key重复异常
     * @return 响应数据，包含错误代码和错误消息
     */
    @ExceptionHandler(DuplicateKeyException.class)
    public ResponseEntity<Object> handleDuplicateKeyException(DuplicateKeyException exception) {

        if (ObjectUtil.isNotEmpty(exception.getCause())) {
            log.error("其他未知异常 -> ", exception);
        }
        return ResponseEntity.status(HttpStatus.OK)
                .body(MapUtil.<String, Object>builder()
                        .put("code", HttpStatus.INTERNAL_SERVER_ERROR.value())
                        .put("msg", "操作失败，数据重复")
                        .build());
    }
}
