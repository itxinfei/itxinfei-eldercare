package com.itxinfei.xfyl.service.impl;

import cn.hutool.core.bean.BeanUtil;
import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import com.itxinfei.xfyl.base.PageResponse;
import com.itxinfei.xfyl.dto.VideoDeviceDto;
import com.itxinfei.xfyl.entity.VideoDevice;
import com.itxinfei.xfyl.mapper.VideoDeviceMapper;
import com.itxinfei.xfyl.service.VideoDeviceService;
import com.itxinfei.xfyl.utils.DefaultValueUtil;
import com.itxinfei.xfyl.vo.VideoDeviceVo;
import org.springframework.stereotype.Service;

import jakarta.annotation.Resource;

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
        videoDevice.setStatus(DefaultValueUtil.defaultStatus(videoDevice.getStatus()));
        videoDevice.setOnlineStatus(DefaultValueUtil.defaultOnlineStatus(videoDevice.getOnlineStatus()));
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
        // 修改点：视频设备不存在时返回 null，避免 NPE
        if (videoDevice == null) {
            return null;
        }
        return BeanUtil.toBean(videoDevice, VideoDeviceVo.class);
    }
}
