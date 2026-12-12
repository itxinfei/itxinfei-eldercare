package com.itxinfei.eldercare.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.util.ObjectUtil;
import com.google.common.collect.Lists;
import com.itxinfei.eldercare.dto.BedDto;
import com.itxinfei.eldercare.entity.Bed;
import com.itxinfei.eldercare.enums.BedStatus;
import com.itxinfei.eldercare.exception.BaseException;
import com.itxinfei.eldercare.mapper.BedMapper;
import com.itxinfei.eldercare.mapper.DeviceMapper;
import com.itxinfei.eldercare.service.BedService;
import com.itxinfei.eldercare.vo.BedVo;
import com.itxinfei.eldercare.vo.DeviceVo;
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
        bed1.setBedStatus(BedStatus.FREE.getOrdinal());
        bedMapper.addBed(bed1);
    }

    @Override
    public void updateBed(BedDto bed) {
        BedVo bedById = getBedById(bed.getId());
        // 修改点：床位不存在时拦截，避免 NPE
        if (bedById == null) {
            throw new BaseException("床位不存在");
        }
        // 状态机守卫（FR-3.27 扩展四态）：仅允许以下迁移，其余一律拒绝，防止绕过
        // 退住/清洁流程造成「一床两卖」或卫生状态造假：
        //   0 空闲      → 2 预定中
        //   1 已入住    → 无（退住后由系统自动转 3 待打扫）
        //   2 预定中    → 0 空闲 / 1 已入住
        //   3 待打扫    → 无（只能通过「确认清洁」CAS 恢复 0）
        if (ObjectUtil.isNotEmpty(bed.getBedStatus())
                && !bed.getBedStatus().equals(bedById.getBedStatus())) {
            assertTransitionAllowed(bedById.getBedStatus(), bed.getBedStatus());
        }
        bedById.setSort(bed.getSort());
        bedById.setBedNumber(bed.getBedNumber());
        if (ObjectUtil.isNotEmpty(bed.getBedStatus())) {
            bedById.setBedStatus(bed.getBedStatus());
        }
        Bed bed1 = BeanUtil.toBean(bedById, Bed.class);
        bedMapper.updateBed(bed1);
    }

    /**
     * 校验床位状态迁移是否合法（见 updateBed 注释中的状态机矩阵）。
     */
    private void assertTransitionAllowed(Integer from, Integer to) {
        boolean allowed;
        String message = null;
        if (Integer.valueOf(BedStatus.OCCUPIED.getOrdinal()).equals(from)) {
            allowed = false;
            message = "在住床位不可直接变更状态，退住后将由系统自动转为待打扫";
        } else if (Integer.valueOf(BedStatus.PENDING_CLEAN.getOrdinal()).equals(from)) {
            allowed = false;
            message = "待打扫床位只能通过「确认清洁」操作恢复空闲";
        } else if (Integer.valueOf(BedStatus.FREE.getOrdinal()).equals(from)) {
            allowed = Integer.valueOf(BedStatus.RESERVED.getOrdinal()).equals(to);
            message = "空闲床位仅可置为预定中";
        } else {
            // 预定中(2)：允许释放回空闲、签约转已入住
            allowed = Integer.valueOf(BedStatus.FREE.getOrdinal()).equals(to)
                    || Integer.valueOf(BedStatus.OCCUPIED.getOrdinal()).equals(to);
            message = "预定中床位仅可释放为空闲或转为已入住";
        }
        if (!allowed) {
            throw new BaseException(message + "，当前状态：" + from + "，目标状态：" + to);
        }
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

