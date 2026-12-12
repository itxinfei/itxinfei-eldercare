package com.itxinfei.eldercare.dto;

import com.itxinfei.eldercare.base.BaseDto;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

/**
 * 菜品 DTO。
 */
@Data
@ApiModel(description = "菜品")
public class DishDto extends BaseDto {

    /**
     * 菜品名称
     */
    @NotBlank(message = "菜品名称不能为空")
    @Size(max = 100, message = "菜品名称不能超过100个字符")
    @ApiModelProperty(value = "菜品名称", required = true)
    private String dishName;

    /**
     * 菜品分类：早/午/晚/加餐
     */
    @NotBlank(message = "菜品分类不能为空")
    @Size(max = 20, message = "菜品分类不能超过20个字符")
    @ApiModelProperty(value = "菜品分类", required = true)
    private String category;

    /**
     * 单价（元）
     */
    @NotNull(message = "单价不能为空")
    @DecimalMin(value = "0", message = "单价不能小于0")
    @ApiModelProperty(value = "单价", required = true)
    private BigDecimal price;

    /**
     * 状态：0 停用，1 启用
     */
    @ApiModelProperty(value = "状态")
    private Integer status;

}
