package com.itxinfei.eldercare.vo;

import com.itxinfei.eldercare.base.BaseEntity;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

/**
 * 视频监控设备 VO。
 */
@Data
@ApiModel(description = "视频监控设备")
public class VideoDeviceVo extends BaseEntity {

    /**
     * 设备名称
     */
    @ApiModelProperty(value = "设备名称")
    private String deviceName;

    /**
     * 安装位置
     */
    @ApiModelProperty(value = "安装位置")
    private String location;

    /**
     * 视频平台类型：none / rtsp / hls / ezviz
     */
    @ApiModelProperty(value = "视频平台类型")
    private String platform;

    /**
     * 播放地址（HLS m3u8 / RTSP / 平台播放地址）
     */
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
