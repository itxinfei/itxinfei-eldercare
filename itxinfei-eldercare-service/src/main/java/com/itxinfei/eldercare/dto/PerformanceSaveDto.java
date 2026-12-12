package com.itxinfei.eldercare.dto;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/**
 * 绩效入参（14.5.101 / FR-3.24.02）。
 * <p>
 * 口径（2026-11-25 拍板）：items 非空时按规则 hr.performance.weights 加权计算总分；
 * items 为空时允许直接填 score（手工总分），权重/阈值待 Q-201。
 *
 * @author itxinfei-eldercare
 */
@Data
@ApiModel("绩效入参")
public class PerformanceSaveDto {

    @ApiModelProperty("主键（确认时可空）")
    private Long id;

    @ApiModelProperty(value = "员工ID", required = true)
    private Long staffId;

    @ApiModelProperty(value = "考核周期 yyyy-MM", required = true)
    private String period;

    @ApiModelProperty("指标明细（为空则使用 score）")
    private List<Item> items;

    @ApiModelProperty("手工总分（items 为空时必填）")
    private BigDecimal score;

    @ApiModelProperty("备注")
    private String remark;

    /**
     * 指标项
     */
    @Data
    @ApiModel("绩效指标项")
    public static class Item {

        @ApiModelProperty("指标编码（对应 hr.performance.weights.items[].code）")
        private String code;

        @ApiModelProperty("指标名称（可空，取权重配置中的名称）")
        private String name;

        @ApiModelProperty(value = "指标得分 0-100", required = true)
        private BigDecimal score;
    }
}
