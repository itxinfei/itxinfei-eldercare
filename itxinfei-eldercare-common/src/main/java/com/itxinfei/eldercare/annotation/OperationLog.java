package com.itxinfei.eldercare.annotation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 操作日志注解（FR-3.22.01 / 14.5.92）
 *
 * <p>标注在 Controller 写方法上，由 {@code OperationLogAspect} 环绕采集：
 * 记录操作人、模块、动作、目标主键、入参/返回快照（脱敏）、结果与请求信息。
 * 口径拍板：同步写入 + try-catch 隔离（日志失败不阻断主业务），敏感字段脱敏。
 * 其余（记录范围/留存期/防篡改/权限）为建议值，待业务确认 Q-177/Q-178。
 *
 * @author itxinfei-eldercare
 */
@Documented
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface OperationLog {

    /**
     * 业务模块名，如「物资管理」
     */
    String module();

    /**
     * 动作描述，如「修改物资单价」
     */
    String operation();
}
