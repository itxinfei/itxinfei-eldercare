package com.itxinfei.eldercare.entity;

import com.itxinfei.eldercare.base.BaseEntity;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 健康数据单独同意授权记录（表 consent_record_suggested，14.5.106 / FR-3.28.01）
 *
 * <p>口径：v1.1-48 F15-REC 推荐值（待法务拍板）。状态机 0 未授权 / 1 已同意 / 2 已撤回 / 3 已过期。
 * 按「主体 + 老人 + 用途」唯一，重新授权在原行上更新版本与状态，历史迁移写 consent_audit_suggested。
 *
 * @author itxinfei-eldercare
 */
@EqualsAndHashCode(callSuper = true)
@Data
@ApiModel(description = "健康数据单独同意授权记录")
public class ConsentRecord extends BaseEntity {

    @ApiModelProperty(value = "授权主体类型：self 本人 / agent 法定代理人 / family 家属 / admin 管理端代操作")
    private String subjectType;

    @ApiModelProperty(value = "授权主体账号 id（会员 id 或 sys_user.id）")
    private Long subjectId;

    @ApiModelProperty(value = "被采集健康数据的老人 id")
    private Long elderId;

    @ApiModelProperty(value = "用途编码：VITAL_SIGNS / HEALTH_WEEKLY / AI_HEALTH_REPORT")
    private String purpose;

    @ApiModelProperty(value = "最小必要字段集快照（JSON 数组）")
    private String dataScope;

    @ApiModelProperty(value = "授权书版本")
    private String consentVersion;

    @ApiModelProperty(value = "状态：0 未授权 / 1 已同意 / 2 已撤回 / 3 已过期")
    private Integer status;

    @ApiModelProperty(value = "最近一次同意时间")
    private LocalDateTime grantTime;

    @ApiModelProperty(value = "最近一次撤回时间")
    private LocalDateTime withdrawTime;

    @ApiModelProperty(value = "授权到期时间（为空表示不过期）")
    private LocalDateTime expireTime;

    @ApiModelProperty(value = "授权书内容哈希留痕（SHA-256）")
    private String contentHash;

    @ApiModelProperty(value = "乐观锁版本号")
    private Integer version;

    @ApiModelProperty(value = "逻辑删除：0 正常 / 2 删除")
    private String delFlag;
}
