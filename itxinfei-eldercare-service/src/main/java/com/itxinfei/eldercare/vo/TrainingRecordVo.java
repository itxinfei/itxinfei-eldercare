package com.itxinfei.eldercare.vo;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.io.Serializable;

/**
 * 培训记录展示对象。
 *
 * @author itxinfei-eldercare
 */
@Data
@ApiModel("培训记录展示")
public class TrainingRecordVo implements Serializable {

    @ApiModelProperty("主键")
    private Long id;

    @ApiModelProperty("培训计划ID")
    private Long planId;

    @ApiModelProperty("培训主题")
    private String planTitle;

    @ApiModelProperty("员工ID")
    private Long staffId;

    @ApiModelProperty("员工姓名")
    private String staffName;

    @ApiModelProperty("参训状态：JOIN参加/ABSENT缺席")
    private String attendance;

    @ApiModelProperty("参训状态名称")
    private String attendanceName;

    @ApiModelProperty("培训证书编号")
    private String certificateNo;

    @ApiModelProperty("备注")
    private String remark;

    @ApiModelProperty("创建时间")
    private String createTime;
}
