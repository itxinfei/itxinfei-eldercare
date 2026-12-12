package com.itxinfei.eldercare.dto;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

/**
 * 培训计划入参（14.5.101 / FR-3.24.02）。
 *
 * @author itxinfei-eldercare
 */
@Data
@ApiModel("培训计划入参")
public class TrainingPlanSaveDto {

    @ApiModelProperty("主键（新增可空）")
    private Long id;

    @ApiModelProperty(value = "培训主题", required = true)
    private String title;

    @ApiModelProperty("开始日期 yyyy-MM-dd")
    private String startDate;

    @ApiModelProperty("结束日期 yyyy-MM-dd")
    private String endDate;

    @ApiModelProperty("讲师")
    private String teacher;

    @ApiModelProperty("备注")
    private String remark;
}
