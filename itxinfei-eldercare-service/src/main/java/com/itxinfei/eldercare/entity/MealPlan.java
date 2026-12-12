package com.itxinfei.eldercare.entity;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.itxinfei.eldercare.base.BaseEntity;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;
import lombok.EqualsAndHashCode;

import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 周配餐计划实体（14.5.125 / FR-3.30.10）。一行 = 周起始日 + 护理等级 + 膳食类别。
 * <p>
 * 拍板（2026-11-27）：q1_a 粒度=（周起始日 + 等级 + 膳食类别）；q2_a 等级未配类别拒绝生成并告警；
 * q3_a 计划必须先发布才可登记执行。
 * 边界：本卡只管后厨配餐与执行留痕，FR-3.10 家属点餐下单不在本卡。
 * 红线：营养数值不写死，一律取运营配置快照（待 Q-233）。
 *
 * @author itxinfei-eldercare
 */
@Data
@EqualsAndHashCode(callSuper = true)
@ApiModel("周配餐计划")
public class MealPlan extends BaseEntity {

    @ApiModelProperty(value = "周起始日（周一）", required = true)
    private LocalDate weekStart;

    @ApiModelProperty("护理等级名称（来自 assessment_link_suggested.level_name）")
    private String levelName;

    @ApiModelProperty("膳食类别（可配：普食/软食/半流质/流质/匀浆膳/低盐低糖/低嘌呤/糖尿病膳食）")
    private String mealType;

    @ApiModelProperty("状态：0草稿/1已发布/2执行中/3已完成/4异常（F07-1）")
    private String status;

    @ApiModelProperty("营养目标 JSON 快照（来源配置 meal.nutritionTargets，待 Q-233）")
    private String nutritionTarget;

    @ApiModelProperty("是否留样：0否/1是（GB 31654）")
    private String sampleRetention;

    @ApiModelProperty("发布人")
    private Long publishOperatorId;

    @ApiModelProperty("发布人姓名快照")
    private String publishOperatorName;

    @ApiModelProperty("发布时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime publishTime;

    @ApiModelProperty("备注")
    private String remark;

    @ApiModelProperty("删除标记：0正常/1删除")
    private String delFlag;

    // ---- 以下仅为查询条件（不入库） ----

    @JsonIgnore
    @ApiModelProperty(hidden = true)
    private String keyword;

    @DateTimeFormat(pattern = "yyyy-MM-dd")
    @JsonIgnore
    @ApiModelProperty(hidden = true)
    private LocalDate weekFrom;

    @DateTimeFormat(pattern = "yyyy-MM-dd")
    @JsonIgnore
    @ApiModelProperty(hidden = true)
    private LocalDate weekTo;
}
