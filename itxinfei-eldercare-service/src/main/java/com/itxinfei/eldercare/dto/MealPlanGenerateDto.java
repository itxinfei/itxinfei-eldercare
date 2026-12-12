package com.itxinfei.eldercare.dto;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;
import java.util.List;

/**
 * 周配餐计划生成入参（14.5.125 / FR-3.30.10）。
 * <p>
 * levelNames 不传 = 取全部在住等级；传了则只处理指定等级。
 *
 * @author itxinfei-eldercare
 */
@Data
@ApiModel("周配餐计划生成入参")
public class MealPlanGenerateDto {

    @NotNull(message = "请选择周起始日")
    @DateTimeFormat(pattern = "yyyy-MM-dd")
    @ApiModelProperty(value = "周起始日（周一）", required = true)
    private LocalDate weekStart;

    @ApiModelProperty("指定等级（不传 = 全部在住等级）")
    private List<String> levelNames;
}
