package com.itxinfei.eldercare.entity;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 配比缺口预警库（14.5.119 / FR-3.30.05）。
 * <p>
 * 阈值走 rule_config_suggested：staffing.threshold.{等级code} → maxEldersPerCaregiver
 * （每名护理员可负责老人数上限，比例 1:N）；初始参考默认值待 Q-231 书面确认。
 * 系统只做校验留痕，不替代排班决策。
 *
 * @author itxinfei-eldercare
 */
@Data
@ApiModel(value = "StaffingAlert对象", description = "配比缺口预警")
public class StaffingAlert {

    @ApiModelProperty(value = "主键")
    private Long id;

    @ApiModelProperty(value = "预警编号")
    private String alertNo;

    @ApiModelProperty(value = "班次ID（FR-3.24.01 落地后回填）")
    private Long shiftId;

    @ApiModelProperty(value = "班次日期")
    private LocalDate shiftDate;

    @ApiModelProperty(value = "班次编码")
    private String shiftCode;

    @ApiModelProperty(value = "班次名称")
    private String shiftName;

    @ApiModelProperty(value = "护理等级code（对应 nursing_level.name）")
    private String careLevel;

    @ApiModelProperty(value = "该等级老人数")
    private Integer elderCount;

    @ApiModelProperty(value = "实际在岗护理员数")
    private Integer careCount;

    @ApiModelProperty(value = "按阈值所需最少护理员数")
    private Integer requiredCareCount;

    @ApiModelProperty(value = "缺口=所需-实际")
    private Integer gap;

    @ApiModelProperty(value = "本次所用阈值（每护理员负责老人数上限）")
    private Integer maxEldersPerCaregiver;

    @ApiModelProperty(value = "状态：PENDING未豁免/EXEMPTED已豁免")
    private String status;

    @ApiModelProperty(value = "豁免原因")
    private String exemptReason;

    @ApiModelProperty(value = "备注")
    private String remark;

    @ApiModelProperty(value = "校验时刻")
    private LocalDateTime alertTime;

    @ApiModelProperty(value = "创建时间")
    private LocalDateTime createTime;

    @ApiModelProperty(value = "更新时间")
    private LocalDateTime updateTime;

    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @ApiModelProperty(value = "查询条件：起始时刻（alert_time >=）", hidden = true)
    private LocalDateTime startTime;

    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @ApiModelProperty(value = "查询条件：结束时刻（alert_time <=）", hidden = true)
    private LocalDateTime endTime;
}
