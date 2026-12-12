package com.itxinfei.eldercare.entity;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 登录日志（表 login_log_suggested，FR-3.22.02 / 14.5.93）
 *
 * <p>事件枚举（建议值，待 Q-179）：0 登录成功 / 1 登录失败 / 2 登出。
 * 埋点：LoginServiceImpl 登录成功/失败与登出，try-catch 隔离，失败原因不含明文口令。
 * 追加只读：无 del_flag，不提供删除/修改入口。
 *
 * @author itxinfei-eldercare
 */
@Data
@ApiModel(description = "登录日志")
public class LoginLog {

    @ApiModelProperty(value = "主键")
    private Long id;

    @ApiModelProperty(value = "登录账号")
    private String username;

    @ApiModelProperty(value = "事件：0 登录成功 / 1 登录失败 / 2 登出")
    private Integer eventType;

    @ApiModelProperty(value = "来源 IP")
    private String ip;

    @ApiModelProperty(value = "终端/浏览器 UA")
    private String userAgent;

    @ApiModelProperty(value = "失败原因（不含明文口令）")
    private String failReason;

    @ApiModelProperty(value = "事件时间")
    private LocalDateTime loginTime;

    /** 查询条件：起始时间（不映射列） */
    @ApiModelProperty(hidden = true)
    private LocalDateTime startTime;

    /** 查询条件：结束时间（不映射列） */
    @ApiModelProperty(hidden = true)
    private LocalDateTime endTime;
}
