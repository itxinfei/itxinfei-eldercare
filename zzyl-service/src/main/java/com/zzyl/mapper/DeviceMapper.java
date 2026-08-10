package com.zzyl.mapper;

import com.zzyl.entity.Device;
import com.zzyl.vo.DeviceVo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface DeviceMapper {

    int deleteByDeviceId(@Param("deviceId") String id);

    int insert(Device record);

    Device selectByPrimaryKey(Long id);

    int updateByPrimaryKeySelective(Device record);

    List<DeviceVo> selectByDeviceIds(List<String> list);

    List<DeviceVo> selectByLocation(List<String> ids, int type);

    /**
     * 根据设备名称判断本机构是否存在该设备
     * @param deviceName 设备名称
     * @return 存在返回 true
     */
    boolean existByDeviceName(@Param("deviceName") String deviceName);
}