package com.itxinfei.eldercare.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.github.pagehelper.Page;
import com.itxinfei.eldercare.entity.VideoDevice;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 视频监控设备 Mapper。
 */
@Mapper
public interface VideoDeviceMapper extends BaseMapper<VideoDevice> {

    /**
     * 分页查询
     *
     * @param deviceName 设备名称（模糊）
     * @param location   安装位置（模糊）
     * @param platform   视频平台类型
     * @return 分页结果
     */
    Page<VideoDevice> page(@Param("deviceName") String deviceName, @Param("location") String location,
                           @Param("platform") String platform);

}
