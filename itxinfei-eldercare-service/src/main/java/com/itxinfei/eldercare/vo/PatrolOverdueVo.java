package com.itxinfei.eldercare.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 分级巡查逾期清单视图（14.5.123 / FR-3.30.06）。字段与实体同名以便 BeanUtil 拷贝。
 * <p>
 * 全站口径：所有时间字段统一 {@code yyyy-MM-dd HH:mm:ss}；实体直出时 BaseEntity 的
 * createTime/updateTime 会退回 ISO，因此分页与详情必须经本 VO 输出。
 *
 * @author itxinfei-eldercare
 */
@Data
@ApiModel("分级巡查逾期清单")
public class PatrolOverdueVo {

    @ApiModelProperty("主键")
    private Long id;

    @ApiModelProperty("创建时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime createTime;

    @ApiModelProperty("更新时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime updateTime;

    @ApiModelProperty("巡查计划ID")
    private Long planId;

    @ApiModelProperty("老人ID")
    private Long elderId;

    @ApiModelProperty("老人姓名快照")
    private String elderName;

    @ApiModelProperty("床位号快照")
    private String bedNumber;

    @ApiModelProperty("护理等级名快照")
    private String levelName;

    @ApiModelProperty("原计划时点")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime planTime;

    @ApiModelProperty("判定逾期时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime overdueTime;

    @ApiModelProperty("责任人（排班护理员快照；无排班为护理管理员）")
    private String ownerName;

    @ApiModelProperty("状态：0待处理/1已处理")
    private String status;

    @ApiModelProperty("处理人姓名快照")
    private String handleOperatorName;

    @ApiModelProperty("处理时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime handleTime;

    @ApiModelProperty("处理说明")
    private String handleRemark;
}
