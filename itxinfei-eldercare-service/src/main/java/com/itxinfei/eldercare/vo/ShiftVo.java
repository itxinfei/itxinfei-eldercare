package com.itxinfei.eldercare.vo;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.io.Serializable;

/**
 * 排班展示对象。
 *
 * @author itxinfei-eldercare
 */
@Data
@ApiModel("排班展示")
public class ShiftVo implements Serializable {

    @ApiModelProperty("主键")
    private Long id;

    @ApiModelProperty("员工ID")
    private Long staffId;

    @ApiModelProperty("员工姓名")
    private String staffName;

    @ApiModelProperty("班次日期")
    private String shiftDate;

    @ApiModelProperty("班次编码")
    private String shiftCode;

    @ApiModelProperty("班次名称")
    private String shiftName;

    @ApiModelProperty("部门编号")
    private String deptNo;

    @ApiModelProperty("部门名称")
    private String deptName;

    @ApiModelProperty("状态：0草稿/1已发布/2已撤回")
    private String status;

    @ApiModelProperty("状态名称")
    private String statusName;

    @ApiModelProperty("发布时间")
    private String publishTime;

    @ApiModelProperty("备注")
    private String remark;

    @ApiModelProperty("创建时间")
    private String createTime;
}
