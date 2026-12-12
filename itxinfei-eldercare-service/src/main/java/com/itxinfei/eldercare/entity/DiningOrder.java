package com.itxinfei.eldercare.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.itxinfei.eldercare.base.BaseEntity;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 点餐记录实体。
 * <p>
 * 记录老人按餐次选择的菜品或套餐，用于餐饮服务台账与费用核对。
 */
@Data
@TableName("dining_order")
public class DiningOrder extends BaseEntity {

    /**
     * 点餐单号
     */
    private String orderNo;

    /**
     * 老人ID
     */
    private Long elderId;

    /**
     * 老人姓名
     */
    private String elderName;

    /**
     * 餐次：早/午/晚/加餐
     */
    private String mealTime;

    /**
     * 点餐类型：1 菜品，2 套餐
     */
    private Integer orderType;

    /**
     * 菜品ID（orderType=1 时）
     */
    private Long dishId;

    /**
     * 套餐ID（orderType=2 时）
     */
    private Long packageId;

    /**
     * 数量
     */
    private Integer quantity;

    /**
     * 单价（元）
     */
    private BigDecimal unitPrice;

    /**
     * 金额合计（元）= 单价 * 数量
     */
    private BigDecimal totalAmount;

    /**
     * 状态：0 待确认，1 已确认，2 已完成，3 已取消
     */
    private Integer status;

}
