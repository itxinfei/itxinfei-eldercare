package com.itxinfei.eldercare.dto;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

/**
 * 员工档案入参（14.5.100 / FR-3.24.01，字段均为建议值待 Q-197）。
 *
 * @author itxinfei-eldercare
 */
@Data
@ApiModel("员工档案入参")
public class StaffSaveDto {

    @ApiModelProperty("主键（新增可空）")
    private Long id;

    @ApiModelProperty("工号（可空，留空由系统生成）")
    private String staffNo;

    @ApiModelProperty(value = "姓名", required = true)
    private String name;

    @ApiModelProperty("性别：0未知/1男/2女")
    private String sex;

    @ApiModelProperty("手机号")
    private String phone;

    @ApiModelProperty("身份证号")
    private String idCard;

    @ApiModelProperty("岗位（字典 hr_position）")
    private String positionCode;

    @ApiModelProperty("所属部门（sys_dept.dept_no）")
    private String deptNo;

    @ApiModelProperty("护理组（sys_dept.dept_no）")
    private String teamNo;

    @ApiModelProperty("绑定用户ID（可选）")
    private Long userId;

    @ApiModelProperty("入职日期 yyyy-MM-dd")
    private String entryDate;

    @ApiModelProperty("在职状态：1在职/2试用/3停职/4离职")
    private String status;

    @ApiModelProperty("离职日期 yyyy-MM-dd")
    private String leaveDate;

    @ApiModelProperty("紧急联系人")
    private String emergencyContact;

    @ApiModelProperty("紧急联系电话")
    private String emergencyPhone;

    @ApiModelProperty("备注")
    private String remark;
}
