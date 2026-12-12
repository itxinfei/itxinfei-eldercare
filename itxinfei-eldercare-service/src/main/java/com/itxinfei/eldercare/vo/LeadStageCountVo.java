package com.itxinfei.eldercare.vo;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

/**
 * 漏斗阶段计数项（14.5.96 / FR-3.23.01）。
 *
 * @author itxinfei-eldercare
 */
@Data
@ApiModel("漏斗阶段计数项")
public class LeadStageCountVo {

    /** 阶段码 */
    @ApiModelProperty("阶段码")
    private Integer stage;

    /** 阶段名 */
    @ApiModelProperty("阶段名")
    private String stageName;

    /** 该阶段线索数 */
    @ApiModelProperty("该阶段线索数")
    private Long count;
}
