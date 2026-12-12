package com.itxinfei.eldercare.dto;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

/**
 * 配备校验表单（14.5.119 / FR-3.30.05）。
 * <p>
 * careLevel 支持两种写法：等级 code（ABLE/MILD/MODERATE/MODERATE_SEVERE/SEVERE）
 * 或 nursing_level.name（能力完好/轻度失能/中度失能/中重度失能/重度失能）。
 *
 * @author itxinfei-eldercare
 */
@Data
@ApiModel(value = "StaffingCheckDto", description = "配备校验表单")
public class StaffingCheckDto {

    @ApiModelProperty(value = "护理等级（code 或等级名）", required = true)
    private String careLevel;

    @ApiModelProperty(value = "该等级老人数", required = true)
    private Integer elderCount;

    @ApiModelProperty(value = "实际在岗护理员数（缺省 0）")
    private Integer careCount;

    @ApiModelProperty(value = "班次ID（FR-3.24.01 落地后传入）")
    private Long shiftId;

    @ApiModelProperty(value = "班次日期（yyyy-MM-dd）")
    private String shiftDate;

    @ApiModelProperty(value = "班次编码（如 DAY/NIGHT）")
    private String shiftCode;

    @ApiModelProperty(value = "班次名称")
    private String shiftName;

    @ApiModelProperty(value = "备注")
    private String remark;
}
