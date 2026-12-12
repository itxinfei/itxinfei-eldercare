package com.itxinfei.eldercare.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;

/**
 * 隐患核查提交入参（14.5.124 / FR-3.30.07）。
 * <p>
 * 周期起始日不传默认取今日；周期长度按要素 {@code check_cycle_days} 推算。
 * 同要素同周期重复提交由后端唯一键前置判定拒绝（q3_a）。
 *
 * @author itxinfei-eldercare
 */
@Data
@ApiModel("隐患核查提交入参")
public class HazardCheckDto {

    @ApiModelProperty(value = "要素ID", required = true)
    private Long elementId;

    @ApiModelProperty("核查周期起始日（默认今日）")
    @DateTimeFormat(pattern = "yyyy-MM-dd")
    @JsonFormat(pattern = "yyyy-MM-dd", timezone = "GMT+8")
    private LocalDate checkPeriodStart;

    @ApiModelProperty(value = "核查结果：1符合/2不符合/3不适用", required = true)
    private String result;

    @ApiModelProperty("证据附件索引（OSS key，多个用英文逗号分隔）")
    private String evidence;

    @ApiModelProperty("备注")
    private String remark;
}
