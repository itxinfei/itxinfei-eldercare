package com.itxinfei.eldercare.dto;

import com.itxinfei.eldercare.base.BaseDto;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

/**
 * 点餐记录 DTO。
 */
@Data
@ApiModel(description = "点餐记录")
public class DiningOrderDto extends BaseDto {

    /**
     * 老人ID
     */
    @NotNull(message = "老人不能为空")
    @ApiModelProperty(value = "老人ID", required = true)
    private Long elderId;

    /**
     * 老人姓名
     */
    @NotBlank(message = "老人姓名不能为空")
    @Size(max = 50, message = "老人姓名不能超过50个字符")
    @ApiModelProperty(value = "老人姓名", required = true)
    private String elderName;

    /**
     * 餐次：早/午/晚/加餐
     */
    @NotBlank(message = "餐次不能为空")
    @Size(max = 20, message = "餐次不合法")
    @ApiModelProperty(value = "餐次", required = true)
    private String mealTime;

    /**
     * 点餐类型：1 菜品，2 套餐
     */
    @NotNull(message = "点餐类型不能为空")
    @ApiModelProperty(value = "点餐类型：1 菜品，2 套餐", required = true)
    private Integer orderType;

    /**
     * 菜品ID（orderType=1 时）
     */
    @ApiModelProperty(value = "菜品ID")
    private Long dishId;

    /**
     * 套餐ID（orderType=2 时）
     */
    @ApiModelProperty(value = "套餐ID")
    private Long packageId;

    /**
     * 数量
     */
    @NotNull(message = "数量不能为空")
    @Min(value = 1, message = "数量不能小于1")
    @ApiModelProperty(value = "数量", required = true)
    private Integer quantity;

    /**
     * 单价（元），前端可不传，后端按菜品/套餐价格回填
     */
    @DecimalMin(value = "0", message = "单价不能小于0")
    @ApiModelProperty(value = "单价")
    private BigDecimal unitPrice;

}
