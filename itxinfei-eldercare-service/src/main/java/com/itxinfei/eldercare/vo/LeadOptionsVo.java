package com.itxinfei.eldercare.vo;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.util.List;

/**
 * 线索字典选项（14.5.96 / FR-3.23.01）。
 * <p>
 * 来源于 rule_config_suggested：marketing.lead.sourceOptions /
 * marketing.lead.tagOptions，可后台修改；页面允许自由录入新标签。
 *
 * @author itxinfei-eldercare
 */
@Data
@ApiModel("线索字典选项")
public class LeadOptionsVo {

    /** 来源渠道选项 */
    @ApiModelProperty("来源渠道选项")
    private List<String> sources;

    /** 标签选项 */
    @ApiModelProperty("标签选项")
    private List<String> tags;
}
