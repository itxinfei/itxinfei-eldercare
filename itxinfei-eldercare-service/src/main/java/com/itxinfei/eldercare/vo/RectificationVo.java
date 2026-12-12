package com.itxinfei.eldercare.vo;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

/**
 * 整改措施 VO（14.5.99）。overdue 为列表计算值：today > dueDate 且未完成。
 *
 * @author itxinfei-eldercare
 */
@Data
@ApiModel("整改措施VO")
public class RectificationVo {

    @ApiModelProperty("主键")
    private Long id;

    @ApiModelProperty("事故ID")
    private Long incidentId;

    @ApiModelProperty("责任认定ID")
    private Long accountabilityId;

    @ApiModelProperty("整改措施正文")
    private String rectification;

    @ApiModelProperty("整改期限 yyyy-MM-dd")
    private String dueDate;

    @ApiModelProperty("状态：0待整改/1整改中/2已完成")
    private String status;

    @ApiModelProperty("状态名称")
    private String statusName;

    @ApiModelProperty("是否超期（仅提示，不写死时限）")
    private Boolean overdue;

    @ApiModelProperty("完成时间 yyyy-MM-dd HH:mm:ss")
    private String finishTime;

    @ApiModelProperty("备注")
    private String remark;

    @ApiModelProperty("创建时间 yyyy-MM-dd HH:mm:ss")
    private String createTime;
}
