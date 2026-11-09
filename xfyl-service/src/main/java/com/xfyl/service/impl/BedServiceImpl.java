package com.xfyl.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.util.ObjectUtil;
import com.google.common.collect.Lists;
import com.xfyl.dto.BedDto;
import com.xfyl.entity.Bed;
import com.xfyl.exception.BaseException;
import com.xfyl.mapper.BedMapper;
import com.xfyl.mapper.DeviceMapper;
import com.xfyl.service.BedService;
import com.xfyl.vo.BedVo;
import com.xfyl.vo.DeviceVo;
import org.springframework.stereotype.Service;

import jakarta.annotation.Resource;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class BedServiceImpl implements BedService {

    @Resource
    BedMapper bedMapper;

    @Override
    public void addBed(BedDto bed) {
        Bed bed1 = BeanUtil.toBean(bed, Bed.class);
        bed1.setBedStatus(0);
        bedMapper.addBed(bed1);
    }

    @Override
    public void updateBed(BedDto bed) {
        BedVo bedById = getBedById(bed.getId());
        // 修改点：床位不存在时拦截，避免 NPE
        if (bedById == null) {
            throw new BaseException("床位不存在");
        }
        // 修改点：状态机守卫——已入住（bedStatus=1）床位不可被改回空闲（bedStatus=0），
        // 防止一床两卖（原实现可绕过状态机直接改状态）。
        if (Integer.valueOf(1).equals(bedById.getBedStatus())
                && ObjectUtil.isNotEmpty(bed.getBedStatus())
                && Integer.valueOf(0).equals(bed.getBedStatus())) {
            throw new BaseException("在住床位不可改为空闲，请先办理退住");
        }
        bedById.setSort(bed.getSort());
        bedById.setBedNumber(bed.getBedNumber());
        if (ObjectUtil.isNotEmpty(bed.getBedStatus())) {
            bedById.setBedStatus(bed.getBedStatus());
        }
        Bed bed1 = BeanUtil.toBean(bedById, Bed.class);
        bedMapper.updateBed(bed1);
    }

    @Override
    public void deleteBedById(Long id) {
        BedVo bedById = getBedById(id);
        // 修改点：床位不存在时拦截
        if (bedById == null) {
            throw new BaseException("床位不存在");
        }
        // 修改点：在住床位禁止删除，否则老人引用悬空
        if (Integer.valueOf(1).equals(bedById.getBedStatus())) {
            throw new BaseException("床位在住中，不可删除");
        }
        bedMapper.deleteBedById(id);
    }


    @Override
    public BedVo getBedById(Long id) {
        return BeanUtil.toBean(bedMapper.getBedById(id), BedVo.class);
    }

    @Override
    public List<BedVo> getAllBeds() {
        List<Bed> allBeds = bedMapper.getAllBeds();
        return allBeds.stream().map(v -> BeanUtil.toBean(v, BedVo.class)).collect(Collectors.toList());
    }

    @Resource
    private DeviceMapper deviceMapper;

    @Override
    public List<BedVo> getBedsByRoomId(Long roomId) {
        return bedMapper.getBedsByRoomId(roomId);
    }

    @Override
    public BedVo getDevice(Long id, Integer type) {
        BedVo bedVo = new BedVo();
        List<DeviceVo> devices = deviceMapper.selectByLocation(Lists.newArrayList(id.toString()), type);
        devices.forEach(deviceVo -> {
            // 修改点：deviceDataVos 可能为 null，增加空值判断避免 NPE
            if (ObjectUtil.isNotEmpty(deviceVo.getDeviceDataVos())) {
                deviceVo.getDeviceDataVos().forEach(deviceDataVo -> {
                    if (deviceDataVo.getStatus() > 0) {
                        bedVo.setStatus(2);
                    }
                });
            }
        });
        bedVo.setDeviceVos(devices);
        return bedVo;
    }

    @Override
    public int tryOccupyBed(Long bedId, Long operatorId) {
        return bedMapper.tryOccupyBed(bedId, java.time.LocalDateTime.now(), operatorId);
    }

}

