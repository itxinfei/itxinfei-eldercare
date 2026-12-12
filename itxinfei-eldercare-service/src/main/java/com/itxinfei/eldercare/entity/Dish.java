package com.itxinfei.eldercare.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.itxinfei.eldercare.base.BaseEntity;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 菜品实体。
 * <p>
 * 餐饮管理基础档案，按早/午/晚/加餐分类维护，供套餐组合与点餐使用。
 */
@Data
@TableName("dish")
public class Dish extends BaseEntity {

    /**
     * 菜品名称
     */
    private String dishName;

    /**
     * 菜品分类：早/午/晚/加餐
     */
    private String category;

    /**
     * 单价（元）
     */
    private BigDecimal price;

    /**
     * 状态：0 停用，1 启用
     */
    private Integer status;

}
