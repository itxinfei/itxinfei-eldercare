package com.itxinfei.eldercare.dto;

import com.itxinfei.eldercare.base.BaseDto;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 设备数据DTO
 */
@Data
public class DeviceDataDto extends BaseDto {

    /**
     * 处理结果
     */
    @ApiModelProperty(value = "处理结果")
    private String processingResult;

    /**
     * 处理者
     */
    @ApiModelProperty(value = "处理者")
    private String processor;

    /**
     * 处理时间
     */
    @ApiModelProperty(value = "处理时间")
    private LocalDateTime processingTime;

    /**
     * 修改点：补充设备名称（FR-3.28.01）。
     * 原 DTO 无设备标识，采集侧单独同意拦截无法把写入数据定位到被采集老人；
     * 补上后设备数据写入可按 device_name 找到绑定老人并校验「体征监测」单独同意。
     */
    @ApiModelProperty(value = "设备名称")
    private String deviceName;
}