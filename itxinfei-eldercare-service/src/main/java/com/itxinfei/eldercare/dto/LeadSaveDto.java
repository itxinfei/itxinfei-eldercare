package com.itxinfei.eldercare.dto;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.util.List;

/**
 * 线索登记入参（14.5.96 / FR-3.23.01，字段均为建议值待 Q-188）。
 * <p>
 * 一次登记同时创建线索、首条咨询记录与标签（单事务）。
 *
 * @author itxinfei-eldercare
 */
@Data
@ApiModel("线索登记入参")
public class LeadSaveDto {

    /** 意向客户姓名/称呼（必填） */
    @ApiModelProperty(value = "意向客户姓名/称呼", required = true)
    private String leadName;

    /** 联系电话（必填，明文入库、列表脱敏展示） */
    @ApiModelProperty(value = "联系电话", required = true)
    private String phone;

    /** 来源渠道（字典 marketing.lead.sourceOptions，可空） */
    @ApiModelProperty("来源渠道")
    private String source;

    /** 标签（字典 marketing.lead.tagOptions + 自由录入，可空） */
    @ApiModelProperty("标签")
    private List<String> tags;

    /** 首条咨询内容（可空，空则记「登记咨询」） */
    @ApiModelProperty("首条咨询内容")
    private String content;

    /** 备注 */
    @ApiModelProperty("备注")
    private String remark;
}
