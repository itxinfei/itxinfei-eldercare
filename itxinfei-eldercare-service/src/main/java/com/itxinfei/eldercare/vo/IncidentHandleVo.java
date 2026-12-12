package com.itxinfei.eldercare.vo;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

/**
 * 事故处理留痕 VO（14.5.98）。
 *
 * @author itxinfei-eldercare
 */
@Data
@ApiModel("事故处理留痕VO")
public class IncidentHandleVo {

    @ApiModelProperty("主键")
    private Long id;

    @ApiModelProperty("事故ID")
    private Long incidentId;

    @ApiModelProperty("处理节点：REPORT/HANDLE/REVIEW/CLOSE")
    private String node;

    @ApiModelProperty("节点名称")
    private String nodeName;

    @ApiModelProperty("处理人ID")
    private Long handlerId;

    @ApiModelProperty("处理人姓名")
    private String handlerName;

    @ApiModelProperty("处理意见")
    private String opinion;

    @ApiModelProperty("处理时间 yyyy-MM-dd HH:mm:ss")
    private String createTime;
}
