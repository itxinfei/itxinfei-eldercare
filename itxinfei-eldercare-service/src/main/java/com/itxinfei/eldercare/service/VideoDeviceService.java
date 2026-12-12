package com.itxinfei.eldercare.service;

import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.dto.VideoDeviceDto;
import com.itxinfei.eldercare.vo.VideoDeviceVo;

/**
 * 视频监控设备服务接口。
 */
public interface VideoDeviceService {

    /**
     * 分页查询视频设备。
     *
     * @param pageNum    页码
     * @param pageSize   每页数量
     * @param deviceName 设备名称（模糊）
     * @param location   安装位置（模糊）
     * @param platform   视频平台类型
     * @return 分页结果
     */
    PageResponse<VideoDeviceVo> page(Integer pageNum, Integer pageSize, String deviceName, String location, String platform);

    /**
     * 新增视频设备。
     *
     * @param videoDeviceDto 视频设备
     */
    void insert(VideoDeviceDto videoDeviceDto);

    /**
     * 修改视频设备。
     *
     * @param id             主键
     * @param videoDeviceDto 视频设备
     */
    void update(Long id, VideoDeviceDto videoDeviceDto);

    /**
     * 删除视频设备。
     *
     * @param id 主键
     */
    void delete(Long id);

    /**
     * 查询视频设备详情。
     *
     * @param id 主键
     * @return 视频设备
     */
    VideoDeviceVo detail(Long id);

}
