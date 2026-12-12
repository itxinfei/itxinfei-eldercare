package com.itxinfei.eldercare.vo;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 事故列表/明细 VO（14.5.98）。日期统一 String 输出。
 *
 * @author itxinfei-eldercare
 */
@Data
@ApiModel("事故VO")
public class IncidentVo {

    @ApiModelProperty("主键")
    private Long id;

    @ApiModelProperty("事故对象 elder.id")
    private Long elderId;

    @ApiModelProperty("老人姓名")
    private String elderName;

    @ApiModelProperty("事故类型")
    private String incidentType;

    @ApiModelProperty("事故类型名称")
    private String incidentTypeName;

    @ApiModelProperty("级别：1一般/2较重/3严重")
    private String severity;

    @ApiModelProperty("级别名称")
    private String severityName;

    @ApiModelProperty("发生时间 yyyy-MM-dd HH:mm:ss")
    private String occurTime;

    @ApiModelProperty("发生地点")
    private String location;

    @ApiModelProperty("事故经过")
    private String description;

    @ApiModelProperty("影像/附件URL")
    private String evidenceUrls;

    @ApiModelProperty("状态：0已登记/1已上报/2处置中/3待结案/4已结案")
    private String status;

    @ApiModelProperty("状态名称")
    private String statusName;

    @ApiModelProperty("上报人ID")
    private Long reporterId;

    @ApiModelProperty("上报人姓名")
    private String reporterName;

    @ApiModelProperty("结案时间 yyyy-MM-dd HH:mm:ss")
    private String closeTime;

    @ApiModelProperty("备注")
    private String remark;

    @ApiModelProperty("创建时间 yyyy-MM-dd HH:mm:ss")
    private String createTime;
}
