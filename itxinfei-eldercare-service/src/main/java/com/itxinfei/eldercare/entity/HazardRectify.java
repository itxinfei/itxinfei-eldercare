package com.itxinfei.eldercare.entity;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.itxinfei.eldercare.base.BaseEntity;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 重大事故隐患整改销项工单实体（14.5.124 / FR-3.30.07，q2_a 独立表）。
 * <p>
 * 与 FR-3.25 事故整改表并存但互不混用：本表由隐患核查命中自动生成，来源单一、口径独立；
 * 后续做统一视图时再合并展示，避免一类事物两套口径。
 *
 * @author itxinfei-eldercare
 */
@Data
@EqualsAndHashCode(callSuper = true)
@ApiModel("重大事故隐患整改销项工单")
public class HazardRectify extends BaseEntity {

    @ApiModelProperty("核查记录ID（hazard_check_record_suggested.id）")
    private Long recordId;

    @ApiModelProperty("要素ID（冗余）")
    private Long elementId;

    @ApiModelProperty("要素编码快照")
    private String elementCode;

    @ApiModelProperty("来源命中级别：1疑似重大隐患/2综合判定提示")
    private String hitLevel;

    @ApiModelProperty(value = "整改措施正文", required = true)
    private String rectification;

    @ApiModelProperty("整改期限（业务填写，可为空）")
    private LocalDate dueDate;

    @ApiModelProperty("状态：0待整改/1整改中/2已销项")
    private String status;

    @ApiModelProperty("完成时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime finishTime;

    @ApiModelProperty("销项人（sys_user.id）")
    private Long closeOperatorId;

    @ApiModelProperty("销项人姓名快照")
    private String closeOperatorName;

    @ApiModelProperty("销项说明")
    private String closeRemark;

    @ApiModelProperty("备注")
    private String remark;

    @ApiModelProperty("删除标记：0正常/1删除")
    private String delFlag;
}
