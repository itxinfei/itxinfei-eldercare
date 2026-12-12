package com.itxinfei.eldercare.dto;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

/**
 * 排班入参（14.5.100 / FR-3.24.01）。
 *
 * @author itxinfei-eldercare
 */
@Data
@ApiModel("排班入参")
public class ShiftSaveDto {

    @ApiModelProperty("主键（新增可空）")
    private Long id;

    @ApiModelProperty(value = "员工ID", required = true)
    private Long staffId;

    @ApiModelProperty(value = "班次日期 yyyy-MM-dd", required = true)
    private String shiftDate;

    @ApiModelProperty(value = "班次（字典 hr_shift）", required = true)
    private String shiftCode;

    @ApiModelProperty("备注")
    private String remark;
}
