package com.itxinfei.eldercare.entity;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

/**
 * 出库单明细（FR-3.19.02 / 14.5.88，表 outbound_item_suggested）
 *
 * @author itxinfei-eldercare
 */
@Data
@ApiModel(description = "出库单明细")
public class OutboundItem {

    @ApiModelProperty(value = "主键")
    private Long id;

    @ApiModelProperty(value = "出库单 id")
    private Long outboundId;

    @ApiModelProperty(value = "物资 id")
    private Long materialId;

    @ApiModelProperty(value = "数量")
    private Integer quantity;

    @ApiModelProperty(value = "物资编码（展示用，非表字段）")
    private String materialCode;

    @ApiModelProperty(value = "物资名称（展示用，非表字段）")
    private String materialName;
}
