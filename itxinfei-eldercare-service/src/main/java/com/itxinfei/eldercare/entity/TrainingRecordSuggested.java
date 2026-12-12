package com.itxinfei.eldercare.entity;

import com.itxinfei.eldercare.base.BaseEntity;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 培训记录实体（14.5.101 / FR-3.24.02）。
 * <p>
 * 同一计划同一员工只登记一次（唯一键 uk_plan_staff(plan_id, staff_id)）；
 * 参训状态取字典 hr_attendance（JOIN 参加 / ABSENT 缺席）。
 *
 * @author itxinfei-eldercare
 */
@Data
@EqualsAndHashCode(callSuper = true)
@ApiModel("培训记录")
public class TrainingRecordSuggested extends BaseEntity {

    @ApiModelProperty("培训计划ID")
    private Long planId;

    @ApiModelProperty("员工ID")
    private Long staffId;

    @ApiModelProperty("参训状态：JOIN参加/ABSENT缺席")
    private String attendance;

    @ApiModelProperty("培训证书编号")
    private String certificateNo;
}
