package com.itxinfei.eldercare.vo;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

/**
 * 线索登记结果（14.5.96 / FR-3.23.01）。
 *
 * @author itxinfei-eldercare
 */
@Data
@ApiModel("线索登记结果")
public class LeadSaveVo {

    /** 线索ID */
    @ApiModelProperty("线索ID")
    private Long id;

    /** 线索编号 */
    @ApiModelProperty("线索编号")
    private String leadNo;

    /** 是否疑似重复（同手机号已存在未关闭线索） */
    @ApiModelProperty("是否疑似重复")
    private Boolean duplicate;

    /** 提示信息 */
    @ApiModelProperty("提示信息")
    private String message;
}
