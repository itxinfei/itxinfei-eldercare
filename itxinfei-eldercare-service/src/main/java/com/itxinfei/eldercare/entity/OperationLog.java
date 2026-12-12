package com.itxinfei.eldercare.entity;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

/**
 * 操作日志（表 operation_log_suggested，FR-3.22.01 / 14.5.92）
 *
 * <p>口径拍板（2026-11-25）：rec_all（操作日志+登录日志都做）、两表 *_suggested、
 * AOP 注解采集、同步写入 + try-catch 隔离、敏感字段脱敏。
 * 其余字段/记录范围/留存期/防篡改/权限为建议值，待业务确认 Q-177/Q-178。
 *
 * <p>追加只读：无 del_flag，不提供删除/修改入口。
 *
 * @author itxinfei-eldercare
 */
@Data
@ApiModel(description = "操作日志")
public class OperationLog {

    @ApiModelProperty(value = "主键")
    private Long id;

    @ApiModelProperty(value = "操作人 id")
    private Long operatorId;

    @ApiModelProperty(value = "操作人账号/昵称")
    private String operatorName;

    @ApiModelProperty(value = "业务模块（如 物资管理）")
    private String module;

    @ApiModelProperty(value = "动作描述（如 修改物资单价）")
    private String operation;

    @ApiModelProperty(value = "数据主键")
    private String targetId;

    @ApiModelProperty(value = "变更前 JSON 快照（脱敏）")
    private String beforeValue;

    @ApiModelProperty(value = "变更后 JSON 快照（脱敏）")
    private String afterValue;

    @ApiModelProperty(value = "结果：0 成功 / 1 失败")
    private Integer result;

    @ApiModelProperty(value = "失败原因")
    private String errorMsg;

    @ApiModelProperty(value = "请求 URI")
    private String requestUri;

    @ApiModelProperty(value = "请求方法")
    private String requestMethod;

    @ApiModelProperty(value = "来源 IP")
    private String ip;

    @ApiModelProperty(value = "操作时间")
    private LocalDateTime operateTime;

    /** 查询条件：起始时间（不映射列） */
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @ApiModelProperty(hidden = true)
    private LocalDateTime startTime;

    /** 查询条件：结束时间（不映射列） */
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @ApiModelProperty(hidden = true)
    private LocalDateTime endTime;
}
