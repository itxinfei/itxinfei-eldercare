package com.itxinfei.eldercare.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.itxinfei.eldercare.base.BaseDto;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDateTime;

@Data
public class ReservationDto extends BaseDto {

    /**
     * 预约人
     */
    @ApiModelProperty("预约人")
    @NotBlank(message = "预约人不能为空")
    private String name;

    /**
     * 预约人手机号
     */
    @ApiModelProperty("预约人手机号")
    @NotBlank(message = "预约人手机号不能为空")
    private String mobile;

    /**
     * 时间
     */
    @ApiModelProperty("时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @NotNull(message = "预约时间不能为空")
    private LocalDateTime time;

    /**
     * 探访人
     */
    @ApiModelProperty("探访人")
    private String visitor;

    /**
     * 预约类型，0：参观预约，1：探访预约
     */
    @ApiModelProperty("预约类型，0：参观预约，1：探访预约")
    private Integer type;

    /**
     * 预约状态，0：待报道，1：已完成，2：取消，3：过期
     */
    @ApiModelProperty("预约状态，0：待报道，1：已完成，2：取消，3：过期")
    private Integer status;


    @NotNull(message = "关联老人id不能为空")
    private Long elderId;
}
