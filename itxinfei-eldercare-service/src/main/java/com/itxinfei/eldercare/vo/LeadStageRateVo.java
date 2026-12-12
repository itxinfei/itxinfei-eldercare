package com.itxinfei.eldercare.vo;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

/**
 * 相邻阶段转化率项（14.5.96 / FR-3.23.01）。
 * <p>
 * 公式 C = N(i+1) / N(i)（建议值，待 Q-190）；分母为 0 时 rate 返回 null。
 *
 * @author itxinfei-eldercare
 */
@Data
@ApiModel("相邻阶段转化率项")
public class LeadStageRateVo {

    /** 来源阶段码 */
    @ApiModelProperty("来源阶段码")
    private Integer fromStage;

    /** 来源阶段名 */
    @ApiModelProperty("来源阶段名")
    private String fromStageName;

    /** 目标阶段码 */
    @ApiModelProperty("目标阶段码")
    private Integer toStage;

    /** 目标阶段名 */
    @ApiModelProperty("目标阶段名")
    private String toStageName;

    /** 分母（来源阶段数量） */
    @ApiModelProperty("分母")
    private Long denominator;

    /** 分子（目标阶段数量） */
    @ApiModelProperty("分子")
    private Long numerator;

    /** 转化率（百分比，保留 2 位小数字符串；分母为 0 时为 null） */
    @ApiModelProperty("转化率")
    private String rate;
}
