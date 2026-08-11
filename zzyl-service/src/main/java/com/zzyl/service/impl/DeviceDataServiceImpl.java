package com.zzyl.service.impl;

import cn.hutool.core.bean.BeanUtil;
import com.alibaba.fastjson.JSON;
import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import com.zzyl.base.PageResponse;
import com.zzyl.dto.DeviceDataDto;
import com.zzyl.entity.DeviceData;
import com.zzyl.entity.User;
import com.zzyl.mapper.DeviceDataMapper;
import com.zzyl.mapper.DeviceMapper;
import com.zzyl.service.DeviceDataService;
import com.zzyl.utils.UserThreadLocal;
import com.zzyl.vo.DeviceDataVo;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class DeviceDataServiceImpl implements DeviceDataService {

    @Resource
    private DeviceDataMapper deviceDataMapper;

    @Resource
    private DeviceMapper deviceMapper;

    @Override
    public List<String> selectDeviceNamesByElderIds(List<Long> elderIds) {
        return deviceMapper.selectDeviceNamesByElderIds(elderIds);
    }

    @Override
    public boolean existByDeviceName(String deviceName) {
        return deviceMapper.existByDeviceName(deviceName);
    }

    @Override
    public void createDeviceData(DeviceDataDto deviceDataDto) {
        // 修改点：防御 null 入参，避免 BeanUtil.toBean(null) 产生的空实体直接落库
        if (deviceDataDto == null) {
            throw new com.zzyl.exception.BaseException("设备数据不能为空");
        }
        deviceDataMapper.insert(BeanUtil.toBean(deviceDataDto, DeviceData.class));
    }

    @Override
    public DeviceDataVo readDeviceData(Long id) {
        DeviceData deviceData = deviceDataMapper.selectByPrimaryKey(id);
        if (deviceData == null) {
            return null;
        }
        return BeanUtil.toBean(deviceData, com.zzyl.vo.DeviceDataVo.class);
    }

    @Override
    public void updateDeviceData(Long id, DeviceDataDto deviceDataDto) {
        DeviceData deviceData = BeanUtil.toBean(deviceDataDto, DeviceData.class);
        //从当前线程中获取用户数据
        String subject = UserThreadLocal.getSubject();
        // 修改点：未登录/上下文缺失时 subject 为空，直接 JSON.parseObject 会 NPE，做防空处理
        if (cn.hutool.core.util.StrUtil.isNotBlank(subject)) {
            User user = JSON.parseObject(subject, User.class);
            if (user != null) {
                deviceData.setProcessor(user.getRealName());
            }
        }
        deviceData.setStatus("3");
        deviceData.setId(id);
        deviceDataMapper.updateByPrimaryKeySelective(deviceData);
    }

    @Override
    public void deleteDeviceData(Long id) {
        deviceDataMapper.deleteByPrimaryKey(id);
    }

    @Override
    public PageResponse<DeviceDataVo> getDeviceDataPage(Integer pageNum, Integer pageSize, Integer status, String deviceName, String accessLocation, Integer locationType, String functionId, LocalDateTime startTime, LocalDateTime endTime) {
        PageHelper.startPage(pageNum, pageSize);
        Page<DeviceDataVo> page = deviceDataMapper.page(status, deviceName, accessLocation, locationType, functionId, startTime, endTime);
        return PageResponse.of(page, DeviceDataVo.class);
    }

    @Override
    public PageResponse<DeviceDataVo> getDeviceWeekDataPage(Integer pageNum, Integer pageSize, Integer status, String deviceName, String accessLocation, Integer locationType, String functionId, LocalDateTime startTime, LocalDateTime endTime) {
        PageHelper.startPage(pageNum, pageSize);
        Page<DeviceDataVo> page = deviceDataMapper.pageWeek(status, deviceName, accessLocation, locationType, functionId, startTime, endTime);
        return PageResponse.of(page, DeviceDataVo.class);
    }
}
