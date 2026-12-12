package com.itxinfei.eldercare.dto;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

/**
 * 责任认定入参（14.5.99 / FR-3.25.02）。建议值待 Q-194/Q-195。
 *
 * @author itxinfei-eldercare
 */
@Data
@ApiModel("责任认定入参")
public class AccountabilityDto {

    @ApiModelProperty(value = "事故ID", required = true)
    private Long incidentId;

    @ApiModelProperty(value = "责任主体类型（字典 incident_liable_party）", required = true)
    private String liablePartyType;

    @ApiModelProperty("责任主体ID（按类型指向 sys_user/岗位/部门）")
    private Long liablePartyId;

    @ApiModelProperty(value = "认定说明", required = true)
    private String accountability;

    @ApiModelProperty("备注")
    private String remark;
}
