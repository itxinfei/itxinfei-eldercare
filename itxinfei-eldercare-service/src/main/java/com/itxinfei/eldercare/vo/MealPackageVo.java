package com.itxinfei.eldercare.vo;

import com.itxinfei.eldercare.base.BaseEntity;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 餐饮套餐 VO。
 */
@Data
@ApiModel(description = "餐饮套餐")
public class MealPackageVo extends BaseEntity {

    /**
     * 套餐名称
     */
    @ApiModelProperty(value = "套餐名称")
    private String packageName;

    /**
     * 套餐售价（元）
     */
    @ApiModelProperty(value = "套餐售价")
    private BigDecimal price;

    /**
     * 包含菜品ID，多个以英文逗号分隔
     */
    @ApiModelProperty(value = "包含菜品ID")
    private String dishIds;

    /**
     * 状态：0 停用，1 启用
     */
    @ApiModelProperty(value = "状态")
    private Integer status;

}
