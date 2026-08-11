package com.zzyl.dto;

import com.zzyl.base.BaseDto;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import javax.validation.constraints.DecimalMin;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Size;
import java.math.BigDecimal;

/**
 * 餐饮套餐 DTO。
 */
@Data
@ApiModel(description = "餐饮套餐")
public class MealPackageDto extends BaseDto {

    /**
     * 套餐名称
     */
    @NotBlank(message = "套餐名称不能为空")
    @Size(max = 100, message = "套餐名称不能超过100个字符")
    @ApiModelProperty(value = "套餐名称", required = true)
    private String packageName;

    /**
     * 套餐售价（元）
     */
    @NotNull(message = "套餐售价不能为空")
    @DecimalMin(value = "0", message = "套餐售价不能小于0")
    @ApiModelProperty(value = "套餐售价", required = true)
    private BigDecimal price;

    /**
     * 包含菜品ID，多个以英文逗号分隔
     */
    @Size(max = 500, message = "包含菜品不能超过500个字符")
    @ApiModelProperty(value = "包含菜品ID，多个以英文逗号分隔")
    private String dishIds;

    /**
     * 状态：0 停用，1 启用
     */
    @ApiModelProperty(value = "状态")
    private Integer status;

}
