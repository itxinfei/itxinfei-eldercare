package com.itxinfei.eldercare.dto;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import jakarta.validation.constraints.NotBlank;

/**
 * 字典数据入参（14.5.90）
 *
 * @author itxinfei-eldercare
 */
@Data
@ApiModel(description = "字典数据入参")
public class DictDataDto {

    @ApiModelProperty(value = "主键（新增为空）")
    private Long id;

    @NotBlank(message = "字典类型不能为空")
    @ApiModelProperty(value = "字典类型键", required = true)
    private String dictType;

    @NotBlank(message = "字典值不能为空")
    @ApiModelProperty(value = "字典值", required = true)
    private String dictValue;

    @NotBlank(message = "展示文案不能为空")
    @ApiModelProperty(value = "展示文案", required = true)
    private String dictLabel;

    @ApiModelProperty(value = "排序")
    private Integer dictSort = 0;

    @ApiModelProperty(value = "状态：0 正常 / 1 停用")
    private String status = "0";

    @ApiModelProperty(value = "备注")
    private String remark;
}
