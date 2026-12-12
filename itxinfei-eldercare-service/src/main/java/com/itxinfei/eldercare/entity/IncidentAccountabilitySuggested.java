package com.itxinfei.eldercare.entity;

import com.itxinfei.eldercare.base.BaseEntity;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 事故责任认定实体（14.5.99 / FR-3.25.02）。
 * <p>
 * 口径：仅对已结案事故开放；系统只留痕，不产出责任判定结论、不联动人事处分。
 *
 * @author itxinfei-eldercare
 */
@Data
@EqualsAndHashCode(callSuper = true)
@ApiModel("事故责任认定")
public class IncidentAccountabilitySuggested extends BaseEntity {

    @ApiModelProperty("事故ID（incident_suggested.id，须已结案）")
    private Long incidentId;

    @ApiModelProperty("责任主体类型（字典 incident_liable_party：PERSON/POST/DEPT/THIRD）")
    private String liablePartyType;

    @ApiModelProperty("责任主体ID（按类型指向 sys_user/岗位/部门，建议值）")
    private Long liablePartyId;

    @ApiModelProperty("认定说明（系统只留痕，不产出判定结论）")
    private String accountability;

    @ApiModelProperty("闭环状态：0待整改/1整改中/2已闭环（字典 liability_loop_status）")
    private String closedLoopStatus;

    @ApiModelProperty("闭环确认人（sys_user.id）")
    private Long closerId;

    @ApiModelProperty("闭环时间")
    private LocalDateTime closeTime;
}
