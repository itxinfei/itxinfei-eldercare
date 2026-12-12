package com.itxinfei.eldercare.vo;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.util.List;

/**
 * 事故详情聚合 VO（14.5.98 + 14.5.99）。
 *
 * @author itxinfei-eldercare
 */
@Data
@ApiModel("事故详情VO")
public class IncidentDetailVo {

    @ApiModelProperty("事故主记录")
    private IncidentVo incident;

    @ApiModelProperty("处理留痕")
    private List<IncidentHandleVo> handles;

    @ApiModelProperty("责任认定（含整改措施，未认定时为空）")
    private AccountabilityVo accountability;
}
