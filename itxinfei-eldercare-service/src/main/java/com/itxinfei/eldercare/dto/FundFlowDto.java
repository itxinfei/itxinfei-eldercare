package com.itxinfei.eldercare.dto;

import com.itxinfei.eldercare.base.BaseDto;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 资金流水 DTO。<b>FR-3.08.06 不纳入首版，当前未接线</b>（详见 {@link com.itxinfei.eldercare.entity.FundFlow}
 * 类注释中的需求依据）。字段为预留草稿，无对应表与接口。
 */
@Data
@ApiModel(description = "资金流水信息")
public class FundFlowDto extends BaseDto {

    @ApiModelProperty(value = "余额类型")
    private Integer balanceType;

    @ApiModelProperty(value = "资金流向")
    private Integer fundDirection;

    @ApiModelProperty(value = "关联单据号")
    private String relatedBillNo;

    @ApiModelProperty(value = "资金流水原因")
    private String flowReason;

    @ApiModelProperty(value = "金额")
    private BigDecimal amount;

    @ApiModelProperty(value = "老人ID")
    private Long elderId;

    @ApiModelProperty(value = "老人姓名")
    private String elderName;

    @ApiModelProperty(value = "床位号")
    private String bedNo;

}
