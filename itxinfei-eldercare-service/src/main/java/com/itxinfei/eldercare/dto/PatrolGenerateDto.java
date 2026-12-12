package com.itxinfei.eldercare.dto;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.time.LocalDate;

/**
 * 巡查计划生成入参（14.5.123 / FR-3.30.06）。
 *
 * @author itxinfei-eldercare
 */
@Data
@ApiModel("巡查计划生成入参")
public class PatrolGenerateDto {

    @ApiModelProperty(value = "班次日期", required = true)
    private LocalDate shiftDate;

    @ApiModelProperty("班次：DAY白班/NIGHT夜班；不传则两个班次都生成")
    private String shiftCode;
}
