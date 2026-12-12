package com.itxinfei.eldercare.vo;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.util.List;

/**
 * 周配餐计划生成结果（14.5.125 / FR-3.30.10）。
 *
 * @author itxinfei-eldercare
 */
@Data
@ApiModel("周配餐计划生成结果")
public class MealGenerateResultVo {

    @ApiModelProperty("新增计划数")
    private int generated;

    @ApiModelProperty("已存在跳过数")
    private int duplicated;

    @ApiModelProperty("无等级跳过数")
    private int skipped;

    @ApiModelProperty("告警清单（如某等级未配膳食类别）")
    private List<String> warnings;
}
