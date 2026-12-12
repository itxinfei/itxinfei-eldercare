package com.itxinfei.eldercare.entity;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

/**
 * 安全监测事件库（14.5.115 / FR-3.30.04）。
 * <p>
 * 事件由外部/模拟端点 POST /safety-event/report 上报（硬件识别不在本期）；
 * 分级映射、去重窗口、接收类型均走 rule_config_suggested（Q-235 待确认）。
 * 原始记录不可删除（F12），仅通过状态置为 INVALID 作废。
 *
 * @author itxinfei-eldercare
 */
@Data
@ApiModel(value = "SafetyEvent对象", description = "安全监测事件")
public class SafetyEvent {

    @ApiModelProperty(value = "主键")
    private Long id;

    @ApiModelProperty(value = "事件编号")
    private String eventNo;

    @ApiModelProperty(value = "设备ID（FR-3.12；一键呼救可为空）")
    private Long deviceId;

    @ApiModelProperty(value = "设备名称")
    private String deviceName;

    @ApiModelProperty(value = "关联老人ID")
    private Long elderId;

    @ApiModelProperty(value = "关联老人姓名")
    private String elderName;

    @ApiModelProperty(value = "事件类型：FALL/OFF_BED/WANDER/SOS/CUSTOM")
    private String eventType;

    @ApiModelProperty(value = "去重主体：D:设备ID 或 E:老人ID（内部使用）")
    private String dedupSubject;

    @ApiModelProperty(value = "分级：P1/P2/P3")
    private String level;

    @ApiModelProperty(value = "状态：CREATED/NOTIFIED/HANDLING/RESOLVED/INVALID")
    private String status;

    @ApiModelProperty(value = "触发时刻快照URL（留痕）")
    private String snapshotUrl;

    @ApiModelProperty(value = "通知时间（留痕，无外部通道）")
    private LocalDateTime notifyTime;

    @ApiModelProperty(value = "通知状态：SUCCESS/FAIL（留痕）")
    private String notifyStatus;

    @ApiModelProperty(value = "首次触发时刻")
    private LocalDateTime occurTime;

    @ApiModelProperty(value = "解除时刻")
    private LocalDateTime resolveTime;

    @ApiModelProperty(value = "备注")
    private String remark;

    @ApiModelProperty(value = "创建时间")
    private LocalDateTime createTime;

    @ApiModelProperty(value = "更新时间")
    private LocalDateTime updateTime;

    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @ApiModelProperty(value = "查询条件：起始时刻（occur_time >=）", hidden = true)
    private LocalDateTime startTime;

    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @ApiModelProperty(value = "查询条件：结束时刻（occur_time <=）", hidden = true)
    private LocalDateTime endTime;
}
