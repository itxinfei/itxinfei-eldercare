package com.itxinfei.eldercare.dto;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

/**
 * 线索阶段变更入参（14.5.96 / FR-3.23.01）。
 * <p>
 * 目标阶段取值 0～5，合法性由 LeadStage#canTransitTo 校验（建议值待 Q-188）。
 *
 * @author itxinfei-eldercare
 */
@Data
@ApiModel("线索阶段变更入参")
public class LeadStageDto {

    /** 目标阶段：0新线索/1已联系/2意向/3到访/4转化/5已关闭 */
    @ApiModelProperty(value = "目标阶段：0新线索/1已联系/2意向/3到访/4转化/5已关闭", required = true)
    private Integer stage;
}
