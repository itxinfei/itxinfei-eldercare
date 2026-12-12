package com.itxinfei.eldercare.service.impl;

import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.dto.TrainingPlanSaveDto;
import com.itxinfei.eldercare.dto.TrainingRecordSaveDto;
import com.itxinfei.eldercare.entity.DictData;
import com.itxinfei.eldercare.entity.TrainingPlanSuggested;
import com.itxinfei.eldercare.entity.TrainingRecordSuggested;
import com.itxinfei.eldercare.exception.BaseException;
import com.itxinfei.eldercare.mapper.TrainingPlanSuggestedMapper;
import com.itxinfei.eldercare.mapper.TrainingRecordSuggestedMapper;
import com.itxinfei.eldercare.service.DictConfigService;
import com.itxinfei.eldercare.service.TrainingService;
import com.itxinfei.eldercare.utils.UserThreadLocal;
import com.itxinfei.eldercare.vo.TrainingPlanVo;
import com.itxinfei.eldercare.vo.TrainingRecordVo;
import org.springframework.stereotype.Service;

import jakarta.annotation.Resource;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;

/**
 * 培训 ServiceImpl（14.5.101 / FR-3.24.02）：培训计划 + 参训记录。
 *
 * @author itxinfei-eldercare
 */
@Service
public class TrainingServiceImpl implements TrainingService {

    private static final String STATUS_PLAN = "PLAN";
    private static final String STATUS_FINISHED = "FINISHED";
    private static final String ATTENDANCE_JOIN = "JOIN";

    @Resource
    private TrainingPlanSuggestedMapper trainingPlanSuggestedMapper;

    @Resource
    private TrainingRecordSuggestedMapper trainingRecordSuggestedMapper;

    @Resource
    private DictConfigService dictConfigService;

    // ---------- 培训计划 ----------

    @Override
    public PageResponse<TrainingPlanVo> planPage(TrainingPlanSuggested query, Integer pageNum, Integer pageSize) {
        PageHelper.startPage(pageNum, pageSize);
        Page<TrainingPlanVo> page = trainingPlanSuggestedMapper.selectPage(query);
        page.getResult().forEach(this::fillPlanNames);
        return PageResponse.of(page, TrainingPlanVo.class);
    }

    @Override
    public TrainingPlanVo planDetail(Long id) {
        TrainingPlanVo vo = trainingPlanSuggestedMapper.selectById(id);
        if (vo == null) {
            throw new BaseException("培训计划不存在");
        }
        return fillPlanNames(vo);
    }

    @Override
    public Long planSave(TrainingPlanSaveDto dto) {
        if (dto.getTitle() == null || dto.getTitle().trim().isEmpty()) {
            throw new BaseException("培训主题不能为空");
        }
        TrainingPlanSuggested entity = new TrainingPlanSuggested();
        entity.setTitle(dto.getTitle().trim());
        entity.setStartDate(parseDate(dto.getStartDate(), "开始日期"));
        entity.setEndDate(parseDate(dto.getEndDate(), "结束日期"));
        entity.setTeacher(dto.getTeacher());
        entity.setStatus(STATUS_PLAN);
        entity.setRemark(dto.getRemark());
        Long userId = UserThreadLocal.getMgtUserId();
        entity.setCreateBy(userId);
        entity.setUpdateBy(userId);
        trainingPlanSuggestedMapper.insert(entity);
        return entity.getId();
    }

    @Override
    public void planUpdate(TrainingPlanSaveDto dto) {
        if (dto.getId() == null) {
            throw new BaseException("主键不能为空");
        }
        TrainingPlanVo existing = trainingPlanSuggestedMapper.selectById(dto.getId());
        if (existing == null) {
            throw new BaseException("培训计划不存在");
        }
        if (dto.getTitle() == null || dto.getTitle().trim().isEmpty()) {
            throw new BaseException("培训主题不能为空");
        }
        TrainingPlanSuggested entity = new TrainingPlanSuggested();
        entity.setId(dto.getId());
        entity.setTitle(dto.getTitle().trim());
        entity.setStartDate(parseDate(dto.getStartDate(), "开始日期"));
        entity.setEndDate(parseDate(dto.getEndDate(), "结束日期"));
        entity.setTeacher(dto.getTeacher());
        entity.setRemark(dto.getRemark());
        entity.setUpdateBy(UserThreadLocal.getMgtUserId());
        trainingPlanSuggestedMapper.update(entity);
    }

    @Override
    public void planFinish(Long id) {
        TrainingPlanVo existing = trainingPlanSuggestedMapper.selectById(id);
        if (existing == null) {
            throw new BaseException("培训计划不存在");
        }
        if (STATUS_FINISHED.equals(existing.getStatus())) {
            throw new BaseException("培训已结束，无需重复操作");
        }
        TrainingPlanSuggested entity = new TrainingPlanSuggested();
        entity.setId(id);
        entity.setStatus(STATUS_FINISHED);
        entity.setUpdateBy(UserThreadLocal.getMgtUserId());
        trainingPlanSuggestedMapper.update(entity);
    }

    @Override
    public void planRemove(Long[] ids) {
        if (ids == null || ids.length == 0) {
            throw new BaseException("请选择要删除的培训计划");
        }
        trainingPlanSuggestedMapper.deleteByIds(ids);
    }

    // ---------- 参训记录 ----------

    @Override
    public PageResponse<TrainingRecordVo> recordPage(TrainingRecordSuggested query, Integer pageNum, Integer pageSize) {
        PageHelper.startPage(pageNum, pageSize);
        Page<TrainingRecordVo> page = trainingRecordSuggestedMapper.selectPage(query);
        page.getResult().forEach(this::fillRecordNames);
        return PageResponse.of(page, TrainingRecordVo.class);
    }

    @Override
    public TrainingRecordVo recordDetail(Long id) {
        TrainingRecordVo vo = trainingRecordSuggestedMapper.selectById(id);
        if (vo == null) {
            throw new BaseException("培训记录不存在");
        }
        return fillRecordNames(vo);
    }

    @Override
    public Long recordSave(TrainingRecordSaveDto dto) {
        if (dto.getPlanId() == null || dto.getStaffId() == null) {
            throw new BaseException("培训计划与员工不能为空");
        }
        TrainingPlanVo plan = trainingPlanSuggestedMapper.selectById(dto.getPlanId());
        if (plan == null) {
            throw new BaseException("培训计划不存在");
        }
        if (trainingRecordSuggestedMapper.selectByPlanAndStaff(dto.getPlanId(), dto.getStaffId()) != null) {
            throw new BaseException("该员工已登记过此培训");
        }
        TrainingRecordSuggested entity = new TrainingRecordSuggested();
        entity.setPlanId(dto.getPlanId());
        entity.setStaffId(dto.getStaffId());
        entity.setAttendance(dto.getAttendance() == null || dto.getAttendance().trim().isEmpty()
                ? ATTENDANCE_JOIN : dto.getAttendance().trim());
        entity.setCertificateNo(dto.getCertificateNo());
        entity.setRemark(dto.getRemark());
        Long userId = UserThreadLocal.getMgtUserId();
        entity.setCreateBy(userId);
        entity.setUpdateBy(userId);
        trainingRecordSuggestedMapper.insert(entity);
        return entity.getId();
    }

    @Override
    public void recordUpdate(TrainingRecordSaveDto dto) {
        if (dto.getId() == null) {
            throw new BaseException("主键不能为空");
        }
        TrainingRecordVo existing = trainingRecordSuggestedMapper.selectById(dto.getId());
        if (existing == null) {
            throw new BaseException("培训记录不存在");
        }
        TrainingRecordSuggested entity = new TrainingRecordSuggested();
        entity.setId(dto.getId());
        entity.setAttendance(dto.getAttendance());
        entity.setCertificateNo(dto.getCertificateNo());
        entity.setRemark(dto.getRemark());
        entity.setUpdateBy(UserThreadLocal.getMgtUserId());
        trainingRecordSuggestedMapper.update(entity);
    }

    @Override
    public void recordRemove(Long[] ids) {
        if (ids == null || ids.length == 0) {
            throw new BaseException("请选择要删除的培训记录");
        }
        trainingRecordSuggestedMapper.deleteByIds(ids);
    }

    // ---------- 辅助 ----------

    private TrainingPlanVo fillPlanNames(TrainingPlanVo vo) {
        if (vo == null) {
            return null;
        }
        Map<String, String> status = labelMap("hr_training_status");
        vo.setStatusName(status.get(vo.getStatus()));
        return vo;
    }

    private TrainingRecordVo fillRecordNames(TrainingRecordVo vo) {
        if (vo == null) {
            return null;
        }
        Map<String, String> attendance = labelMap("hr_attendance");
        vo.setAttendanceName(attendance.get(vo.getAttendance()));
        return vo;
    }

    private Map<String, String> labelMap(String dictType) {
        Map<String, String> map = new HashMap<>();
        for (DictData data : dictConfigService.dataListByType(dictType)) {
            map.put(data.getDictValue(), data.getDictLabel());
        }
        return map;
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
