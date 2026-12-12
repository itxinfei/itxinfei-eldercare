package com.itxinfei.eldercare.service.impl;

import cn.hutool.core.bean.BeanUtil;
import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.dto.StaffSaveDto;
import com.itxinfei.eldercare.entity.DictData;
import com.itxinfei.eldercare.entity.StaffSuggested;
import com.itxinfei.eldercare.exception.BaseException;
import com.itxinfei.eldercare.mapper.StaffSuggestedMapper;
import com.itxinfei.eldercare.service.DictConfigService;
import com.itxinfei.eldercare.service.StaffService;
import com.itxinfei.eldercare.utils.MaskUtil;
import com.itxinfei.eldercare.utils.UserThreadLocal;
import com.itxinfei.eldercare.vo.StaffVo;
import org.springframework.stereotype.Service;

import jakarta.annotation.Resource;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Collectors;

/**
 * 员工档案 ServiceImpl（14.5.100 / FR-3.24.01）。
 * <p>
 * 列表脱敏、详情明文；工号留空时自动生成。
 *
 * @author itxinfei-eldercare
 */
@Service
public class StaffServiceImpl implements StaffService {

    @Resource
    private StaffSuggestedMapper staffSuggestedMapper;

    @Resource
    private DictConfigService dictConfigService;

    @Override
    public PageResponse<StaffVo> page(StaffSuggested query, Integer pageNum, Integer pageSize) {
        PageHelper.startPage(pageNum, pageSize);
        Page<StaffVo> page = staffSuggestedMapper.selectPage(query);
        List<StaffVo> records = page.getResult().stream()
                .map(vo -> fillNames(mask(vo)))
                .collect(Collectors.toList());
        // 修改点：PageResponse.of(page, clazz) 会重新从 page.getResult() 拷贝原始数据，
        // 上面脱敏后的 records 必须显式设置回响应，否则列表又变回明文
        PageResponse<StaffVo> response = PageResponse.of(page, StaffVo.class);
        response.setRecords(records);
        return response;
    }

    @Override
    public StaffVo detail(Long id) {
        StaffVo vo = staffSuggestedMapper.selectById(id);
        if (vo == null) {
            throw new BaseException("员工档案不存在");
        }
        return fillNames(vo);
    }

    @Override
    public List<StaffVo> list(StaffSuggested query) {
        return staffSuggestedMapper.selectList(query).stream()
                .map(this::fillNames)
                .collect(Collectors.toList());
    }

    @Override
    public Long save(StaffSaveDto dto) {
        if (dto.getName() == null || dto.getName().trim().isEmpty()) {
            throw new BaseException("姓名不能为空");
        }
        String staffNo = dto.getStaffNo() == null || dto.getStaffNo().trim().isEmpty()
                ? generateStaffNo() : dto.getStaffNo().trim();
        if (staffSuggestedMapper.countByStaffNo(staffNo, null) > 0) {
            throw new BaseException("工号已存在：" + staffNo);
        }
        StaffSuggested entity = new StaffSuggested();
        entity.setStaffNo(staffNo);
        entity.setName(dto.getName().trim());
        entity.setSex(dto.getSex());
        entity.setPhone(dto.getPhone());
        entity.setIdCard(dto.getIdCard());
        entity.setPositionCode(dto.getPositionCode());
        entity.setDeptNo(dto.getDeptNo());
        entity.setTeamNo(dto.getTeamNo());
        entity.setUserId(dto.getUserId());
        entity.setEntryDate(parseDate(dto.getEntryDate(), "入职日期"));
        entity.setStatus(dto.getStatus() == null || dto.getStatus().isEmpty() ? "1" : dto.getStatus());
        entity.setLeaveDate(parseDate(dto.getLeaveDate(), "离职日期"));
        entity.setEmergencyContact(dto.getEmergencyContact());
        entity.setEmergencyPhone(dto.getEmergencyPhone());
        entity.setRemark(dto.getRemark());
        Long userId = UserThreadLocal.getMgtUserId();
        entity.setCreateBy(userId);
        entity.setUpdateBy(userId);
        staffSuggestedMapper.insert(entity);
        return entity.getId();
    }

    @Override
    public void update(StaffSaveDto dto) {
        if (dto.getId() == null) {
            throw new BaseException("主键不能为空");
        }
        StaffVo existing = staffSuggestedMapper.selectById(dto.getId());
        if (existing == null) {
            throw new BaseException("员工档案不存在");
        }
        if (dto.getName() == null || dto.getName().trim().isEmpty()) {
            throw new BaseException("姓名不能为空");
        }
        String staffNo = dto.getStaffNo() == null || dto.getStaffNo().trim().isEmpty()
                ? existing.getStaffNo() : dto.getStaffNo().trim();
        if (staffSuggestedMapper.countByStaffNo(staffNo, dto.getId()) > 0) {
            throw new BaseException("工号已存在：" + staffNo);
        }
        StaffSuggested entity = new StaffSuggested();
        entity.setId(dto.getId());
        entity.setStaffNo(staffNo);
        entity.setName(dto.getName().trim());
        entity.setSex(dto.getSex());
        entity.setPhone(dto.getPhone());
        entity.setIdCard(dto.getIdCard());
        entity.setPositionCode(dto.getPositionCode());
        entity.setDeptNo(dto.getDeptNo());
        entity.setTeamNo(dto.getTeamNo());
        entity.setUserId(dto.getUserId());
        entity.setEntryDate(parseDate(dto.getEntryDate(), "入职日期"));
        entity.setStatus(dto.getStatus());
        entity.setLeaveDate(parseDate(dto.getLeaveDate(), "离职日期"));
        entity.setEmergencyContact(dto.getEmergencyContact());
        entity.setEmergencyPhone(dto.getEmergencyPhone());
        entity.setRemark(dto.getRemark());
        entity.setUpdateBy(UserThreadLocal.getMgtUserId());
        staffSuggestedMapper.update(entity);
    }

    @Override
    public void remove(Long[] ids) {
        if (ids == null || ids.length == 0) {
            throw new BaseException("请选择要删除的员工");
        }
        staffSuggestedMapper.deleteByIds(ids);
    }

    private StaffVo mask(StaffVo vo) {
        StaffVo copy = new StaffVo();
        BeanUtil.copyProperties(vo, copy);
        copy.setPhone(MaskUtil.maskPlaintext(vo.getPhone()));
        copy.setIdCard(MaskUtil.maskPlaintext(vo.getIdCard()));
        copy.setEmergencyPhone(MaskUtil.maskPlaintext(vo.getEmergencyPhone()));
        return copy;
    }

    private StaffVo fillNames(StaffVo vo) {
        if (vo == null) {
            return null;
        }
        Map<String, String> position = labelMap("hr_position");
        Map<String, String> status = labelMap("staff_status");
        vo.setPositionName(position.get(vo.getPositionCode()));
        vo.setStatusName(status.get(vo.getStatus()));
        return vo;
    }

    private Map<String, String> labelMap(String dictType) {
        Map<String, String> map = new HashMap<>();
        for (DictData data : dictConfigService.dataListByType(dictType)) {
            map.put(data.getDictValue(), data.getDictLabel());
        }
        return map;
    }

    private String generateStaffNo() {
        return "S" + DateTimeFormatter.ofPattern("yyyyMMddHHmmss").format(LocalDateTime.now())
                + String.format("%04d", ThreadLocalRandom.current().nextInt(10000));
    }

    private LocalDate parseDate(String value, String field) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }
        try {
            return LocalDate.parse(value.trim());
        } catch (Exception e) {
            throw new BaseException(field + "格式应为 yyyy-MM-dd");
        }
    }
}
