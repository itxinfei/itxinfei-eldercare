package com.itxinfei.eldercare.dto;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.time.LocalDate;

/**
 * 隐患整改措施填报入参（14.5.124 / FR-3.30.07）。
 *
 * @author itxinfei-eldercare
 */
@Data
@ApiModel("隐患整改措施填报入参")
public class HazardRectifyUpdateDto {

    @ApiModelProperty(value = "整改措施正文", required = true)
    private String rectification;

    @ApiModelProperty("整改期限")
    @DateTimeFormat(pattern = "yyyy-MM-dd")
    @JsonFormat(pattern = "yyyy-MM-dd", timezone = "GMT+8")
    private LocalDate dueDate;

    @ApiModelProperty("备注")
    private String remark;
}
