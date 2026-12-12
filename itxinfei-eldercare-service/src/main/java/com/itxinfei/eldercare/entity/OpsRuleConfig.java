package com.itxinfei.eldercare.entity;

import com.itxinfei.eldercare.base.BaseEntity;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 运营规则配置（表 rule_config_suggested，14.5.112 / FR-3.21.03）
 *
 * @author itxinfei-eldercare
 */
@EqualsAndHashCode(callSuper = true)
@Data
@ApiModel(description = "运营规则配置")
public class OpsRuleConfig extends BaseEntity {

    @ApiModelProperty(value = "规则键，如 bill.prorate.bed")
    private String ruleCode;

    @ApiModelProperty(value = "规则名称")
    private String ruleName;

    @ApiModelProperty(value = "规则类型：price/discount/level-map/approval/data-scope")
    private String ruleType;

    @ApiModelProperty(value = "规则值（JSON 串，结构按 ruleType 定义）")
    private String ruleValue;

    @ApiModelProperty(value = "生效范围：global/dept/elder")
    private String effectiveScope;

    @ApiModelProperty(value = "状态：0 启用 / 1 停用")
    private String status;

    @ApiModelProperty(value = "乐观锁版本")
    private Integer version;

    @ApiModelProperty(value = "逻辑删除：0 正常 / 2 删除")
    private String delFlag;
}
