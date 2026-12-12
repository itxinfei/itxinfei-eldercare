package com.itxinfei.eldercare.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.itxinfei.eldercare.base.BaseEntity;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 餐饮套餐实体。
 * <p>
 * 由多个菜品组合而成，套餐价格为菜品组合的对外售价。
 */
@Data
@TableName("meal_package")
public class MealPackage extends BaseEntity {

    /**
     * 套餐名称
     */
    private String packageName;

    /**
     * 套餐售价（元）
     */
    private BigDecimal price;

    /**
     * 包含菜品ID，多个以英文逗号分隔
     */
    private String dishIds;

    /**
     * 状态：0 停用，1 启用
     */
    private Integer status;

}
