package com.xfyl.mapper;

import com.xfyl.entity.Device;
import com.xfyl.vo.DeviceVo;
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

    /**
     * 修改点：新增按老人查询其绑定设备名称的能力。
     * 用于 C 端健康监测接口的数据归属过滤：只允许家属查看自己绑定老人身上的设备数据，
     * 避免「任意登录态即可分页拉取全机构老人体征数据」的隐私泄露。
     *
     * @param elderIds 老人id列表，不可为空
     * @return 这些老人绑定的设备名称列表
     */
    List<String> selectDeviceNamesByElderIds(@Param("elderIds") List<Long> elderIds);
}