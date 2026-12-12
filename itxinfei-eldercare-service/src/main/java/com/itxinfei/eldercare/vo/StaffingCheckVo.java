package com.itxinfei.eldercare.vo;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

/**
 * 配备校验结果 VO（14.5.119 / FR-3.30.05）。
 *
 * @author itxinfei-eldercare
 */
@Data
@ApiModel(value = "StaffingCheckVo", description = "配备校验结果")
public class StaffingCheckVo {

    @ApiModelProperty(value = "护理等级code")
    private String careLevelCode;

    @ApiModelProperty(value = "护理等级名称")
    private String careLevelName;

    @ApiModelProperty(value = "阈值：每护理员负责老人数上限")
    private Integer maxEldersPerCaregiver;

    @ApiModelProperty(value = "比例描述（如 1:15）")
    private String ratioDesc;

    @ApiModelProperty(value = "该等级老人数")
    private Integer elderCount;

    @ApiModelProperty(value = "实际在岗护理员数")
    private Integer careCount;

    @ApiModelProperty(value = "所需最少护理员数")
    private Integer requiredCareCount;

    @ApiModelProperty(value = "缺口=所需-实际")
    private Integer gap;

    @ApiModelProperty(value = "是否通过（缺口<=0）")
    private Boolean pass;

    @ApiModelProperty(value = "预警记录ID（未通过时生成，否则为空）")
    private Long alertId;

    @ApiModelProperty(value = "提示信息")
    private String message;
}
