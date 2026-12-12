package com.itxinfei.eldercare.vo;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

/**
 * 安全事件上报结果 VO（14.5.115 / FR-3.30.04 F14 幂等）
 *
 * @author itxinfei-eldercare
 */
@Data
@ApiModel(value = "SafetyEventReportVo", description = "安全事件上报结果")
public class SafetyEventReportVo {

    @ApiModelProperty(value = "事件ID（窗口内重复上报时为既有事件ID）")
    private Long id;

    @ApiModelProperty(value = "事件编号")
    private String eventNo;

    @ApiModelProperty(value = "是否窗口内重复上报（true 表示幂等返回既有事件）")
    private Boolean duplicated;

    @ApiModelProperty(value = "事件分级（P1/P2/P3，缺失映射兜底 P3，Q-235 待确认）")
    private String level;

    @ApiModelProperty(value = "事件状态（NOTIFIED/HANDLING/RESOLVED/INVALID）")
    private String status;

    @ApiModelProperty(value = "提示信息")
    private String message;
}
