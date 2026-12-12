package com.itxinfei.eldercare.mapper;

import com.github.pagehelper.Page;
import com.itxinfei.eldercare.entity.DeviceData;
import com.itxinfei.eldercare.vo.DeviceDataVo;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface DeviceDataMapper {

    int deleteByPrimaryKey(Long id);

    int insert(DeviceData record);

    int insertSelective(DeviceData record);

    DeviceData selectByPrimaryKey(Long id);

    int updateByPrimaryKeySelective(DeviceData record);

    int updateByPrimaryKey(DeviceData record);

    int batchInsert(@Param("list") List<DeviceData> list);

    Page<DeviceDataVo> page(@Param("status") Integer status, @Param("deviceName") String deviceName, @Param("accessLocation") String accessLocation, @Param("locationType") Integer locationType, @Param("functionId")String functionId, @Param("startTime") LocalDateTime startTime, @Param("endTime") LocalDateTime endTime);

    Page<DeviceDataVo> pageWeek(@Param("status") Integer status, @Param("deviceName") String deviceName, @Param("accessLocation") String accessLocation, @Param("locationType") Integer locationType, @Param("functionId")String functionId, @Param("startTime") LocalDateTime startTime, @Param("endTime") LocalDateTime endTime);

    /**
     * 清理过期的非告警设备上报数据
     * 修改点：原 SQL 为 {@code delete from device_data where status != 2}，
     * 无时间窗口、无条数限制，一次执行会清空全部历史数据并可能长时间锁表。
     * 现改为「仅删除保留期之前的数据」+「单批限量」，由调度任务循环调用直至删完。
     *
     * @param expireTime 过期时间点，早于该时间的记录才会被删除
     * @param batchSize  单批最大删除条数
     * @return 本批实际删除条数
     */
    @Delete("delete from device_data where status != 2 and create_time &lt; #{expireTime} limit #{batchSize}")
    int clearExpiredDeviceData(@Param("expireTime") LocalDateTime expireTime, @Param("batchSize") int batchSize);
}