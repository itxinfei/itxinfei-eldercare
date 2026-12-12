package com.itxinfei.eldercare.vo;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

/**
 * 床位预定转化统计（14.5.97 / FR-3.23.02）。
 * <p>
 * 口径（建议值，待 Q-190）：R_pre = 已转化预定数 / 有效预定数；
 * 本期「已转化」仅预留（FR-3.04 入住流程回填），有效预定数暂按
 * 全部已提交预定（含待确认/已预定/已取消/已过期）计，分母为 0 时返回 null。
 *
 * @author itxinfei-eldercare
 */
@Data
@ApiModel("床位预定转化统计")
public class BedReservationConversionVo {

    /** 预定提交总数 */
    @ApiModelProperty("预定提交总数")
    private Long total;

    /** 待确认数 */
    @ApiModelProperty("待确认数")
    private Long pendingCount;

    /** 已预定数 */
    @ApiModelProperty("已预定数")
    private Long confirmedCount;

    /** 已转化数 */
    @ApiModelProperty("已转化数")
    private Long convertedCount;

    /** 已取消数 */
    @ApiModelProperty("已取消数")
    private Long cancelledCount;

    /** 已过期数 */
    @ApiModelProperty("已过期数")
    private Long expiredCount;

    /** 转化率分子 */
    @ApiModelProperty("转化率分子")
    private Long numerator;

    /** 转化率分母 */
    @ApiModelProperty("转化率分母")
    private Long denominator;

    /** 转化率（百分比，保留 2 位小数字符串；分母为 0 时 null） */
    @ApiModelProperty("转化率")
    private String conversionRate;
}
