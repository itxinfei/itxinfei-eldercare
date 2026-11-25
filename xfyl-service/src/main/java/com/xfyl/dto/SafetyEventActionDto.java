package com.xfyl.dto;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

/**
 * 安全事件处置表单（14.5.115 / FR-3.30.04 F12/F14）。
 * <p>
 * action=1 转人（handler/handlerRole）；action=2 解除（result 必填，误报须有依据）。
 *
 * @author xfyl
 */
@Data
@ApiModel(value = "SafetyEventActionDto", description = "安全事件处置表单")
public class SafetyEventActionDto {

    @ApiModelProperty(value = "动作：1转人 / 2解除", required = true)
    private Integer action;

    @ApiModelProperty(value = "处置人姓名（转人时必填）")
    private String handler;

    @ApiModelProperty(value = "处置人角色")
    private String handlerRole;

    @ApiModelProperty(value = "解除结果说明（解除时必填）")
    private String result;

    @ApiModelProperty(value = "备注")
    private String remark;
}
