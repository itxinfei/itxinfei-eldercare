package com.itxinfei.eldercare.aspect;

import cn.hutool.json.JSONUtil;
import com.alibaba.fastjson.JSON;
import com.itxinfei.eldercare.base.BaseDto;
import com.itxinfei.eldercare.base.BaseEntity;
import com.itxinfei.eldercare.base.ResponseResult;
import com.itxinfei.eldercare.entity.OperationLog;
import com.itxinfei.eldercare.exception.BaseException;
import com.itxinfei.eldercare.service.OperationLogService;
import com.itxinfei.eldercare.utils.MaskUtil;
import com.itxinfei.eldercare.utils.UserThreadLocal;
import com.itxinfei.eldercare.vo.UserVo;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Pointcut;
import org.aspectj.lang.reflect.MethodSignature;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;
import java.time.LocalDateTime;

/**
 * 操作日志切面（FR-3.22.01 / 14.5.92）
 *
 * <p>口径拍板：AOP 注解采集、同步写入 + try-catch 隔离（日志失败不阻断主业务）、敏感字段脱敏。
 * 记录内容：操作人（登录态）、模块/动作（注解声明）、目标主键（入参或返回实体 id）、
 * 入参/返回值 JSON 快照（脱敏后，截断）、结果 0 成功/1 失败、请求 URI/方法/IP/UA。
 *
 * @author itxinfei-eldercare
 */
@Aspect
@Component
public class OperationLogAspect {

    private static final Logger log = LoggerFactory.getLogger(OperationLogAspect.class);

    /** 快照入库长度上限，超出截断（TEXT 列容量大，防超大对象打爆行与网络） */
    private static final int MAX_SNAPSHOT_LENGTH = 4000;
    private static final int MAX_ERROR_LENGTH = 500;

    @Resource
    private OperationLogService operationLogService;

    @Pointcut("@annotation(com.itxinfei.eldercare.annotation.OperationLog)")
    public void operationLogPointCut() {
    }

    @Around("operationLogPointCut()")
    public Object around(ProceedingJoinPoint joinPoint) throws Throwable {
        com.itxinfei.eldercare.annotation.OperationLog annotation = getAnnotation(joinPoint);
        if (annotation == null) {
            return joinPoint.proceed();
        }
        Object result = null;
        Throwable error = null;
        try {
            result = joinPoint.proceed();
            return result;
        } catch (Throwable t) {
            error = t;
            throw t;
        } finally {
            // 整段兜底：日志写入失败绝不影响主业务（sync_safe 口径）
            try {
                saveLog(joinPoint, annotation, result, error);
            } catch (Exception e) {
                log.warn("操作日志写入失败，已忽略: {}.{}",
                        joinPoint.getSignature().getDeclaringTypeName(),
                        joinPoint.getSignature().getName(), e);
            }
        }
    }

    private void saveLog(ProceedingJoinPoint joinPoint, com.itxinfei.eldercare.annotation.OperationLog annotation,
                         Object result, Throwable error) {
        OperationLog entity = new OperationLog();
        entity.setModule(annotation.module());
        entity.setOperation(annotation.operation());
        entity.setOperateTime(LocalDateTime.now());
        entity.setResult(error == null ? 0 : 1);
        if (error != null) {
            entity.setErrorMsg(resolveErrorMessage(error));
        }

        fillOperator(entity);
        entity.setTargetId(extractTargetId(joinPoint.getArgs(), result));
        entity.setBeforeValue(truncate(MaskUtil.maskJson(safeArgsJson(joinPoint.getArgs())), MAX_SNAPSHOT_LENGTH));
        entity.setAfterValue(truncate(MaskUtil.maskJson(safeResultJson(result)), MAX_SNAPSHOT_LENGTH));
        fillRequest(entity);

        operationLogService.save(entity);
    }

    /**
     * 失败原因提取：BaseException 未调 super(message)，getMessage() 恒为 null，
     * 实际文案在 defaultMessage；依次降级为 getMessage()、异常类名，保证日志可读。
     */
    private String resolveErrorMessage(Throwable error) {
        String msg = null;
        if (error instanceof BaseException) {
            msg = ((BaseException) error).getDefaultMessage();
        }
        if (msg == null || msg.isEmpty()) {
            msg = error.getMessage();
        }
        if (msg == null || msg.isEmpty()) {
            msg = error.getClass().getSimpleName();
        }
        return truncate(MaskUtil.maskPlaintext(msg), MAX_ERROR_LENGTH);
    }

    /**
     * 操作人：从登录态 subject 解析；解析失败则匿名（不阻断）
     */
    private void fillOperator(OperationLog entity) {
        try {
            String subject = UserThreadLocal.getSubject();
            if (subject == null || subject.isEmpty()) {
                return;
            }
            UserVo userVo = JSONUtil.toBean(subject, UserVo.class);
            if (userVo == null) {
                return;
            }
            entity.setOperatorId(userVo.getId());
            entity.setOperatorName(userVo.getNickName() != null && !userVo.getNickName().isEmpty()
                    ? userVo.getNickName() : userVo.getUsername());
        } catch (Exception e) {
            log.warn("操作日志解析操作人失败，已忽略", e);
        }
    }

    /**
     * 目标主键：优先取入参实体的 id（修改/删除），其次取返回体 data 的 id（新增）。
     */
    private String extractTargetId(Object[] args, Object result) {
        try {
            if (args != null) {
                for (Object arg : args) {
                    Long id = idOf(arg);
                    if (id != null) {
                        return String.valueOf(id);
                    }
                }
            }
            if (result instanceof ResponseResult) {
                Object data = ((ResponseResult<?>) result).getData();
                Long id = idOf(data);
                if (id != null) {
                    return String.valueOf(id);
                }
            }
        } catch (Exception e) {
            log.warn("操作日志提取目标主键失败，已忽略", e);
        }
        return null;
    }

    private Long idOf(Object obj) {
        if (obj instanceof BaseEntity) {
            return ((BaseEntity) obj).getId();
        }
        if (obj instanceof BaseDto) {
            return ((BaseDto) obj).getId();
        }
        return null;
    }

    /**
     * 入参序列化：不可序列化对象（request/response/流/文件）以类名占位，避免序列化异常
     */
    private String safeArgsJson(Object[] args) {
        if (args == null || args.length == 0) {
            return null;
        }
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < args.length; i++) {
            if (i > 0) {
                sb.append(",");
            }
            Object arg = args[i];
            if (arg == null || isUnserializable(arg)) {
                sb.append(JSON.toJSONString(arg == null ? null : arg.getClass().getSimpleName()));
            } else {
                try {
                    sb.append(JSON.toJSONString(arg));
                } catch (Exception e) {
                    sb.append("\"").append(arg.getClass().getSimpleName()).append("\"");
                }
            }
        }
        return sb.append("]").toString();
    }

    private boolean isUnserializable(Object arg) {
        return arg instanceof HttpServletRequest
                || arg instanceof HttpServletResponse
                || arg instanceof MultipartFile
                || arg instanceof InputStream;
    }

    /**
     * 返回值序列化：ResponseResult 只取 data（外层 code/msg 无审计价值，且减小体积）
     */
    private String safeResultJson(Object result) {
        if (result == null) {
            return null;
        }
        Object target = result;
        if (result instanceof ResponseResult) {
            target = ((ResponseResult<?>) result).getData();
        }
        if (target == null) {
            return null;
        }
        try {
            return JSON.toJSONString(target);
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * 请求信息：URI/方法/IP/UA（RequestContextHolder，非 Web 线程调用时为空属正常）
     */
    private void fillRequest(OperationLog entity) {
        try {
            ServletRequestAttributes attributes =
                    (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
            if (attributes == null) {
                return;
            }
            HttpServletRequest request = attributes.getRequest();
            entity.setRequestUri(request.getRequestURI());
            entity.setRequestMethod(request.getMethod());
            entity.setIp(clientIp(request));
        } catch (Exception e) {
            log.warn("操作日志提取请求信息失败，已忽略", e);
        }
    }

    /** 来源 IP：优先 x-forwarded-for 首个，其次 remoteAddr（建议值待 Q-177） */
    private String clientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("x-forwarded-for");
        if (forwarded != null && !forwarded.isEmpty()) {
            return truncate(forwarded.split(",")[0].trim(), 64);
        }
        return truncate(request.getRemoteAddr(), 64);
    }

    private com.itxinfei.eldercare.annotation.OperationLog getAnnotation(JoinPoint joinPoint) {
        MethodSignature signature = (MethodSignature) joinPoint.getSignature();
        return signature.getMethod().getAnnotation(com.itxinfei.eldercare.annotation.OperationLog.class);
    }

    private String truncate(String value, int max) {
        if (value == null) {
            return null;
        }
        return value.length() <= max ? value : value.substring(0, max);
    }
}
