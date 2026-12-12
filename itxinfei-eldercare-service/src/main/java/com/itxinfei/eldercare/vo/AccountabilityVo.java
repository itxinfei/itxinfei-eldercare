package com.itxinfei.eldercare.vo;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

/**
 * 责任认定 VO（14.5.99），含关联整改措施。
 *
 * @author itxinfei-eldercare
 */
@Data
@ApiModel("责任认定VO")
public class AccountabilityVo {

    @ApiModelProperty("主键")
    private Long id;

    @ApiModelProperty("事故ID")
    private Long incidentId;

    @ApiModelProperty("责任主体类型：PERSON/POST/DEPT/THIRD")
    private String liablePartyType;

    @ApiModelProperty("责任主体类型名称")
    private String liablePartyTypeName;

    @ApiModelProperty("责任主体ID")
    private Long liablePartyId;

    @ApiModelProperty("认定说明")
    private String accountability;

    @ApiModelProperty("闭环状态：0待整改/1整改中/2已闭环")
    private String closedLoopStatus;

    @ApiModelProperty("闭环状态名称")
    private String closedLoopStatusName;

    @ApiModelProperty("闭环确认人ID")
    private Long closerId;

    @ApiModelProperty("闭环确认人姓名")
    private String closerName;

    @ApiModelProperty("闭环时间 yyyy-MM-dd HH:mm:ss")
    private String closeTime;

    @ApiModelProperty("备注")
    private String remark;

    @ApiModelProperty("创建时间 yyyy-MM-dd HH:mm:ss")
    private String createTime;

    @ApiModelProperty("整改措施列表")
    private java.util.List<RectificationVo> rectifications;
}
