package com.itxinfei.eldercare.dto;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

/**
 * 床位预定入参（14.5.97 / FR-3.23.02，字段均为建议值待 Q-189/Q-190）。
 *
 * @author itxinfei-eldercare
 */
@Data
@ApiModel("床位预定入参")
public class BedReservationSaveDto {

    /** 线索ID（必填，须处于意向/到访阶段） */
    @ApiModelProperty(value = "线索ID", required = true)
    private Long leadId;

    /** 床位ID（必填，须存在且当前空闲） */
    @ApiModelProperty(value = "床位ID", required = true)
    private Long bedId;

    /** 预定生效日期（yyyy-MM-dd，建议不早于今日） */
    @ApiModelProperty(value = "预定生效日期 yyyy-MM-dd", required = true)
    private String reserveStartDate;

    /** 保留天数（可空，默认取规则 marketing.reservation.keepDays=3） */
    @ApiModelProperty("保留天数")
    private Integer keepDays;

    /** 备注 */
    @ApiModelProperty("备注")
    private String remark;
}
