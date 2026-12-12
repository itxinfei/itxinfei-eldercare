package com.itxinfei.eldercare.dto;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

/**
 * 培训记录入参（14.5.101 / FR-3.24.02）。
 *
 * @author itxinfei-eldercare
 */
@Data
@ApiModel("培训记录入参")
public class TrainingRecordSaveDto {

    @ApiModelProperty("主键（新增可空）")
    private Long id;

    @ApiModelProperty(value = "培训计划ID", required = true)
    private Long planId;

    @ApiModelProperty(value = "员工ID", required = true)
    private Long staffId;

    @ApiModelProperty("参训状态：JOIN参加/ABSENT缺席，默认 JOIN")
    private String attendance;

    @ApiModelProperty("培训证书编号")
    private String certificateNo;

    @ApiModelProperty("备注")
    private String remark;
}
