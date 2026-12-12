package com.itxinfei.eldercare.dto;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 安全事件上报表单（14.5.115 / FR-3.30.04）。
 * <p>
 * 由 IoT 平台或模拟端点调用；eventType 必填，occurTime 缺省取服务端当前时刻。
 *
 * @author itxinfei-eldercare
 */
@Data
@ApiModel(value = "SafetyEventReportDto", description = "安全事件上报表单")
public class SafetyEventReportDto {

    @ApiModelProperty(value = "设备ID（FR-3.12；一键呼救可不传）")
    private Long deviceId;

    @ApiModelProperty(value = "设备名称（冗余展示）")
    private String deviceName;

    @ApiModelProperty(value = "关联老人ID（一键呼救建议传）")
    private Long elderId;

    @ApiModelProperty(value = "关联老人姓名")
    private String elderName;

    @ApiModelProperty(value = "事件类型：FALL/OFF_BED/WANDER/SOS/CUSTOM", required = true)
    private String eventType;

    @ApiModelProperty(value = "触发时刻（缺省为服务端当前时刻）")
    private LocalDateTime occurTime;

    @ApiModelProperty(value = "触发时刻快照URL")
    private String snapshotUrl;

    @ApiModelProperty(value = "备注")
    private String remark;
}
