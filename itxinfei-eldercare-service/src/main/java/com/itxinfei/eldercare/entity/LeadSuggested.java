package com.itxinfei.eldercare.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.itxinfei.eldercare.base.BaseEntity;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;
import lombok.EqualsAndHashCode;

import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

/**
 * 意向客户线索实体（14.5.96 / FR-3.23.01）。
 * <p>
 * 表 lead_suggested：字段与漏斗阶段枚举为建议值（Q-188 待确认）。
 *
 * @author itxinfei-eldercare
 */
@Data
@EqualsAndHashCode(callSuper = true)
@ApiModel("意向客户线索")
public class LeadSuggested extends BaseEntity {

    /** 线索编号 */
    @ApiModelProperty("线索编号")
    private String leadNo;

    /** 意向客户姓名/称呼 */
    @ApiModelProperty("意向客户姓名/称呼")
    private String leadName;

    /** 联系电话（明文存储，列表脱敏展示） */
    @ApiModelProperty("联系电话")
    private String phone;

    /** 来源渠道（字典 marketing.lead.sourceOptions，可自由录入） */
    @ApiModelProperty("来源渠道")
    private String source;

    /** 漏斗阶段：0新线索/1已联系/2意向/3到访/4转化/5已关闭 */
    @ApiModelProperty("漏斗阶段：0新线索/1已联系/2意向/3到访/4转化/5已关闭")
    private Integer stage;

    /** 跟进人ID */
    @ApiModelProperty("跟进人ID")
    private Long ownerId;

    /** 跟进人姓名（快照） */
    @ApiModelProperty("跟进人姓名")
    private String ownerName;

    /** 最近跟进时间 */
    @ApiModelProperty("最近跟进时间")
    private LocalDateTime lastFollowTime;

    // ---------- 查询条件（不落库） ----------

    /** 关键字：姓名/线索编号模糊 */
    @JsonIgnore
    @ApiModelProperty(hidden = true)
    private String keyword;

    /** 创建时间下限 */
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @JsonIgnore
    @ApiModelProperty(hidden = true)
    private LocalDateTime startTime;

    /** 创建时间上限 */
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @JsonIgnore
    @ApiModelProperty(hidden = true)
    private LocalDateTime endTime;
}
