package com.itxinfei.eldercare.service.impl;

import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.dto.ShiftSaveDto;
import com.itxinfei.eldercare.entity.DictData;
import com.itxinfei.eldercare.entity.ShiftSuggested;
import com.itxinfei.eldercare.exception.BaseException;
import com.itxinfei.eldercare.mapper.ShiftSuggestedMapper;
import com.itxinfei.eldercare.mapper.StaffSuggestedMapper;
import com.itxinfei.eldercare.service.DictConfigService;
import com.itxinfei.eldercare.service.ShiftService;
import com.itxinfei.eldercare.utils.UserThreadLocal;
import com.itxinfei.eldercare.vo.ShiftVo;
import com.itxinfei.eldercare.vo.StaffVo;
import org.springframework.stereotype.Service;

import jakarta.annotation.Resource;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 排班 ServiceImpl（14.5.100 / FR-3.24.01）。
 * <p>
 * 同一员工同一日期只能排一个班：新增/改期前做冲突校验，并发由唯一键兜底。
 *
 * @author itxinfei-eldercare
 */
@Service
public class ShiftServiceImpl implements ShiftService {

    /** 状态：草稿 */
    private static final String STATUS_DRAFT = "0";
    /** 状态：已发布 */
    private static final String STATUS_PUBLISHED = "1";
    /** 状态：已撤回 */
    private static final String STATUS_REVOKED = "2";

    @Resource
    private ShiftSuggestedMapper shiftSuggestedMapper;

    @Resource
    private StaffSuggestedMapper staffSuggestedMapper;

    @Resource
    private DictConfigService dictConfigService;

    @Override
    public PageResponse<ShiftVo> page(ShiftSuggested query, Integer pageNum, Integer pageSize) {
        PageHelper.startPage(pageNum, pageSize);
        Page<ShiftVo> page = shiftSuggestedMapper.selectPage(query);
        page.getResult().forEach(this::fillNames);
        return PageResponse.of(page, ShiftVo.class);
    }

    @Override
    public ShiftVo detail(Long id) {
        ShiftVo vo = shiftSuggestedMapper.selectById(id);
        if (vo == null) {
            throw new BaseException("排班记录不存在");
        }
        return fillNames(vo);
    }

    @Override
    public Long save(ShiftSaveDto dto) {
        LocalDate shiftDate = checkDto(dto);
        checkConflict(dto.getStaffId(), shiftDate, null);
        ShiftSuggested entity = new ShiftSuggested();
        entity.setStaffId(dto.getStaffId());
        entity.setShiftDate(shiftDate);
        entity.setShiftCode(dto.getShiftCode());
        entity.setDeptNo(currentDeptNo(dto.getStaffId()));
        entity.setStatus(STATUS_DRAFT);
        entity.setRemark(dto.getRemark());
        Long userId = UserThreadLocal.getMgtUserId();
        entity.setCreateBy(userId);
        entity.setUpdateBy(userId);
        shiftSuggestedMapper.insert(entity);
        return entity.getId();
    }

    @Override
    public void update(ShiftSaveDto dto) {
        if (dto.getId() == null) {
            throw new BaseException("主键不能为空");
        }
        ShiftVo existing = shiftSuggestedMapper.selectById(dto.getId());
        if (existing == null) {
            throw new BaseException("排班记录不存在");
        }
        if (!STATUS_DRAFT.equals(existing.getStatus())) {
            throw new BaseException("仅草稿状态可编辑，请先撤回");
        }
        LocalDate shiftDate = checkDto(dto);
        checkConflict(dto.getStaffId(), shiftDate, dto.getId());
        ShiftSuggested entity = new ShiftSuggested();
        entity.setId(dto.getId());
        entity.setStaffId(dto.getStaffId());
        entity.setShiftDate(shiftDate);
        entity.setShiftCode(dto.getShiftCode());
        entity.setDeptNo(currentDeptNo(dto.getStaffId()));
        entity.setRemark(dto.getRemark());
        entity.setUpdateBy(UserThreadLocal.getMgtUserId());
        shiftSuggestedMapper.update(entity);
    }

    @Override
    public void publish(Long id) {
        requireDraft(id);
        if (shiftSuggestedMapper.updateStatus(id, STATUS_DRAFT, STATUS_PUBLISHED) == 0) {
            throw new BaseException("状态已变化，请刷新后重试");
        }
    }

    @Override
    public void revoke(Long id) {
        requirePublished(id);
        if (shiftSuggestedMapper.updateStatus(id, STATUS_PUBLISHED, STATUS_REVOKED) == 0) {
            throw new BaseException("状态已变化，请刷新后重试");
        }
    }

    @Override
    public void remove(Long[] ids) {
        if (ids == null || ids.length == 0) {
            throw new BaseException("请选择要删除的排班");
        }
        shiftSuggestedMapper.deleteByIds(ids);
    }

    private LocalDate checkDto(ShiftSaveDto dto) {
        if (dto.getStaffId() == null) {
            throw new BaseException("员工不能为空");
        }
        if (dto.getShiftCode() == null || dto.getShiftCode().trim().isEmpty()) {
            throw new BaseException("班次不能为空");
        }
        if (dto.getShiftDate() == null || dto.getShiftDate().trim().isEmpty()) {
            throw new BaseException("班次日期不能为空");
        }
        try {
            return LocalDate.parse(dto.getShiftDate().trim());
        } catch (Exception e) {
            throw new BaseException("班次日期格式应为 yyyy-MM-dd");
        }
    }

    private void checkConflict(Long staffId, LocalDate shiftDate, Long excludeId) {
        ShiftSuggested exist = shiftSuggestedMapper.selectByStaffAndDate(staffId, shiftDate.toString());
        if (exist != null && !exist.getId().equals(excludeId)) {
            throw new BaseException("该员工当日已有排班：" + exist.getShiftDate());
        }
    }

    private String currentDeptNo(Long staffId) {
        StaffVo staff = staffSuggestedMapper.selectById(staffId);
        return staff == null ? null : staff.getDeptNo();
    }

    private ShiftVo requireDraft(Long id) {
        ShiftVo vo = requireExists(id);
        if (!STATUS_DRAFT.equals(vo.getStatus())) {
            throw new BaseException("仅草稿状态可发布");
        }
        return vo;
    }

    private ShiftVo requirePublished(Long id) {
        ShiftVo vo = requireExists(id);
        if (!STATUS_PUBLISHED.equals(vo.getStatus())) {
            throw new BaseException("仅已发布状态可撤回");
        }
        return vo;
    }

    private ShiftVo requireExists(Long id) {
        ShiftVo vo = shiftSuggestedMapper.selectById(id);
        if (vo == null) {
            throw new BaseException("排班记录不存在");
        }
        return vo;
    }

    private ShiftVo fillNames(ShiftVo vo) {
        if (vo == null) {
            return null;
        }
        Map<String, String> shift = labelMap("hr_shift");
        Map<String, String> status = new HashMap<>();
        status.put(STATUS_DRAFT, "草稿");
        status.put(STATUS_PUBLISHED, "已发布");
        status.put(STATUS_REVOKED, "已撤回");
        vo.setShiftName(shift.get(vo.getShiftCode()));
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
}
