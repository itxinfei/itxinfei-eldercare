package com.itxinfei.eldercare.vo;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

/**
 * 配备阈值条目 VO（14.5.119 / FR-3.30.05；页面展示当前配置与来源）。
 *
 * @author itxinfei-eldercare
 */
@Data
@ApiModel(value = "StaffingThresholdVo", description = "配备阈值条目")
public class StaffingThresholdVo {

    @ApiModelProperty(value = "规则键 staffing.threshold.{code}")
    private String ruleCode;

    @ApiModelProperty(value = "护理等级code")
    private String careLevelCode;

    @ApiModelProperty(value = "护理等级名称")
    private String careLevelName;

    @ApiModelProperty(value = "阈值：每护理员负责老人数上限（未启用/未配置为空）")
    private Integer maxEldersPerCaregiver;

    @ApiModelProperty(value = "比例描述（如 1:15）")
    private String ratioDesc;

    @ApiModelProperty(value = "备注（含 [占位:配备比例] 与 Q-231 提示）")
    private String remark;

    @ApiModelProperty(value = "是否已配置且启用")
    private Boolean enabled;
}
