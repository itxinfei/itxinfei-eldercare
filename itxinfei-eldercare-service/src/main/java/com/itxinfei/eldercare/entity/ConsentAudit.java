package com.itxinfei.eldercare.entity;

import com.itxinfei.eldercare.base.BaseEntity;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 健康数据单独同意授权留痕（表 consent_audit_suggested，14.5.106 / FR-3.28.01）
 *
 * <p>授权 / 撤回 / 重新授权追加写，不改不删，用于合规审计（不可抵赖）。
 *
 * @author itxinfei-eldercare
 */
@EqualsAndHashCode(callSuper = true)
@Data
@ApiModel(description = "健康数据单独同意授权留痕")
public class ConsentAudit extends BaseEntity {

    @ApiModelProperty(value = "授权记录 id（consent_record_suggested.id）")
    private Long consentId;

    @ApiModelProperty(value = "动作：grant 授权 / withdraw 撤回 / re_grant 重新授权 / expire 过期")
    private String action;

    @ApiModelProperty(value = "操作人快照，如 member:1001 / sys_user:3")
    private String operator;

    @ApiModelProperty(value = "操作时间")
    private LocalDateTime operateTime;

    @ApiModelProperty(value = "原因（撤回原因等）")
    private String reason;

    @ApiModelProperty(value = "变更前状态")
    private Integer beforeStatus;

    @ApiModelProperty(value = "变更后状态")
    private Integer afterStatus;
}
