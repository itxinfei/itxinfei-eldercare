package com.itxinfei.eldercare.vo;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 运营规则配置出参
 * 说明：表内不存默认值；未配置时运行期走各业务代码的默认实现（14.5.112 F12）。
 *
 * @author itxinfei-eldercare
 */
@Data
@ApiModel(description = "运营规则配置出参")
public class OpsRuleConfigVo {

    @ApiModelProperty(value = "主键")
    private Long id;

    @ApiModelProperty(value = "规则键")
    private String ruleCode;

    @ApiModelProperty(value = "规则名称")
    private String ruleName;

    @ApiModelProperty(value = "规则类型")
    private String ruleType;

    @ApiModelProperty(value = "规则值")
    private String ruleValue;

    @ApiModelProperty(value = "生效范围")
    private String effectiveScope;

    @ApiModelProperty(value = "状态")
    private String status;

    @ApiModelProperty(value = "乐观锁版本")
    private Integer version;

    @ApiModelProperty(value = "更新时间")
    private LocalDateTime updateTime;
}
