package com.itxinfei.eldercare.vo;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.util.List;

/**
 * 营销漏斗统计（14.5.96 / FR-3.23.01）。
 * <p>
 * 公式为建议值（Q-190 由下游卡登记）：N_stage(i) 按当前 stage 逐层统计；
 * C = N(i+1)/N(i)；整体转化率 = 已转化 / 全部线索；分母为 0 时不计算（返回 null）。
 *
 * @author itxinfei-eldercare
 */
@Data
@ApiModel("营销漏斗统计")
public class LeadFunnelVo {

    /** 线索总数 */
    @ApiModelProperty("线索总数")
    private Long totalCount;

    /** 已转化线索数 */
    @ApiModelProperty("已转化线索数")
    private Long convertedCount;

    /** 整体转化率（百分比字符串；分母为 0 时 null） */
    @ApiModelProperty("整体转化率")
    private String overallRate;

    /** 各阶段计数 */
    @ApiModelProperty("各阶段计数")
    private List<LeadStageCountVo> stageCounts;

    /** 相邻阶段转化率 */
    @ApiModelProperty("相邻阶段转化率")
    private List<LeadStageRateVo> conversions;
}
