package com.itxinfei.eldercare.vo;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.io.Serializable;

/**
 * 员工档案展示对象（列表脱敏由 Service 处理，详情明文）。
 *
 * @author itxinfei-eldercare
 */
@Data
@ApiModel("员工档案展示")
public class StaffVo implements Serializable {

    @ApiModelProperty("主键")
    private Long id;

    @ApiModelProperty("工号")
    private String staffNo;

    @ApiModelProperty("姓名")
    private String name;

    @ApiModelProperty("性别：0未知/1男/2女")
    private String sex;

    @ApiModelProperty("手机号")
    private String phone;

    @ApiModelProperty("身份证号")
    private String idCard;

    @ApiModelProperty("岗位编码")
    private String positionCode;

    @ApiModelProperty("岗位名称")
    private String positionName;

    @ApiModelProperty("部门编号")
    private String deptNo;

    @ApiModelProperty("部门名称")
    private String deptName;

    @ApiModelProperty("护理组编号")
    private String teamNo;

    @ApiModelProperty("护理组名称")
    private String teamName;

    @ApiModelProperty("绑定用户ID")
    private Long userId;

    @ApiModelProperty("绑定用户姓名")
    private String userName;

    @ApiModelProperty("入职日期")
    private String entryDate;

    @ApiModelProperty("在职状态：1在职/2试用/3停职/4离职")
    private String status;

    @ApiModelProperty("在职状态名称")
    private String statusName;

    @ApiModelProperty("离职日期")
    private String leaveDate;

    @ApiModelProperty("紧急联系人")
    private String emergencyContact;

    @ApiModelProperty("紧急联系电话")
    private String emergencyPhone;

    @ApiModelProperty("备注")
    private String remark;

    @ApiModelProperty("创建时间")
    private String createTime;
}
