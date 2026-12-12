package com.itxinfei.eldercare.entity;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.itxinfei.eldercare.base.BaseEntity;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 出库单（FR-3.19.02 / 14.5.88，表 outbound_suggested）
 * 状态机：0 待审批 / 1 已出库 / 2 已驳回（建议值待 Q-168）
 *
 * @author itxinfei-eldercare
 */
@Data
@EqualsAndHashCode(callSuper = true)
@ApiModel(description = "出库单")
public class Outbound extends BaseEntity {

    @ApiModelProperty(value = "出库单号")
    private String outboundNo;

    @ApiModelProperty(value = "出库仓库 id")
    private Long warehouseId;

    @ApiModelProperty(value = "出库库位 id")
    private Long locationId;

    @ApiModelProperty(value = "领用部门 / 使用跟踪对象")
    private String department;

    @ApiModelProperty(value = "领用人")
    private String recipient;

    @ApiModelProperty(value = "领用用途")
    private String usagePurpose;

    @ApiModelProperty(value = "状态：0 待审批 / 1 已出库 / 2 已驳回")
    private Integer status;

    @ApiModelProperty(value = "审批人")
    private String approver;

    @ApiModelProperty(value = "审批时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime approveTime;

    @ApiModelProperty(value = "驳回原因")
    private String rejectReason;

    @ApiModelProperty(value = "逻辑删除：0 正常 / 2 删除")
    private String delFlag;

    @ApiModelProperty(value = "仓库名称（展示用，非表字段）")
    private String warehouseName;

    @ApiModelProperty(value = "库位编码（展示用，非表字段）")
    private String locationCode;

    @ApiModelProperty(value = "明细（详情用，非表字段）")
    private java.util.List<OutboundItem> items;
}
