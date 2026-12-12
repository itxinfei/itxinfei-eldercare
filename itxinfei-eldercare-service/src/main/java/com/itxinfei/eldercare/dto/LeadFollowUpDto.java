package com.itxinfei.eldercare.dto;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

/**
 * 线索跟进入参（14.5.96 / FR-3.23.01）。
 *
 * @author itxinfei-eldercare
 */
@Data
@ApiModel("线索跟进入参")
public class LeadFollowUpDto {

    /** 跟进正文（可空，空则仅推进阶段） */
    @ApiModelProperty("跟进正文")
    private String content;

    /** 沟通渠道（可空） */
    @ApiModelProperty("沟通渠道")
    private String channel;

    /** 备注（可空） */
    @ApiModelProperty("备注")
    private String remark;
}
