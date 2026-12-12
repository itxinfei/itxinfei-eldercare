package com.itxinfei.eldercare.entity;

import com.itxinfei.eldercare.base.BaseEntity;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 线索标签实体（14.5.96 / FR-3.23.01）。
 * <p>
 * 标签字典 marketing.lead.tagOptions 可后台修改，同时允许自由录入；
 * (lead_id, tag) 唯一约束防重。
 *
 * @author itxinfei-eldercare
 */
@Data
@EqualsAndHashCode(callSuper = true)
@ApiModel("线索标签")
public class LeadTagSuggested extends BaseEntity {

    /** 线索ID */
    @ApiModelProperty("线索ID")
    private Long leadId;

    /** 标签 */
    @ApiModelProperty("标签")
    private String tag;
}
