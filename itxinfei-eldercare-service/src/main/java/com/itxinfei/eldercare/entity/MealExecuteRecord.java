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
 * 配餐执行记录实体（14.5.125 / FR-3.30.10）。追加写，不改不删。
 * <p>
 * 登记前置（q3_a）：计划必须已发布（status=1）才允许登记；异常登记要求填写异常说明。
 * 边界：不涉及 FR-3.10 点餐下单。
 *
 * @author itxinfei-eldercare
 */
@Data
@EqualsAndHashCode(callSuper = true)
@ApiModel("配餐执行记录")
public class MealExecuteRecord extends BaseEntity {

    @ApiModelProperty("计划ID（meal_plan_suggested.id）")
    private Long planId;

    @ApiModelProperty("明细ID（meal_plan_item_suggested.id，整单登记可为空）")
    private Long itemId;

    @ApiModelProperty(value = "执行日期", required = true)
    private LocalDate executeDate;

    @ApiModelProperty("餐次：1早餐/2午餐/3晚餐/4加餐")
    private String mealTime;

    @ApiModelProperty("餐次名称快照")
    private String mealTimeName;

    @ApiModelProperty("实际供餐（菜品/数量）")
    private String actual;

    @ApiModelProperty("是否异常：0无/1有")
    private String abnormal;

    @ApiModelProperty("异常说明（abnormal=1 时必填）")
    private String abnormalDesc;

    @ApiModelProperty("是否留样：0否/1是")
    private String sampleRetention;

    @ApiModelProperty("证据附件索引（OSS key，多个用英文逗号分隔）")
    private String evidence;

    @ApiModelProperty("登记人（sys_user.id）")
    private Long operatorId;

    @ApiModelProperty("登记人姓名快照")
    private String operatorName;

    @ApiModelProperty("登记时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime executeTime;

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
    private LocalDate dateFrom;

    @DateTimeFormat(pattern = "yyyy-MM-dd")
    @JsonIgnore
    @ApiModelProperty(hidden = true)
    private LocalDate dateTo;
}
