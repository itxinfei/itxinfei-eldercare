package com.itxinfei.eldercare.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.itxinfei.eldercare.base.BaseEntity;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;
import lombok.EqualsAndHashCode;

import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 重大事故隐患核查记录实体（14.5.124 / FR-3.30.07）。追加写，不改不删。
 * <p>
 * 状态机（F07-1）：0 未核查 / 1 核查中 / 2 符合 / 3 不符合 / 4 整改中 / 5 已销项。
 * 幂等（q3_a）：同一要素同一周期起始日只允许一次核查，重复提交直接拒绝。
 * 红线：hit_level 仅作提示，不输出「自动判定合规」结论。
 *
 * @author itxinfei-eldercare
 */
@Data
@EqualsAndHashCode(callSuper = true)
@ApiModel("重大事故隐患核查记录")
public class HazardCheckRecord extends BaseEntity {

    @ApiModelProperty("要素ID（hazard_element_suggested.id）")
    private Long elementId;

    @ApiModelProperty("要素编码快照")
    private String elementCode;

    @ApiModelProperty("要素名称快照")
    private String elementName;

    @ApiModelProperty("要素类型快照：1直接/2综合/3排除")
    private String elementType;

    @ApiModelProperty(value = "核查周期起始日（与要素组成唯一键）", required = true)
    private LocalDate checkPeriodStart;

    @ApiModelProperty("核查周期结束日")
    private LocalDate checkPeriodEnd;

    @ApiModelProperty(value = "核查结果：1符合/2不符合/3不适用", required = true)
    private String result;

    @ApiModelProperty("证据附件索引（OSS key，多个用英文逗号分隔）")
    private String evidence;

    @ApiModelProperty("核查人（sys_user.id）")
    private Long operatorId;

    @ApiModelProperty("核查人姓名快照")
    private String operatorName;

    @ApiModelProperty("核查时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime checkTime;

    @ApiModelProperty("命中级别：0无/1疑似重大隐患（直接判定不符合）/2综合判定提示（去重≥阈值）")
    private String hitLevel;

    @ApiModelProperty("状态：0未核查/1核查中/2符合/3不符合/4整改中/5已销项（F07-1）")
    private String status;

    @ApiModelProperty("整改期限（生成工单时写入）")
    private LocalDate rectifyDeadline;

    @ApiModelProperty("备注")
    private String remark;

    @ApiModelProperty("删除标记：0正常/1删除")
    private String delFlag;

    // ---- 以下仅为查询条件（不入库） ----

    @JsonIgnore
    @ApiModelProperty(hidden = true)
    private String keyword;

    @DateTimeFormat(pattern = "yyyy-MM-dd")
    @JsonIgnore
    @ApiModelProperty(hidden = true)
    private LocalDate periodStartFrom;

    @DateTimeFormat(pattern = "yyyy-MM-dd")
    @JsonIgnore
    @ApiModelProperty(hidden = true)
    private LocalDate periodStartTo;
}
