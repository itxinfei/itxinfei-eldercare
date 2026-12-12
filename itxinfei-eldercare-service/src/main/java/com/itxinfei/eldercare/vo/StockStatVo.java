package com.itxinfei.eldercare.vo;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

/**
 * 库存统计维度行（FR-3.19.03 / 14.5.89；统计维度建议值待 Q-171）
 *
 * @author itxinfei-eldercare
 */
@Data
@ApiModel(description = "库存统计维度行")
public class StockStatVo {

    @ApiModelProperty(value = "维度名称：仓库名 / 分类名")
    private String dimensionName;

    @ApiModelProperty(value = "库存总数量")
    private Long totalQty;

    @ApiModelProperty(value = "物品种类数")
    private Long kindCount;
}
