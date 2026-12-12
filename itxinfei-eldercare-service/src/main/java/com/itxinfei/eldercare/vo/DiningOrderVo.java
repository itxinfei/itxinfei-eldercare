package com.itxinfei.eldercare.vo;

import com.itxinfei.eldercare.base.BaseEntity;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 点餐记录 VO。
 */
@Data
@ApiModel(description = "点餐记录")
public class DiningOrderVo extends BaseEntity {

    /**
     * 点餐单号
     */
    @ApiModelProperty(value = "点餐单号")
    private String orderNo;

    /**
     * 老人ID
     */
    @ApiModelProperty(value = "老人ID")
    private Long elderId;

    /**
     * 老人姓名
     */
    @ApiModelProperty(value = "老人姓名")
    private String elderName;

    /**
     * 餐次：早/午/晚/加餐
     */
    @ApiModelProperty(value = "餐次")
    private String mealTime;

    /**
     * 点餐类型：1 菜品，2 套餐
     */
    @ApiModelProperty(value = "点餐类型")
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
    @ApiModelProperty(value = "数量")
    private Integer quantity;

    /**
     * 单价（元）
     */
    @ApiModelProperty(value = "单价")
    private BigDecimal unitPrice;

    /**
     * 金额合计（元）
     */
    @ApiModelProperty(value = "金额合计")
    private BigDecimal totalAmount;

    /**
     * 状态：0 待确认，1 已确认，2 已完成，3 已取消
     */
    @ApiModelProperty(value = "状态")
    private Integer status;

}
