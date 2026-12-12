package com.itxinfei.eldercare.dto;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import jakarta.validation.constraints.NotBlank;

/**
 * 运营规则配置入参
 *
 * @author itxinfei-eldercare
 */
@Data
@ApiModel(description = "运营规则配置入参")
public class OpsRuleConfigDto {

    @ApiModelProperty(value = "主键（新增为空）")
    private Long id;

    @NotBlank(message = "规则键不能为空")
    @ApiModelProperty(value = "规则键", required = true)
    private String ruleCode;

    @NotBlank(message = "规则名称不能为空")
    @ApiModelProperty(value = "规则名称", required = true)
    private String ruleName;

    @NotBlank(message = "规则类型不能为空")
    @ApiModelProperty(value = "规则类型：price/discount/level-map/approval/data-scope", required = true)
    private String ruleType;

    @NotBlank(message = "规则值不能为空")
    @ApiModelProperty(value = "规则值（JSON）", required = true)
    private String ruleValue;

    @ApiModelProperty(value = "生效范围：global/dept/elder")
    private String effectiveScope = "global";

    @ApiModelProperty(value = "状态：0 启用 / 1 停用")
    private String status = "0";

    @NotBlank(message = "变更原因不能为空")
    @ApiModelProperty(value = "变更原因（高风险规则必填，写入审计）", required = true)
    private String reason;
}
