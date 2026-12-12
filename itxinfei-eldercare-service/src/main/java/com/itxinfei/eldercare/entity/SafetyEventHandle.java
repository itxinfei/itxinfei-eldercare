package com.itxinfei.eldercare.entity;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 安全监测事件处置轨迹（14.5.115 / FR-3.30.04 F14）。
 * <p>
 * 接口每改变一次事件阶段（通知/转人/解除）均新增一行，
 * from_status/to_status 必须入表；只追加，不修改不删除。
 *
 * @author itxinfei-eldercare
 */
@Data
@ApiModel(value = "SafetyEventHandle对象", description = "安全监测事件处置轨迹")
public class SafetyEventHandle {

    @ApiModelProperty(value = "主键")
    private Long id;

    @ApiModelProperty(value = "事件ID")
    private Long eventId;

    @ApiModelProperty(value = "动作：NOTIFY通知/HANDLER_CHANGE转人/RESOLVE解除")
    private String action;

    @ApiModelProperty(value = "操作人ID")
    private Long operatorId;

    @ApiModelProperty(value = "操作人姓名")
    private String operatorName;

    @ApiModelProperty(value = "操作人角色")
    private String operatorRole;

    @ApiModelProperty(value = "变更前状态")
    private String fromStatus;

    @ApiModelProperty(value = "变更后状态")
    private String toStatus;

    @ApiModelProperty(value = "动作时刻")
    private LocalDateTime actionTime;

    @ApiModelProperty(value = "说明")
    private String remark;

    @ApiModelProperty(value = "创建时间")
    private LocalDateTime createTime;
}
