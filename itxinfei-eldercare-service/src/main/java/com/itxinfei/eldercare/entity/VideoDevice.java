package com.itxinfei.eldercare.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.itxinfei.eldercare.base.BaseEntity;
import lombok.Data;

/**
 * 视频监控设备实体。
 * <p>
 * 独立于 IoT 设备表（device），用于维护视频监控设备台账与播放地址。
 * 平台凭证（如萤石云 AppKey）未配置时，仅维护设备信息与播放地址字段，
 * 具体平台接入后可复用 streamUrl 完成播放。
 */
@Data
@TableName("video_device")
public class VideoDevice extends BaseEntity {

    /**
     * 设备名称
     */
    private String deviceName;

    /**
     * 安装位置（如：3号楼2层走廊）
     */
    private String location;

    /**
     * 视频平台类型：none / rtsp / hls / ezviz
     */
    private String platform;

    /**
     * 播放地址（HLS m3u8 / RTSP / 平台播放地址）
     */
    private String streamUrl;

    /**
     * 在线状态：0 离线，1 在线
     */
    private Integer onlineStatus;

    /**
     * 启用状态：0 停用，1 启用
     */
    private Integer status;

}
