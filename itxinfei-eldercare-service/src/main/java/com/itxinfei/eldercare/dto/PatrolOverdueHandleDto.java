package com.itxinfei.eldercare.dto;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

/**
 * 巡查逾期处理入参（14.5.123 / FR-3.30.06）。
 *
 * @author itxinfei-eldercare
 */
@Data
@ApiModel("巡查逾期处理入参")
public class PatrolOverdueHandleDto {

    @ApiModelProperty("处理说明")
    private String handleRemark;
}
