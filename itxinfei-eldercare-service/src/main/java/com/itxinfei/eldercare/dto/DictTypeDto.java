package com.itxinfei.eldercare.dto;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import jakarta.validation.constraints.NotBlank;

/**
 * 字典类型入参（14.5.90）
 *
 * @author itxinfei-eldercare
 */
@Data
@ApiModel(description = "字典类型入参")
public class DictTypeDto {

    @ApiModelProperty(value = "主键（新增为空）")
    private Long id;

    @NotBlank(message = "字典类型不能为空")
    @ApiModelProperty(value = "字典类型键，如 bed_status", required = true)
    private String dictType;

    @NotBlank(message = "字典名称不能为空")
    @ApiModelProperty(value = "字典类型名称", required = true)
    private String dictName;

    @ApiModelProperty(value = "状态：0 正常 / 1 停用")
    private String status = "0";

    @ApiModelProperty(value = "备注")
    private String remark;
}
