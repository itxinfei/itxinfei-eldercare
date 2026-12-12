package com.itxinfei.eldercare.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.itxinfei.eldercare.base.BaseDto;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@ApiModel(description = "订单信息")
public class OrderDto extends BaseDto {

    @ApiModelProperty(value = "支付状态")
    private Byte paymentStatus;

    @ApiModelProperty(value = "订单金额")
    @NotNull(message = "订单金额不能为空")
    private BigDecimal amount;

    @ApiModelProperty(value = "项目ID")
    @NotNull(message = "项目ID不能为空")
    private Long projectId;

    @ApiModelProperty(value = "老人ID")
    @NotNull(message = "老人ID不能为空")
    private Long elderId;

    @ApiModelProperty(value = "预计到达时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime estimatedArrivalTime;

}

