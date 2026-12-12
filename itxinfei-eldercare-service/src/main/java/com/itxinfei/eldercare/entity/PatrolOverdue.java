package com.itxinfei.eldercare.entity;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.itxinfei.eldercare.base.BaseEntity;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;
import lombok.EqualsAndHashCode;

import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

/**
 * 分级巡查逾期清单实体（14.5.123 / FR-3.30.06）。
 * <p>
 * 口径（2026-11-27 拍板 q2_a）：逾期只做记录 + 前端待办角标，不发外部消息；
 * overdue_time 即「发现时间」，作为待办可见时间。同一计划只保留一条（uk_plan），扫描幂等去重。
 *
 * @author itxinfei-eldercare
 */
@Data
@EqualsAndHashCode(callSuper = true)
@ApiModel("分级巡查逾期清单")
public class PatrolOverdue extends BaseEntity {

    @ApiModelProperty("巡查计划ID")
    private Long planId;

    @ApiModelProperty("老人ID")
    private Long elderId;

    @ApiModelProperty("老人姓名快照")
    private String elderName;

    @ApiModelProperty("床位号快照")
    private String bedNumber;

    @ApiModelProperty("护理等级名快照")
    private String levelName;

    @ApiModelProperty("原计划时点")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime planTime;

    @ApiModelProperty("判定逾期时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime overdueTime;

    @ApiModelProperty("责任人（排班护理员快照；无排班为护理管理员）")
    private String ownerName;

    @ApiModelProperty("状态：0待处理/1已处理")
    private String status;

    @ApiModelProperty("处理人（sys_user.id）")
    private Long handleOperatorId;

    @ApiModelProperty("处理人姓名快照")
    private String handleOperatorName;

    @ApiModelProperty("处理时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime handleTime;

    @ApiModelProperty("处理说明")
    private String handleRemark;

    @ApiModelProperty("删除标记：0正常/1删除")
    private String delFlag;

    // ---------- 查询条件（不落库） ----------

    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @JsonIgnore
    @ApiModelProperty(hidden = true)
    private LocalDateTime overdueTimeStart;

    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @JsonIgnore
    @ApiModelProperty(hidden = true)
    private LocalDateTime overdueTimeEnd;

    @JsonIgnore
    @ApiModelProperty(hidden = true)
    private String keyword;
}
