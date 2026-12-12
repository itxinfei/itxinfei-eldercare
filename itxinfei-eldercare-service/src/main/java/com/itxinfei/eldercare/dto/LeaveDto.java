package com.itxinfei.eldercare.dto;

import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import jakarta.validation.constraints.NotBlank;
import java.time.LocalDateTime;

/**
 * 请假申请DTO
 */
@Data
public class LeaveDto {

    /**
     * 请假编码
     */
    @ApiModelProperty(value = "请假编码")
    @NotBlank(message = "请假编码不能为空")
    private String code;

    /**
     * 操作人id
     */
    @ApiModelProperty(value = "操作人id")
    @NotBlank(message = "操作人id不能为空")
    private String assigneeId;

    /**
     * 任务ID
     */
    @ApiModelProperty(value = "任务ID")
    @NotBlank(message = "任务ID不能为空")
    private String taskId;
}
