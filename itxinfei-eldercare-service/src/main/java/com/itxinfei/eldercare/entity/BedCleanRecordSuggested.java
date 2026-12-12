package com.itxinfei.eldercare.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.itxinfei.eldercare.base.BaseEntity;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 床位清洁交接留痕实体（14.5 FR-3.27.01）。
 * <p>
 * 口径：建议表 bed_clean_record_suggested（规划级，待 Q-210 确认）。
 * 记录两类事件：1=进入待打扫（退住结算触发）、2=清洁完成（保洁/护理员确认）。
 *
 * @author itxinfei-eldercare
 */
@Data
@EqualsAndHashCode(callSuper = true)
@NoArgsConstructor
@ApiModel(description = "床位清洁交接留痕")
public class BedCleanRecordSuggested extends BaseEntity {

    /** 记录类型：1进入待打扫 / 2清洁完成（字典 bed_clean_record_type） */
    public static final String TYPE_ENTER_PENDING_CLEAN = "1";
    public static final String TYPE_CLEAN_DONE = "2";

    /** 床位ID（bed.id） */
    @ApiModelProperty(value = "床位ID")
    private Long bedId;

    /** 床位号快照（便于追溯，取自 bed.bed_number） */
    @ApiModelProperty(value = "床位号快照")
    private String bedNumber;

    /** 房间ID（冗余快照） */
    @ApiModelProperty(value = "房间ID")
    private Long roomId;

    /** 记录类型：1进入待打扫/2清洁完成 */
    @ApiModelProperty(value = "记录类型：1进入待打扫/2清洁完成")
    private String recordType;

    /** 操作人（sys_user.id；系统触发时为结算操作人） */
    @ApiModelProperty(value = "操作人")
    private Long operatorId;

    /* ===== 以下为查询条件，不序列化给前端 ===== */

    /** 关键字（床位号 / 房间编号） */
    @JsonIgnore
    private String keyword;

    /** 起始创建时间 */
    @JsonIgnore
    private LocalDateTime startTime;

    /** 结束创建时间 */
    @JsonIgnore
    private LocalDateTime endTime;
}
