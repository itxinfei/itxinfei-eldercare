package com.itxinfei.eldercare.entity;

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
 * 员工档案实体（14.5.100 / FR-3.24.01）。
 * <p>
 * 口径（2026-11-25 拍板）：独立员工档案，user_id 可选绑定 sys_user；
 * dept_no/team_no 复用 sys_dept.dept_no；手机号/身份证列表脱敏、详情明文。
 *
 * @author itxinfei-eldercare
 */
@Data
@EqualsAndHashCode(callSuper = true)
@ApiModel("员工档案")
public class StaffSuggested extends BaseEntity {

    @ApiModelProperty("工号")
    private String staffNo;

    @ApiModelProperty("姓名")
    private String name;

    @ApiModelProperty("性别：0未知/1男/2女")
    private String sex;

    @ApiModelProperty("手机号（明文存储，列表脱敏展示）")
    private String phone;

    @ApiModelProperty("身份证号（敏感，仅详情返回）")
    private String idCard;

    @ApiModelProperty("岗位（字典 hr_position）")
    private String positionCode;

    @ApiModelProperty("所属部门（sys_dept.dept_no）")
    private String deptNo;

    @ApiModelProperty("护理组（sys_dept.dept_no，可空）")
    private String teamNo;

    @ApiModelProperty("绑定 sys_user.id（可选，Q-196）")
    private Long userId;

    @ApiModelProperty("入职日期")
    private LocalDate entryDate;

    @ApiModelProperty("在职状态：1在职/2试用/3停职/4离职")
    private String status;

    @ApiModelProperty("离职日期")
    private LocalDate leaveDate;

    @ApiModelProperty("紧急联系人")
    private String emergencyContact;

    @ApiModelProperty("紧急联系电话")
    private String emergencyPhone;

    // ---------- 查询条件（不落库） ----------

    @JsonIgnore
    @ApiModelProperty(hidden = true)
    private String keyword;

    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @JsonIgnore
    @ApiModelProperty(hidden = true)
    private LocalDateTime startTime;

    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @JsonIgnore
    @ApiModelProperty(hidden = true)
    private LocalDateTime endTime;
}
