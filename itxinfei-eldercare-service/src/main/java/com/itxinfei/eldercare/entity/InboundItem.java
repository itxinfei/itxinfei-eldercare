package com.itxinfei.eldercare.entity;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 入库单明细（FR-3.19.02 / 14.5.88，表 inbound_item_suggested）
 * 成本快照：amount = quantity × unitPrice（建议值待 Q-168）
 *
 * @author itxinfei-eldercare
 */
@Data
@ApiModel(description = "入库单明细")
public class InboundItem {

    @ApiModelProperty(value = "主键")
    private Long id;

    @ApiModelProperty(value = "入库单 id")
    private Long inboundId;

    @ApiModelProperty(value = "物资 id")
    private Long materialId;

    @ApiModelProperty(value = "数量")
    private Integer quantity;

    @ApiModelProperty(value = "成本单价快照")
    private BigDecimal unitPrice;

    @ApiModelProperty(value = "金额 = 数量 × 单价")
    private BigDecimal amount;

    @ApiModelProperty(value = "物资编码（展示用，非表字段）")
    private String materialCode;

    @ApiModelProperty(value = "物资名称（展示用，非表字段）")
    private String materialName;
}
