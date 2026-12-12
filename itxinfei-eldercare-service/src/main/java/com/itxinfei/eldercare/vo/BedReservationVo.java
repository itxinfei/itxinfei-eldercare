package com.itxinfei.eldercare.vo;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

/**
 * 床位预定列表项（14.5.97 / FR-3.23.02）。
 *
 * @author itxinfei-eldercare
 */
@Data
@ApiModel("床位预定列表项")
public class BedReservationVo {

    /** 预定ID */
    @ApiModelProperty("预定ID")
    private Long id;

    /** 预定编号 */
    @ApiModelProperty("预定编号")
    private String reservationNo;

    /** 线索ID */
    @ApiModelProperty("线索ID")
    private Long leadId;

    /** 线索姓名 */
    @ApiModelProperty("线索姓名")
    private String leadName;

    /** 床位ID */
    @ApiModelProperty("床位ID")
    private Long bedId;

    /** 床位编号 */
    @ApiModelProperty("床位编号")
    private String bedNumber;

    /** 预定生效日期（yyyy-MM-dd） */
    @ApiModelProperty("预定生效日期")
    private String reserveStartDate;

    /** 保留天数 */
    @ApiModelProperty("保留天数")
    private Integer keepDays;

    /** 到期时间（yyyy-MM-dd HH:mm:ss） */
    @ApiModelProperty("到期时间")
    private String expireTime;

    /** 状态码 */
    @ApiModelProperty("状态码")
    private Integer status;

    /** 状态名 */
    @ApiModelProperty("状态名")
    private String statusName;

    /** 备注 */
    @ApiModelProperty("备注")
    private String remark;

    /** 创建时间（yyyy-MM-dd HH:mm:ss） */
    @ApiModelProperty("创建时间")
    private String createTime;
}
