package com.itxinfei.eldercare.entity;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.itxinfei.eldercare.base.BaseEntity;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDate;

/**
 * 合同续签单（FR-3.20.02 / 14.5.95，表 contract_renewal_suggested）
 * 建议值待业务确认（Q-184/Q-185/Q-186）：状态 0 待确认 / 1 已确认 / 2 已关闭；
 * 按用户拍板：不动现有 contract 表，仅生成续签单 + 文本快照。
 *
 * @author itxinfei-eldercare
 */
@Data
@EqualsAndHashCode(callSuper = true)
@ApiModel(description = "合同续签单")
public class ContractRenewal extends BaseEntity {

    @ApiModelProperty(value = "原合同 id")
    private Long contractId;

    @ApiModelProperty(value = "引用模板 id")
    private Long templateId;

    @JsonFormat(pattern = "yyyy-MM-dd", timezone = "GMT+8")
    @ApiModelProperty(value = "续签开始日期")
    private LocalDate renewStartDate;

    @JsonFormat(pattern = "yyyy-MM-dd", timezone = "GMT+8")
    @ApiModelProperty(value = "续签结束日期")
    private LocalDate renewEndDate;

    @ApiModelProperty(value = "扫描时所用提前天数快照")
    private Integer advanceDays;

    @ApiModelProperty(value = "触发条件快照，默认 EXPIRE_DATE")
    private String triggerCondition;

    @ApiModelProperty(value = "续签文本快照")
    private String renewContentText;

    @ApiModelProperty(value = "状态：0 待确认 / 1 已确认 / 2 已关闭")
    private Integer status;

    @ApiModelProperty(value = "逻辑删除")
    private String delFlag;

    // ---------- 展示字段 ----------

    @ApiModelProperty(value = "合同名称（展示用）")
    private String contractName;

    @ApiModelProperty(value = "合同编号（展示用）")
    private String contractNo;

    @ApiModelProperty(value = "老人姓名（展示用）")
    private String elderName;

    @ApiModelProperty(value = "模板名称（展示用）")
    private String templateName;
}
