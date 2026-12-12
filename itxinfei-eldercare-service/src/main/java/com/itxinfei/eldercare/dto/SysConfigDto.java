package com.itxinfei.eldercare.dto;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import jakarta.validation.constraints.NotBlank;

/**
 * 系统参数入参（14.5.91）
 *
 * @author itxinfei-eldercare
 */
@Data
@ApiModel(description = "系统参数入参")
public class SysConfigDto {

    @ApiModelProperty(value = "主键（新增为空）")
    private Long id;

    @NotBlank(message = "参数键不能为空")
    @ApiModelProperty(value = "参数键，如 system.name", required = true)
    private String configKey;

    @ApiModelProperty(value = "参数值")
    private String configValue;

    @NotBlank(message = "参数名称不能为空")
    @ApiModelProperty(value = "参数名称", required = true)
    private String configName;

    @ApiModelProperty(value = "参数类型：系统 / 业务")
    private String configType = "系统";

    @ApiModelProperty(value = "是否加密存储：0 否 / 1 是（待 Q-175）")
    private String isEncrypted = "0";

    @ApiModelProperty(value = "状态：0 正常 / 1 停用")
    private String status = "0";

    @ApiModelProperty(value = "备注")
    private String remark;
}
