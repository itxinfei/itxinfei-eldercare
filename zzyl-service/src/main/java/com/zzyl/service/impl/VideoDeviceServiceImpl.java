package com.zzyl.service.impl;

import cn.hutool.core.bean.BeanUtil;
import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import com.zzyl.base.PageResponse;
import com.zzyl.dto.VideoDeviceDto;
import com.zzyl.entity.VideoDevice;
import com.zzyl.mapper.VideoDeviceMapper;
import com.zzyl.service.VideoDeviceService;
import com.zzyl.vo.VideoDeviceVo;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;

/**
 * 视频监控设备服务实现。
 */
@Service
public class VideoDeviceServiceImpl implements VideoDeviceService {

    @Resource
    private VideoDeviceMapper videoDeviceMapper;

    @Override
    public PageResponse<VideoDeviceVo> page(Integer pageNum, Integer pageSize, String deviceName, String location, String platform) {
        PageHelper.startPage(pageNum, pageSize);
        Page<VideoDevice> page = videoDeviceMapper.page(deviceName, location, platform);
        return PageResponse.of(page, VideoDeviceVo.class);
    }

    @Override
    public void insert(VideoDeviceDto videoDeviceDto) {
        VideoDevice videoDevice = BeanUtil.toBean(videoDeviceDto, VideoDevice.class);
        videoDevice.setStatus(defaultStatus(videoDevice.getStatus()));
        videoDevice.setOnlineStatus(defaultOnlineStatus(videoDevice.getOnlineStatus()));
        videoDeviceMapper.insert(videoDevice);
    }

    @Override
    public void update(Long id, VideoDeviceDto videoDeviceDto) {
        // 修改点：以路径参数 id 为准覆盖请求体 id，防止越权修改他人设备
        VideoDevice videoDevice = BeanUtil.toBean(videoDeviceDto, VideoDevice.class);
        videoDevice.setId(id);
        videoDeviceMapper.updateById(videoDevice);
    }

    @Override
    public void delete(Long id) {
        videoDeviceMapper.deleteById(id);
    }

    @Override
    public VideoDeviceVo detail(Long id) {
        VideoDevice videoDevice = videoDeviceMapper.selectById(id);
        return BeanUtil.toBean(videoDevice, VideoDeviceVo.class);
    }

    /**
     * 启用状态默认值：新增时未传则启用。
     *
     * @param status 传入状态
     * @return 默认 1（启用）
     */
    private Integer defaultStatus(Integer status) {
        return status == null ? 1 : status;
    }

    /**
     * 在线状态默认值：新增时未传则离线。
     *
     * @param onlineStatus 传入在线状态
     * @return 默认 0（离线）
     */
    private Integer defaultOnlineStatus(Integer onlineStatus) {
        return onlineStatus == null ? 0 : onlineStatus;
    }
}
