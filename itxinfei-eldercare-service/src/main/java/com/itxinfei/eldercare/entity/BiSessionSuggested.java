package com.itxinfei.eldercare.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.itxinfei.eldercare.base.BaseEntity;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

/**
 * BI 对话会话实体（14.5 FR-3.26.01 对话式 BI）。
 * <p>
 * 口径：建议表 bi_session_suggested（规划级，待 Q-202/Q-207 确认）。
 *
 * @author itxinfei-eldercare
 */
@Data
@EqualsAndHashCode(callSuper = true)
@NoArgsConstructor
@ApiModel(description = "BI 对话会话")
public class BiSessionSuggested extends BaseEntity {

    /** 所属用户（sys_user.id） */
    @ApiModelProperty(value = "所属用户")
    private Long userId;

    /** 会话标题（取首问摘要，后台可改） */
    @ApiModelProperty(value = "会话标题")
    private String title;

    /** 状态：0进行中/1已结束（字典 bi_session_status） */
    @ApiModelProperty(value = "状态：0进行中/1已结束")
    private String status;

    /* ===== 以下为查询条件，不序列化给前端 ===== */

    /** 关键字（用户昵称，模糊） */
    @JsonIgnore
    private String keyword;

    /** 起始创建时间 */
    @JsonIgnore
    private java.time.LocalDateTime startTime;

    /** 结束创建时间 */
    @JsonIgnore
    private java.time.LocalDateTime endTime;
}
