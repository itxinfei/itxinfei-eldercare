package com.itxinfei.eldercare.entity;

import com.itxinfei.eldercare.base.BaseEntity;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 咨询 / 跟进记录实体（14.5.96 / FR-3.23.01）。
 * <p>
 * 表 consultation_suggested：登记咨询与后续跟进共用本表，
 * 以 recordType 区分（CONSULT / FOLLOW_UP）。
 *
 * @author itxinfei-eldercare
 */
@Data
@EqualsAndHashCode(callSuper = true)
@ApiModel("咨询与跟进记录")
public class ConsultationSuggested extends BaseEntity {

    /** 线索ID */
    @ApiModelProperty("线索ID")
    private Long leadId;

    /** 记录类型：CONSULT咨询登记 / FOLLOW_UP跟进 */
    @ApiModelProperty("记录类型：CONSULT咨询登记 / FOLLOW_UP跟进")
    private String recordType;

    /** 沟通渠道（建议值，可空） */
    @ApiModelProperty("沟通渠道")
    private String channel;

    /** 记录正文 */
    @ApiModelProperty("记录正文")
    private String content;
}
