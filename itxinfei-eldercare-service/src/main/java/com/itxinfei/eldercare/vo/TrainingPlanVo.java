package com.itxinfei.eldercare.vo;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.io.Serializable;

/**
 * 培训计划展示对象。
 *
 * @author itxinfei-eldercare
 */
@Data
@ApiModel("培训计划展示")
public class TrainingPlanVo implements Serializable {

    @ApiModelProperty("主键")
    private Long id;

    @ApiModelProperty("培训主题")
    private String title;

    @ApiModelProperty("开始日期")
    private String startDate;

    @ApiModelProperty("结束日期")
    private String endDate;

    @ApiModelProperty("讲师")
    private String teacher;

    @ApiModelProperty("状态：PLAN计划中/FINISHED已结束")
    private String status;

    @ApiModelProperty("状态名称")
    private String statusName;

    @ApiModelProperty("备注")
    private String remark;

    @ApiModelProperty("创建时间")
    private String createTime;
}
