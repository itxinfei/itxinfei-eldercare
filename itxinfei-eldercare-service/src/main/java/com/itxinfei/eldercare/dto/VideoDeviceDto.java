package com.itxinfei.eldercare.dto;

import com.itxinfei.eldercare.base.BaseDto;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 视频监控设备 DTO。
 */
@Data
@ApiModel(description = "视频监控设备")
public class VideoDeviceDto extends BaseDto {

    /**
     * 设备名称
     */
    @NotBlank(message = "设备名称不能为空")
    @Size(max = 100, message = "设备名称不能超过100个字符")
    @ApiModelProperty(value = "设备名称", required = true)
    private String deviceName;

    /**
     * 安装位置
     */
    @Size(max = 100, message = "安装位置不能超过100个字符")
    @ApiModelProperty(value = "安装位置")
    private String location;

    /**
     * 视频平台类型：none / rtsp / hls / ezviz
     */
    @Size(max = 20, message = "视频平台类型不合法")
    @ApiModelProperty(value = "视频平台类型")
    private String platform;

    /**
     * 播放地址（HLS m3u8 / RTSP / 平台播放地址）
     */
    @Size(max = 500, message = "播放地址不能超过500个字符")
    @ApiModelProperty(value = "播放地址")
    private String streamUrl;

    /**
     * 在线状态：0 离线，1 在线
     */
    @ApiModelProperty(value = "在线状态")
    private Integer onlineStatus;

    /**
     * 启用状态：0 停用，1 启用
     */
    @ApiModelProperty(value = "启用状态")
    private Integer status;

}
