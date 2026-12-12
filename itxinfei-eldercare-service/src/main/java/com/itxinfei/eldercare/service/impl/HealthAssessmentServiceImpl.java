package com.itxinfei.eldercare.service.impl;

import com.github.pagehelper.page.PageMethod;
import com.github.pagehelper.Page;
import com.itxinfei.eldercare.exception.BaseException;
import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.dto.HealthAssessmentSaveDto;
import com.itxinfei.eldercare.entity.HealthAssessmentSuggested;
import com.itxinfei.eldercare.mapper.HealthAssessmentSuggestedMapper;
import com.itxinfei.eldercare.service.HealthAssessmentService;
import com.itxinfei.eldercare.utils.UserThreadLocal;
import com.itxinfei.eldercare.vo.HealthAssessmentVo;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import jakarta.annotation.Resource;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * 健康评估记录服务实现（FR-3.26.02）。
 * <p>
 * 规则：同一老人 + 同一日期 + 同一量表仅允许一条（uk_elder_date_scale）；
 * 评估人默认取当前登录用户；状态默认 0 草稿，可置 1 已完成（只有已完成可生成报告）。
 *
 * @author itxinfei-eldercare
 */
@Slf4j
@Service
public class HealthAssessmentServiceImpl implements HealthAssessmentService {

    /** 状态：草稿 */
    public static final String STATUS_DRAFT = "0";

    /** 状态：已完成 */
    public static final String STATUS_DONE = "1";

    /** 默认量表（字典 health_scale 的 default=基础健康评估；建议值待 Q-205 确认） */
    private static final String DEFAULT_SCALE = "default";

    @Resource
    private HealthAssessmentSuggestedMapper healthAssessmentSuggestedMapper;

    @Override
    public PageResponse<HealthAssessmentVo> page(HealthAssessmentSuggested query, Integer pageNum, Integer pageSize) {
        PageMethod.startPage(pageNum, pageSize);
        Page<HealthAssessmentVo> page = healthAssessmentSuggestedMapper.selectPage(query);
        PageResponse<HealthAssessmentVo> response = PageResponse.of(page, HealthAssessmentVo.class);
        List<HealthAssessmentVo> records = new ArrayList<>(page.getResult());
        response.setRecords(records);
        return response;
    }

    @Override
    public Long save(HealthAssessmentSaveDto dto) {
        if (dto.getElderId() == null) {
            throw new BaseException("请选择评估对象");
        }
        LocalDate assessmentDate = parseDate(dto.getAssessmentDate());
        if (assessmentDate == null) {
            throw new BaseException("请填写正确的评估日期（yyyy-MM-dd）");
        }
        String scaleCode = dto.getScaleCode() == null || dto.getScaleCode().trim().isEmpty()
                ? DEFAULT_SCALE : dto.getScaleCode().trim();

        int dup = healthAssessmentSuggestedMapper.countByElderDateScale(
                dto.getElderId(), assessmentDate, scaleCode, dto.getId());
        if (dup > 0) {
            throw new BaseException("该老人在此日期已存在同量表的评估记录，请勿重复登记");
        }

        Long userId = UserThreadLocal.getMgtUserId();
        HealthAssessmentSuggested entity = new HealthAssessmentSuggested();
        entity.setId(dto.getId());
        entity.setElderId(dto.getElderId());
        entity.setAssessmentDate(assessmentDate);
        entity.setScaleCode(scaleCode);
        entity.setTotalScore(dto.getTotalScore());
        entity.setConclusion(dto.getConclusion());
        entity.setItems(dto.getItems());
        entity.setStatus(dto.getStatus() == null || dto.getStatus().trim().isEmpty()
                ? STATUS_DRAFT : dto.getStatus());
        if (dto.getId() == null) {
            entity.setAssessorId(dto.getAssessorId() == null ? userId : dto.getAssessorId());
            entity.setAssessmentNo(generateAssessmentNo());
            entity.setCreateBy(userId);
            entity.setUpdateBy(userId);
            healthAssessmentSuggestedMapper.insert(entity);
            return entity.getId();
        }
        HealthAssessmentVo existing = healthAssessmentSuggestedMapper.selectById(dto.getId());
        if (existing == null) {
            throw new BaseException("评估记录不存在");
        }
        if (dto.getAssessorId() != null) {
            entity.setAssessorId(dto.getAssessorId());
        }
        entity.setUpdateBy(userId);
        healthAssessmentSuggestedMapper.update(entity);
        return entity.getId();
    }

    @Override
    public HealthAssessmentVo detail(Long id) {
        HealthAssessmentVo vo = healthAssessmentSuggestedMapper.selectById(id);
        if (vo == null) {
            throw new BaseException("评估记录不存在");
        }
        return vo;
    }

    @Override
    public void remove(Long[] ids) {
        if (ids == null || ids.length == 0) {
            return;
        }
        healthAssessmentSuggestedMapper.deleteByIds(ids);
    }

    /**
     * 生成评估单号：HA + 时间戳（系统生成，仅作流水标识，无业务含义）。
     */
    private String generateAssessmentNo() {
        return "HA" + System.currentTimeMillis();
    }

    private LocalDate parseDate(String text) {
        if (text == null || text.trim().isEmpty()) {
            return null;
        }
        try {
            return LocalDate.parse(text.trim());
        } catch (Exception e) {
            return null;
        }
    }
}
