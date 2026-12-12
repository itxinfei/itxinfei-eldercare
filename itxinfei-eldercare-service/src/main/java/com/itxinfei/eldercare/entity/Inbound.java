package com.itxinfei.eldercare.entity;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.itxinfei.eldercare.base.BaseEntity;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 入库单（FR-3.19.02 / 14.5.88，表 inbound_suggested）
 * 状态机：0 待质检 / 1 质检通过 / 2 质检驳回（建议值待 Q-168）
 *
 * @author itxinfei-eldercare
 */
@Data
@EqualsAndHashCode(callSuper = true)
@ApiModel(description = "入库单")
public class Inbound extends BaseEntity {

    @ApiModelProperty(value = "入库单号")
    private String inboundNo;

    @ApiModelProperty(value = "入库仓库 id")
    private Long warehouseId;

    @ApiModelProperty(value = "入库库位 id")
    private Long locationId;

    @ApiModelProperty(value = "供应商 id")
    private Long supplierId;

    @ApiModelProperty(value = "状态：0 待质检 / 1 质检通过 / 2 质检驳回")
    private Integer status;

    @ApiModelProperty(value = "成本合计快照 = Σ(数量×单价)")
    private BigDecimal totalAmount;

    @ApiModelProperty(value = "质检备注 / 驳回原因")
    private String qualityRemark;

    @ApiModelProperty(value = "质检时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime qualityTime;

    @ApiModelProperty(value = "逻辑删除：0 正常 / 2 删除")
    private String delFlag;

    @ApiModelProperty(value = "仓库名称（展示用，非表字段）")
    private String warehouseName;

    @ApiModelProperty(value = "库位编码（展示用，非表字段）")
    private String locationCode;

    @ApiModelProperty(value = "供应商名称（展示用，非表字段）")
    private String supplierName;

    @ApiModelProperty(value = "明细（详情用，非表字段）")
    private java.util.List<InboundItem> items;
}
