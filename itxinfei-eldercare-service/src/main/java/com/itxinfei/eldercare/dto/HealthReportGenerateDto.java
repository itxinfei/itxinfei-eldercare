package com.itxinfei.eldercare.dto;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * AI 健康报告生成请求（14.5 FR-3.26.02）。
 *
 * @author itxinfei-eldercare
 */
@Data
@ApiModel(description = "AI 健康报告生成请求")
public class HealthReportGenerateDto {

    /** 评估记录ID（须已完成） */
    @NotNull(message = "评估记录不存在")
    @ApiModelProperty(value = "评估记录ID", required = true)
    private Long assessmentId;

    /** 报告模板；留空取规则中心 health.report.template.default */
    @ApiModelProperty(value = "报告模板标识")
    private String templateId;

    /** 是否流式输出：1是/0否（默认 1，SSE） */
    @ApiModelProperty(value = "是否流式：1是/0否")
    private Integer stream = 1;

    /** 是否强制重新生成（版本+1）；同一评估+模板已存在报告时生效 */
    @ApiModelProperty(value = "是否强制重新生成")
    private Boolean forceRegenerate = Boolean.FALSE;
}
