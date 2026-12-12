package com.itxinfei.eldercare.vo;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 绩效展示对象。
 *
 * @author itxinfei-eldercare
 */
@Data
@ApiModel("绩效展示")
public class PerformanceVo implements Serializable {

    @ApiModelProperty("主键")
    private Long id;

    @ApiModelProperty("员工ID")
    private Long staffId;

    @ApiModelProperty("员工姓名")
    private String staffName;

    @ApiModelProperty("考核周期 yyyy-MM")
    private String period;

    @ApiModelProperty("总分")
    private BigDecimal score;

    @ApiModelProperty("指标明细 JSON")
    private String indicatorItems;

    @ApiModelProperty("评级 A/B/C/D")
    private String grade;

    @ApiModelProperty("状态：0草稿/1已确认")
    private String perfStatus;

    @ApiModelProperty("状态名称")
    private String perfStatusName;

    @ApiModelProperty("确认时间")
    private String confirmTime;

    @ApiModelProperty("备注")
    private String remark;

    @ApiModelProperty("创建时间")
    private String createTime;
}
