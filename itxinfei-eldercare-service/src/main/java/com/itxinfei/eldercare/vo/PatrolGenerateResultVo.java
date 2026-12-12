package com.itxinfei.eldercare.vo;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 巡查计划生成结果（FR-3.30.06）。用于回执「生成了多少、跳过多少、有哪些告警」。
 *
 * @author itxinfei-eldercare
 */
@Data
@ApiModel("巡查计划生成结果")
public class PatrolGenerateResultVo {

    @ApiModelProperty("本次新增计划条数")
    private int generated = 0;

    @ApiModelProperty("已存在被幂等跳过的条数")
    private int duplicated = 0;

    @ApiModelProperty("因无已确认评估等级被跳过的老人数")
    private int skipped = 0;

    @ApiModelProperty("告警信息（如无排班、仅白班导致夜间无覆盖）")
    private List<String> warnings = new ArrayList<>();
}
