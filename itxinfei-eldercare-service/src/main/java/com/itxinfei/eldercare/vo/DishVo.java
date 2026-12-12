package com.itxinfei.eldercare.vo;

import com.itxinfei.eldercare.base.BaseEntity;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 菜品 VO。
 */
@Data
@ApiModel(description = "菜品")
public class DishVo extends BaseEntity {

    /**
     * 菜品名称
     */
    @ApiModelProperty(value = "菜品名称")
    private String dishName;

    /**
     * 菜品分类：早/午/晚/加餐
     */
    @ApiModelProperty(value = "菜品分类")
    private String category;

    /**
     * 单价（元）
     */
    @ApiModelProperty(value = "单价")
    private BigDecimal price;

    /**
     * 状态：0 停用，1 启用
     */
    @ApiModelProperty(value = "状态")
    private Integer status;

}
