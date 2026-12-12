package com.itxinfei.eldercare.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 配餐执行记录 VO（14.5.125 / FR-3.30.10）。列表额外带计划快照，避免逐行回查。
 *
 * @author itxinfei-eldercare
 */
@Data
@ApiModel("配餐执行记录")
public class MealExecuteRecordVo {

    @ApiModelProperty("主键")
    private Long id;

    @ApiModelProperty("计划ID")
    private Long planId;

    @ApiModelProperty("明细ID")
    private Long itemId;

    @ApiModelProperty("执行日期")
    private LocalDate executeDate;

    @ApiModelProperty("餐次：1早餐/2午餐/3晚餐/4加餐")
    private String mealTime;

    @ApiModelProperty("餐次名称快照")
    private String mealTimeName;

    @ApiModelProperty("实际供餐")
    private String actual;

    @ApiModelProperty("是否异常：0无/1有")
    private String abnormal;

    @ApiModelProperty("异常说明")
    private String abnormalDesc;

    @ApiModelProperty("是否留样：0否/1是")
    private String sampleRetention;

    @ApiModelProperty("证据附件索引")
    private String evidence;

    @ApiModelProperty("登记人姓名快照")
    private String operatorName;

    @ApiModelProperty("登记时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime executeTime;

    @ApiModelProperty("备注")
    private String remark;

    // ---- 计划快照（列表展示用） ----

    @ApiModelProperty("周起始日快照")
    private LocalDate weekStart;

    @ApiModelProperty("护理等级快照")
    private String levelName;

    @ApiModelProperty("膳食类别快照")
    private String mealType;
}
