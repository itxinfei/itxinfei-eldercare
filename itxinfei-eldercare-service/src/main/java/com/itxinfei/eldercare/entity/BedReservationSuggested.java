package com.itxinfei.eldercare.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.itxinfei.eldercare.base.BaseEntity;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;
import lombok.EqualsAndHashCode;

import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 床位预定实体（14.5.97 / FR-3.23.02）。
 * <p>
 * 口径（2026-11-25 拍板）：不改写 bed.status（现有 0 空闲 / 1 已入住 /
 * 2 入住申请中，Q-112 未闭合），预定占用仅以本表 status∈(0,1) 且未过期的
 * 记录表达；可预定条件＝床位存在且 bed_status=0。
 *
 * @author itxinfei-eldercare
 */
@Data
@EqualsAndHashCode(callSuper = true)
@ApiModel("床位预定")
public class BedReservationSuggested extends BaseEntity {

    /** 预定编号 */
    @ApiModelProperty("预定编号")
    private String reservationNo;

    /** 线索ID */
    @ApiModelProperty("线索ID")
    private Long leadId;

    /** 床位ID */
    @ApiModelProperty("床位ID")
    private Long bedId;

    /** 预定生效日期 */
    @ApiModelProperty("预定生效日期")
    private LocalDate reserveStartDate;

    /** 保留天数（规则 marketing.reservation.keepDays，默认 3，待 Q-190） */
    @ApiModelProperty("保留天数")
    private Integer keepDays;

    /** 到期时间（= 生效日期 + keepDays 日终），过期自动释放 */
    @ApiModelProperty("到期时间")
    private LocalDateTime expireTime;

    /** 状态：0待确认/1已预定/2已转化/3已取消/4已过期 */
    @ApiModelProperty("状态：0待确认/1已预定/2已转化/3已取消/4已过期")
    private Integer status;

    // ---------- 查询条件（不落库） ----------

    /** 预定编号关键字 */
    @JsonIgnore
    @ApiModelProperty(hidden = true)
    private String keyword;

    /** 创建/提交时间下限 */
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @JsonIgnore
    @ApiModelProperty(hidden = true)
    private LocalDateTime startTime;

    /** 创建/提交时间上限 */
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @JsonIgnore
    @ApiModelProperty(hidden = true)
    private LocalDateTime endTime;
}
