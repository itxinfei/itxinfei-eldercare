package com.itxinfei.eldercare.entity;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

/**
 * 配置变更审计（表 rule_config_log，14.5.113 / FR-3.21.04）
 * 只追加，不更新、不删除。
 *
 * @author itxinfei-eldercare
 */
@Data
@ApiModel(description = "配置变更审计")
public class OpsRuleConfigLog {

    @ApiModelProperty(value = "主键")
    private Long id;

    @ApiModelProperty(value = "规则id")
    private Long ruleId;

    @ApiModelProperty(value = "规则键（冗余，防规则删除后无法追溯）")
    private String ruleCode;

    @ApiModelProperty(value = "规则类型")
    private String ruleType;

    @ApiModelProperty(value = "变更前值")
    private String beforeValue;

    @ApiModelProperty(value = "变更后值")
    private String afterValue;

    @ApiModelProperty(value = "生效范围")
    private String effectiveScope;

    @ApiModelProperty(value = "变更原因（高风险规则必填）")
    private String reason;

    @ApiModelProperty(value = "操作人账号（冗余）")
    private String operator;

    @ApiModelProperty(value = "操作时间")
    private LocalDateTime operateTime;

    @ApiModelProperty(value = "操作 IP")
    private String ip;

    // 以下为查询条件（非表字段），供 /ops/log/page 时间范围过滤使用
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @ApiModelProperty(value = "查询：起始时间（非表字段）")
    private LocalDateTime beginTime;

    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @ApiModelProperty(value = "查询：结束时间（非表字段）")
    private LocalDateTime endTime;
}
