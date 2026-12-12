package com.itxinfei.eldercare.entity;

import com.itxinfei.eldercare.base.BaseEntity;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 事故处理留痕实体（14.5.98 / FR-3.25.01）。独立留痕，不复用审批流。
 *
 * @author itxinfei-eldercare
 */
@Data
@EqualsAndHashCode(callSuper = true)
@ApiModel("事故处理留痕")
public class IncidentHandleSuggested extends BaseEntity {

    @ApiModelProperty("事故ID（incident_suggested.id）")
    private Long incidentId;

    @ApiModelProperty("处理节点：REPORT上报/HANDLE处置/REVIEW复核/CLOSE结案")
    private String node;

    @ApiModelProperty("处理人（sys_user.id）")
    private Long handlerId;

    @ApiModelProperty("处理意见")
    private String opinion;
}
