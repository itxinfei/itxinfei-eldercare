package com.itxinfei.eldercare.dto;

import com.itxinfei.eldercare.base.BaseEntity;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 请假管理列表查询DTO
 * 修改点：继承 BaseEntity 以提供 getParams()，使 @DataScope 切面能将部门隔离 SQL 注入到 params.dataScope，
 * 否则切面检测到参数非 BaseDto/BaseEntity 子类会跳过注入，请假列表查询无法按部门隔离（越权查看他部门数据）。
 */
@Data
public class LeaveQueryDto extends BaseEntity {

    /**
     * 请假编码
     */
    @ApiModelProperty(value = "请假编码")
    private String leaveCode;

    /**
     * 老人姓名
     */
    @ApiModelProperty(value = "老人姓名")
    private String name;

    /**
     * 身份证号
     */
    @ApiModelProperty(value = "身份证号")
    private String idCardNo;

    /**
     * 开始时间
     */
    @ApiModelProperty(value = "开始时间")
    private LocalDateTime startTime;

    /**
     * 结束时间
     */
    @ApiModelProperty(value = "结束时间")
    private LocalDateTime endTime;

    /**
     * 当前页
     */
    @ApiModelProperty(value = "当前页")
    private Integer pageNum;

    /**
     * 每页条数
     */
    @ApiModelProperty(value = "每页条数")
    private Integer pageSize;
}
