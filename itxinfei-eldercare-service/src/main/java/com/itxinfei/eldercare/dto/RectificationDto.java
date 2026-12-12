package com.itxinfei.eldercare.dto;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

/**
 * 整改措施入参（14.5.99 / FR-3.25.02）。建议值待 Q-195。
 *
 * @author itxinfei-eldercare
 */
@Data
@ApiModel("整改措施入参")
public class RectificationDto {

    @ApiModelProperty("主键（修改时必填）")
    private Long id;

    @ApiModelProperty(value = "事故ID", required = true)
    private Long incidentId;

    @ApiModelProperty("责任认定ID（可空，保存后回填）")
    private Long accountabilityId;

    @ApiModelProperty(value = "整改措施正文", required = true)
    private String rectification;

    @ApiModelProperty("整改期限 yyyy-MM-dd（建议 ≥ 今日）")
    private String dueDate;

    @ApiModelProperty("状态：0待整改/1整改中/2已完成")
    private String status;

    @ApiModelProperty("备注")
    private String remark;
}
