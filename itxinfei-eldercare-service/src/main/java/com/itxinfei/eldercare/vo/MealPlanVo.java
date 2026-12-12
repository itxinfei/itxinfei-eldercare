package com.itxinfei.eldercare.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.itxinfei.eldercare.entity.MealPlanItem;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 周配餐计划 VO（14.5.125 / FR-3.30.10）。分页与详情统一经本 VO 输出，保证时间口径一致。
 *
 * @author itxinfei-eldercare
 */
@Data
@ApiModel("周配餐计划")
public class MealPlanVo {

    @ApiModelProperty("主键")
    private Long id;

    @ApiModelProperty("周起始日（周一）")
    private LocalDate weekStart;

    @ApiModelProperty("护理等级名称")
    private String levelName;

    @ApiModelProperty("膳食类别")
    private String mealType;

    @ApiModelProperty("状态：0草稿/1已发布/2执行中/3已完成/4异常")
    private String status;

    @ApiModelProperty("营养目标 JSON 快照")
    private String nutritionTarget;

    @ApiModelProperty("是否留样：0否/1是")
    private String sampleRetention;

    @ApiModelProperty("发布人姓名快照")
    private String publishOperatorName;

    @ApiModelProperty("发布时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime publishTime;

    @ApiModelProperty("备注")
    private String remark;

    @ApiModelProperty("明细（仅详情返回）")
    private List<MealPlanItem> items;
}
