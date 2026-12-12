package com.itxinfei.eldercare.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 重大事故隐患核查记录视图（14.5.124 / FR-3.30.07）。
 * <p>
 * 分页与详情统一走本 VO：实体直出时 BaseEntity 的 createTime/updateTime 会退回 ISO，
 * 与全站 {@code yyyy-MM-dd HH:mm:ss} 口径不一致。
 *
 * @author itxinfei-eldercare
 */
@Data
@ApiModel("重大事故隐患核查记录")
public class HazardCheckRecordVo {

    @ApiModelProperty("主键")
    private Long id;

    @ApiModelProperty("创建时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime createTime;

    @ApiModelProperty("更新时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime updateTime;

    @ApiModelProperty("要素ID")
    private Long elementId;

    @ApiModelProperty("要素编码快照")
    private String elementCode;

    @ApiModelProperty("要素名称快照")
    private String elementName;

    @ApiModelProperty("要素类型快照：1直接/2综合/3排除")
    private String elementType;

    @ApiModelProperty("核查周期起始日")
    private LocalDate checkPeriodStart;

    @ApiModelProperty("核查周期结束日")
    private LocalDate checkPeriodEnd;

    @ApiModelProperty("核查结果：1符合/2不符合/3不适用")
    private String result;

    @ApiModelProperty("证据附件索引")
    private String evidence;

    @ApiModelProperty("核查人姓名快照")
    private String operatorName;

    @ApiModelProperty("核查时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime checkTime;

    @ApiModelProperty("命中级别：0无/1疑似重大隐患/2综合判定提示")
    private String hitLevel;

    @ApiModelProperty("状态：0未核查/1核查中/2符合/3不符合/4整改中/5已销项")
    private String status;

    @ApiModelProperty("整改期限")
    private LocalDate rectifyDeadline;

    @ApiModelProperty("备注")
    private String remark;

    // ---- 关联工单信息（命中才有） ----

    @ApiModelProperty("整改工单ID（未命中为 null）")
    private Long rectifyId;

    @ApiModelProperty("整改工单状态：0待整改/1整改中/2已销项")
    private String rectifyStatus;

    @ApiModelProperty("销项人姓名快照")
    private String closeOperatorName;

    @ApiModelProperty("完成时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime finishTime;
}
