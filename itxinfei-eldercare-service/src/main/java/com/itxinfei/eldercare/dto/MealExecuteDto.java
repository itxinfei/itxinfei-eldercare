package com.itxinfei.eldercare.dto;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;

/**
 * 配餐执行登记入参（14.5.125 / FR-3.30.10）。追加写。
 * <p>
 * 守卫（q3_a）：计划必须已发布；abnormal=1 时异常说明必填。
 *
 * @author itxinfei-eldercare
 */
@Data
@ApiModel("配餐执行登记入参")
public class MealExecuteDto {

    @NotNull(message = "计划ID不能为空")
    @ApiModelProperty(value = "计划ID", required = true)
    private Long planId;

    @ApiModelProperty("明细ID（整单登记可为空）")
    private Long itemId;

    @NotNull(message = "请选择执行日期")
    @DateTimeFormat(pattern = "yyyy-MM-dd")
    @ApiModelProperty(value = "执行日期", required = true)
    private LocalDate executeDate;

    @ApiModelProperty("餐次：1早餐/2午餐/3晚餐/4加餐")
    private String mealTime;

    @ApiModelProperty("实际供餐（菜品/数量）")
    private String actual;

    @ApiModelProperty("是否异常：0无/1有")
    private String abnormal;

    @ApiModelProperty("异常说明（abnormal=1 时必填）")
    private String abnormalDesc;

    @ApiModelProperty("证据附件索引（OSS key，多个用英文逗号分隔）")
    private String evidence;

    @ApiModelProperty("备注")
    private String remark;
}
