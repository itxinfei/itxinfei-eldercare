package com.itxinfei.eldercare.dto;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.util.List;

/**
 * 事故登记/修改入参（14.5.98 / FR-3.25.01）。全部为建议值，待 Q-191/Q-193。
 *
 * @author itxinfei-eldercare
 */
@Data
@ApiModel("事故入参")
public class IncidentSaveDto {

    @ApiModelProperty("主键（修改时必填）")
    private Long id;

    @ApiModelProperty(value = "事故对象 elder.id", required = true)
    private Long elderId;

    @ApiModelProperty(value = "事故类型（字典 incident_type）", required = true)
    private String incidentType;

    @ApiModelProperty(value = "级别：1一般/2较重/3严重", required = true)
    private String severity;

    @ApiModelProperty(value = "发生时间 yyyy-MM-dd HH:mm", required = true)
    private String occurTime;

    @ApiModelProperty("发生地点")
    private String location;

    @ApiModelProperty("事故经过")
    private String description;

    @ApiModelProperty("影像/附件URL")
    private List<String> evidenceUrls;

    @ApiModelProperty("备注")
    private String remark;
}
