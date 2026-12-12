package com.itxinfei.eldercare.entity;

import com.itxinfei.eldercare.base.BaseEntity;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 事故整改措施实体（14.5.99 / FR-3.25.02）。
 * <p>
 * 口径：一条事故可对应多条整改措施；超期由列表按 due_date 计算标记，不写死时限。
 *
 * @author itxinfei-eldercare
 */
@Data
@EqualsAndHashCode(callSuper = true)
@ApiModel("事故整改措施")
public class RectificationSuggested extends BaseEntity {

    @ApiModelProperty("事故ID（incident_suggested.id）")
    private Long incidentId;

    @ApiModelProperty("责任认定ID（incident_accountability_suggested.id）")
    private Long accountabilityId;

    @ApiModelProperty("整改措施正文")
    private String rectification;

    @ApiModelProperty("整改期限（业务填写，建议 ≥ 今日）")
    private LocalDate dueDate;

    @ApiModelProperty("状态：0待整改/1整改中/2已完成（字典 rectification_status）")
    private String status;

    @ApiModelProperty("完成时间")
    private LocalDateTime finishTime;
}
