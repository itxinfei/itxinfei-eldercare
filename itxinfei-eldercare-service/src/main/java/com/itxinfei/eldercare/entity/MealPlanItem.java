package com.itxinfei.eldercare.entity;

import com.itxinfei.eldercare.base.BaseEntity;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 配餐计划明细实体（14.5.125 / FR-3.30.10），餐次级。
 * <p>
 * 同一计划下同一餐次唯一；生成时按配置 meal.mealTimes + meal.dishSuggestions 铺建议值，之后可人工改。
 *
 * @author itxinfei-eldercare
 */
@Data
@EqualsAndHashCode(callSuper = true)
@ApiModel("配餐计划明细")
public class MealPlanItem extends BaseEntity {

    @ApiModelProperty("计划ID（meal_plan_suggested.id）")
    private Long planId;

    @ApiModelProperty(value = "餐次：1早餐/2午餐/3晚餐/4加餐", required = true)
    private String mealTime;

    @ApiModelProperty("餐次名称快照")
    private String mealTimeName;

    @ApiModelProperty("菜品（建议值来自配置，可改）")
    private String dish;

    @ApiModelProperty("营养目标 JSON 快照（待 Q-233）")
    private String nutritionTarget;

    @ApiModelProperty("是否留样：0否/1是")
    private String sampleRetention;

    @ApiModelProperty("排序")
    private Integer sortNo;

    @ApiModelProperty("备注")
    private String remark;

    @ApiModelProperty("删除标记：0正常/1删除")
    private String delFlag;
}
