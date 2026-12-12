package com.itxinfei.eldercare.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.itxinfei.eldercare.entity.PatrolRecord;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 分级巡查计划视图（14.5.123 / FR-3.30.06）。字段与实体同名以便 BeanUtil 拷贝，详情另带执行留痕。
 *
 * @author itxinfei-eldercare
 */
@Data
@ApiModel("分级巡查计划")
public class PatrolPlanVo {

    @ApiModelProperty("主键")
    private Long id;

    @ApiModelProperty("老人ID")
    private Long elderId;

    @ApiModelProperty("老人姓名快照")
    private String elderName;

    @ApiModelProperty("床位号快照")
    private String bedNumber;

    @ApiModelProperty("班次日期")
    private LocalDate shiftDate;

    @ApiModelProperty("班次：DAY白班/NIGHT夜班")
    private String shiftCode;

    @ApiModelProperty("关联排班ID")
    private Long shiftId;

    @ApiModelProperty("责任护理员")
    private String dutyStaffName;

    @ApiModelProperty("护理等级名")
    private String levelName;

    @ApiModelProperty("计划巡查时点")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime patrolTime;

    @ApiModelProperty("巡查间隔小时")
    private Integer intervalHours;

    @ApiModelProperty("夜间必查：0否/1是")
    private String nightRequired;

    @ApiModelProperty("状态：0待执行/1已执行/2逾期/3已处理")
    private String status;

    @ApiModelProperty("备注")
    private String remark;

    @ApiModelProperty("创建时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime createTime;

    @ApiModelProperty("执行留痕（仅详情返回）")
    private List<PatrolRecord> records;
}
