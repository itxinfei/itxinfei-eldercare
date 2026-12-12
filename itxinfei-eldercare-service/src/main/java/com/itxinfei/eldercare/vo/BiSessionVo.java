package com.itxinfei.eldercare.vo;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.io.Serializable;

/**
 * BI 会话列表 VO（14.5 FR-3.26.01）。
 *
 * @author itxinfei-eldercare
 */
@Data
@ApiModel(description = "BI 会话")
public class BiSessionVo implements Serializable {

    @ApiModelProperty(value = "主键")
    private Long id;

    @ApiModelProperty(value = "所属用户")
    private Long userId;

    @ApiModelProperty(value = "用户昵称")
    private String userName;

    @ApiModelProperty(value = "会话标题")
    private String title;

    @ApiModelProperty(value = "状态：0进行中/1已结束")
    private String status;

    @ApiModelProperty(value = "状态名称")
    private String statusName;

    @ApiModelProperty(value = "创建时间")
    private String createTime;
}
