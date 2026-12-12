package com.itxinfei.eldercare.entity;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.itxinfei.eldercare.base.BaseEntity;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 分级巡查执行留痕实体（14.5.123 / FR-3.30.06）。
 * <p>
 * 口径：追加写，不改不删（F10-1「留痕追加写，不可改」）；证据附件留存期来自规则 patrol.retentionYears。
 *
 * @author itxinfei-eldercare
 */
@Data
@EqualsAndHashCode(callSuper = true)
@ApiModel("分级巡查执行留痕")
public class PatrolRecord extends BaseEntity {

    @ApiModelProperty("巡查计划ID（patrol_plan_suggested.id）")
    private Long planId;

    @ApiModelProperty("老人ID（冗余，便于按老人追溯）")
    private Long elderId;

    @ApiModelProperty("执行人（sys_user.id）")
    private Long operatorId;

    @ApiModelProperty("执行人姓名快照")
    private String operatorName;

    @ApiModelProperty("执行时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime executeTime;

    @ApiModelProperty("证据附件索引（OSS key，多个用英文逗号分隔）")
    private String evidence;

    @ApiModelProperty("留存年限（来自规则 patrol.retentionYears）")
    private Integer retentionYears;

    @ApiModelProperty("删除标记：0正常/1删除")
    private String delFlag;
}
