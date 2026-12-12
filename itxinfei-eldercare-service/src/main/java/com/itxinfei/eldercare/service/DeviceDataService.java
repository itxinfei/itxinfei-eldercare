package com.itxinfei.eldercare.service;

import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.dto.DeviceDataDto;
import com.itxinfei.eldercare.vo.DeviceDataVo;

import java.time.LocalDateTime;
import java.util.List;

public interface DeviceDataService {

    /**
     * 按老人 id 列表查询其绑定的设备名称（供 C 端健康监测数据归属过滤）
     *
     * @param elderIds 老人 id 列表
     * @return 设备名称列表
     */
    List<String> selectDeviceNamesByElderIds(List<Long> elderIds);

    /**
     * 判断本机构是否存在指定设备
     *
     * @param deviceName 设备名称
     * @return 存在返回 true
     */
    boolean existByDeviceName(String deviceName);

    /**
     * 创建设备数据
     * @param deviceDataDto
     */
    void createDeviceData(DeviceDataDto deviceDataDto);

    /**
     * 读取设备数据
     * @param id
     * @return
     */
    DeviceDataVo readDeviceData(Long id);

    /**
     * 修改设备数据
     * @param id
     * @param deviceDataDto
     */
    void updateDeviceData(Long id, DeviceDataDto deviceDataDto);

    /**
     * 删除
     * @param id
     */
    void deleteDeviceData(Long id);

    /**
     * 分页查询
     * @param pageNum
     * @param pageSize
     * @param status
     * @param deviceName
     * @param accessLocation
     * @param locationType
     * @param functionId
     * @param startTime
     * @param endTime
     * @return
     */
    PageResponse<DeviceDataVo> getDeviceDataPage(Integer pageNum, Integer pageSize, Integer status, String deviceName, String accessLocation, Integer locationType, String functionId, LocalDateTime startTime, LocalDateTime endTime);

    /**
     * 按周统计设备数据
     * @param pageNum
     * @param pageSize
     * @param status
     * @param deviceName
     * @param accessLocation
     * @param locationType
     * @param functionId
     * @param time
     * @param time1
     * @return
     */
    PageResponse<DeviceDataVo> getDeviceWeekDataPage(Integer pageNum, Integer pageSize, Integer status, String deviceName, String accessLocation, Integer locationType, String functionId, LocalDateTime time, LocalDateTime time1);
}
