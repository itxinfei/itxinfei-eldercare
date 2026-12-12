package com.itxinfei.eldercare.dto;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

/**
 * 配餐计划明细保存入参（14.5.125 / FR-3.30.10）。
 * <p>
 * 做法：按 (planId, mealTime) 全量覆盖——先逻辑删除旧明细再插入新明细，保证同餐次唯一。
 *
 * @author itxinfei-eldercare
 */
@Data
@ApiModel("配餐计划明细保存入参")
public class MealItemSaveDto {

    @NotNull(message = "计划ID不能为空")
    @ApiModelProperty(value = "计划ID", required = true)
    private Long planId;

    @NotNull(message = "明细不能为空")
    @ApiModelProperty(value = "明细列表", required = true)
    private List<Item> items;

    @Data
    @ApiModel("配餐计划明细项")
    public static class Item {

        @NotNull(message = "餐次不能为空")
        @ApiModelProperty(value = "餐次：1早餐/2午餐/3晚餐/4加餐", required = true)
        private String mealTime;

        @ApiModelProperty("菜品")
        private String dish;

        @ApiModelProperty("是否留样：0否/1是")
        private String sampleRetention;

        @ApiModelProperty("备注")
        private String remark;
    }
}
