package com.itxinfei.eldercare.dto;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

/**
 * 巡查执行留痕入参（14.5.123 / FR-3.30.06）。
 *
 * @author itxinfei-eldercare
 */
@Data
@ApiModel("巡查执行留痕入参")
public class PatrolRecordSaveDto {

    @ApiModelProperty(value = "巡查计划ID", required = true)
    private Long planId;

    @ApiModelProperty("证据附件索引（OSS key，多个用英文逗号分隔）")
    private String evidence;

    @ApiModelProperty("备注")
    private String remark;
}
