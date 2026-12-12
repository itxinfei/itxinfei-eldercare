package com.itxinfei.eldercare.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.itxinfei.eldercare.base.BaseEntity;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 事故记录实体（14.5.98 / FR-3.25.01）。
 * <p>
 * 口径（2026-11-25 拍板）：类型/级别走字典（incident_type / incident_severity，建议值待 Q-191）；
 * 流程五节点 已登记→已上报→处置中→待结案→已结案，CAS 推进、非法跃迁拒绝；
 * 同一老人同一时间同一类型只登记一次。
 *
 * @author itxinfei-eldercare
 */
@Data
@EqualsAndHashCode(callSuper = true)
@ApiModel("事故记录")
public class IncidentSuggested extends BaseEntity {

    @ApiModelProperty("事故对象（elder.id）")
    private Long elderId;

    @ApiModelProperty("事故类型（字典 incident_type）")
    private String incidentType;

    @ApiModelProperty("级别：1一般/2较重/3严重（字典 incident_severity）")
    private String severity;

    @ApiModelProperty("发生时间")
    private LocalDateTime occurTime;

    @ApiModelProperty("发生地点")
    private String location;

    @ApiModelProperty("事故经过")
    private String description;

    @ApiModelProperty("影像/附件URL（逗号或JSON数组字符串，建议值）")
    private String evidenceUrls;

    @ApiModelProperty("状态：0已登记/1已上报/2处置中/3待结案/4已结案（字典 incident_status）")
    private String status;

    @ApiModelProperty("上报人（sys_user.id）")
    private Long reporterId;

    @ApiModelProperty("结案时间")
    private LocalDateTime closeTime;

    /** 以下为查询条件，不入库 */
    @JsonIgnore
    private String keyword;

    @JsonIgnore
    private LocalDateTime occurStart;

    @JsonIgnore
    private LocalDateTime occurEnd;
}
