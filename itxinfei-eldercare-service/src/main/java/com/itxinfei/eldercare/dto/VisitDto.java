package com.itxinfei.eldercare.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.itxinfei.eldercare.base.BaseDto;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDateTime;

@Data
public class VisitDto extends BaseDto {

    @ApiModelProperty("来访人")
    @NotBlank(message = "来访人不能为空")
    private String name;

    @ApiModelProperty("来访人手机号")
    @NotBlank(message = "来访人手机号不能为空")
    private String mobile;

    @ApiModelProperty("时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @NotNull(message = "来访时间不能为空")
    private LocalDateTime time;

    @ApiModelProperty("探访人")
    private String visitor;

    @ApiModelProperty("来访类型，0：参观来访，1：探访来访")
    private Integer type;

    @ApiModelProperty("来访状态，0：待报道，1：已完成，2：取消，3：过期")
    private Integer status;

}
