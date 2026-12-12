package com.itxinfei.eldercare.service.impl;

import cn.hutool.core.bean.BeanUtil;
import com.alibaba.fastjson.JSON;
import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.dto.DeviceDataDto;
import com.itxinfei.eldercare.entity.DeviceData;
import com.itxinfei.eldercare.entity.User;
import com.itxinfei.eldercare.mapper.DeviceDataMapper;
import com.itxinfei.eldercare.mapper.DeviceMapper;
import com.itxinfei.eldercare.service.DeviceDataService;
import com.itxinfei.eldercare.utils.UserThreadLocal;
import com.itxinfei.eldercare.vo.DeviceDataVo;
import org.springframework.stereotype.Service;

import jakarta.annotation.Resource;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class DeviceDataServiceImpl implements DeviceDataService {

    @Resource
    private DeviceDataMapper deviceDataMapper;

    @Resource
    private DeviceMapper deviceMapper;

    /**
     * 修改点：注入单独同意服务，用于设备数据写入前的采集侧授权校验（FR-3.28.01）
     */
    @Resource
    private com.itxinfei.eldercare.service.ConsentService consentService;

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
            throw new com.itxinfei.eldercare.exception.BaseException("设备数据不能为空");
        }
        // 修改点：采集侧单独同意拦截（FR-3.28.01 / Q-212）——设备绑定老人时，
        // 写「体征监测」数据前须存在有效单独同意；未绑老人的设备不拦。开关见运营规则 consent.collect.enforce。
        consentService.assertDeviceDataCollectable(deviceDataDto.getDeviceName());
        deviceDataMapper.insert(BeanUtil.toBean(deviceDataDto, DeviceData.class));
    }

    @Override
    public DeviceDataVo readDeviceData(Long id) {
        DeviceData deviceData = deviceDataMapper.selectByPrimaryKey(id);
        if (deviceData == null) {
            return null;
        }
        return BeanUtil.toBean(deviceData, com.itxinfei.eldercare.vo.DeviceDataVo.class);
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
