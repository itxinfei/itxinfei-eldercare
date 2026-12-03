package com.itxinfei.xfyl.dto;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

/**
 * 事故节点推进入参（14.5.98 / FR-3.25.01）。
 *
 * @author xfyl
 */
@Data
@ApiModel("事故处理意见入参")
public class IncidentNodeDto {

    @ApiModelProperty("处理意见")
    private String opinion;
}
