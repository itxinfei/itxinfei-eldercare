package com.itxinfei.eldercare.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.util.StrUtil;
import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.dto.HazardCheckDto;
import com.itxinfei.eldercare.dto.HazardElementSaveDto;
import com.itxinfei.eldercare.dto.HazardRectifyUpdateDto;
import com.itxinfei.eldercare.entity.HazardCheckRecord;
import com.itxinfei.eldercare.entity.HazardElement;
import com.itxinfei.eldercare.entity.HazardRectify;
import com.itxinfei.eldercare.exception.BaseException;
import com.itxinfei.eldercare.mapper.HazardCheckRecordMapper;
import com.itxinfei.eldercare.mapper.HazardElementMapper;
import com.itxinfei.eldercare.mapper.HazardRectifyMapper;
import com.itxinfei.eldercare.service.HazardService;
import com.itxinfei.eldercare.service.OpsRuleConfigService;
import com.itxinfei.eldercare.vo.HazardCheckRecordVo;
import com.itxinfei.eldercare.vo.HazardElementVo;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jakarta.annotation.Resource;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 重大事故隐患判定工作流 ServiceImpl（14.5.124 / FR-3.30.07）。
 * <p>
 * 拍板口径（2026-11-27）：q1_a 先子集后扩展；q2_a 独立整改工单表；q3_a 同要素同周期重复提交拒绝。
 * 红线：只留痕 + 提示，不输出「自动判定合规」结论。
 *
 * @author itxinfei-eldercare
 */
@Slf4j
@Service
public class HazardServiceImpl implements HazardService {

    /** 综合判定阈值规则键（FR-3.21 运营配置，可配） */
    private static final String RULE_THRESHOLD = "hazard.comprehensiveThreshold";

    /** 整改期限规则键（FR-3.21 运营配置，可配） */
    private static final String RULE_DEADLINE_DAYS = "hazard.rectifyDeadlineDays";

    /** 代码默认阈值（GB 48014 第 7 章：去重后 ≥6 项提示，待 Q-233 确认） */
    private static final int DEFAULT_THRESHOLD = 6;

    /** 代码默认整改期限（天） */
    private static final int DEFAULT_DEADLINE_DAYS = 30;

    private static final String TYPE_DIRECT = "1";
    private static final String TYPE_COMPREHENSIVE = "2";
    private static final String RESULT_FAIL = "2";
    private static final String STATUS_ENABLED = "0";
    private static final String RECTIFY_AUTO_MEASURE = "系统自动生成：核查不符合，待补充整改措施";

    @Resource
    private HazardElementMapper elementMapper;
    @Resource
    private HazardCheckRecordMapper recordMapper;
    @Resource
    private HazardRectifyMapper rectifyMapper;
    @Resource
    private OpsRuleConfigService opsRuleConfigService;

    @Override
    public PageResponse<HazardElementVo> elementPage(HazardElement query, Integer pageNum, Integer pageSize) {
        PageHelper.startPage(pageNum, pageSize);
        Page<HazardElement> page = elementMapper.selectPage(query);
        return PageResponse.of(page, HazardElementVo.class);
    }

    @Override
    public HazardElementVo elementDetail(Long id) {
        HazardElement element = elementMapper.selectById(id);
        if (element == null) {
            throw new BaseException("隐患要素不存在");
        }
        return BeanUtil.copyProperties(element, HazardElementVo.class);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long saveElement(HazardElementSaveDto dto, Long operatorId, String operatorName) {
        if (StrUtil.isBlank(dto.getElementName())) {
            throw new BaseException("请填写要素名称");
        }
        if (StrUtil.isBlank(dto.getElementType())) {
            throw new BaseException("请选择要素类型");
        }
        if (!TYPE_DIRECT.equals(dto.getElementType())
                && !TYPE_COMPREHENSIVE.equals(dto.getElementType())
                && !"3".equals(dto.getElementType())) {
            throw new BaseException("要素类型取值非法");
        }
        if (dto.getCheckCycleDays() == null || dto.getCheckCycleDays() <= 0) {
            throw new BaseException("核查周期必须大于 0 天");
        }

        if (dto.getId() == null) {
            if (StrUtil.isBlank(dto.getElementCode())) {
                throw new BaseException("请填写要素编码");
            }
            if (elementMapper.countByCode(dto.getElementCode()) > 0) {
                throw new BaseException("要素编码[" + dto.getElementCode() + "]已存在");
            }
            HazardElement entity = new HazardElement();
            entity.setElementCode(dto.getElementCode().trim());
            entity.setElementName(dto.getElementName().trim());
            entity.setElementType(dto.getElementType());
            entity.setCategory(StrUtil.blankToDefault(dto.getCategory(), "其他"));
            entity.setCheckCycleDays(dto.getCheckCycleDays());
            entity.setEnabled(StrUtil.blankToDefault(dto.getEnabled(), STATUS_ENABLED));
            entity.setSortNo(dto.getSortNo() == null ? 100 : dto.getSortNo());
            entity.setSourceBasis(dto.getSourceBasis());
            entity.setRemark(dto.getRemark());
            entity.setCreateBy(operatorId);
            entity.setUpdateBy(operatorId);
            elementMapper.insert(entity);
            log.info("新增隐患要素 {} / {}，操作人 {}", entity.getElementCode(), entity.getElementName(), operatorName);
            return entity.getId();
        }

        HazardElement exists = elementMapper.selectById(dto.getId());
        if (exists == null) {
            throw new BaseException("隐患要素不存在");
        }
        HazardElement entity = new HazardElement();
        entity.setId(dto.getId());
        // element_code 一经创建不可改，避免与历史核查记录快照脱节
        entity.setElementName(dto.getElementName().trim());
        entity.setElementType(dto.getElementType());
        entity.setCategory(StrUtil.blankToDefault(dto.getCategory(), "其他"));
        entity.setCheckCycleDays(dto.getCheckCycleDays());
        entity.setEnabled(StrUtil.blankToDefault(dto.getEnabled(), STATUS_ENABLED));
        entity.setSortNo(dto.getSortNo() == null ? 100 : dto.getSortNo());
        entity.setSourceBasis(dto.getSourceBasis());
        entity.setRemark(dto.getRemark());
        entity.setUpdateBy(operatorId);
        elementMapper.updateConfig(entity);
        log.info("修改隐患要素 {} / {}，操作人 {}", exists.getElementCode(), entity.getElementName(), operatorName);
        return entity.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long check(HazardCheckDto dto, Long operatorId, String operatorName) {
        if (dto.getElementId() == null) {
            throw new BaseException("请选择要核查的要素");
        }
        if (!"1".equals(dto.getResult()) && !RESULT_FAIL.equals(dto.getResult()) && !"3".equals(dto.getResult())) {
            throw new BaseException("核查结果取值非法");
        }
        HazardElement element = elementMapper.selectById(dto.getElementId());
        if (element == null) {
            throw new BaseException("隐患要素不存在");
        }
        if (!STATUS_ENABLED.equals(element.getEnabled())) {
            throw new BaseException("要素[" + element.getElementName() + "]已停用，不可核查");
        }

        LocalDate periodStart = dto.getCheckPeriodStart() == null ? LocalDate.now() : dto.getCheckPeriodStart();
        int cycleDays = element.getCheckCycleDays() == null || element.getCheckCycleDays() <= 0
                ? 90 : element.getCheckCycleDays();
        LocalDate periodEnd = periodStart.plusDays(cycleDays - 1L);

        // q3_a：唯一键前置判定，重复提交直接拒绝并提示
        if (recordMapper.countByUk(element.getId(), periodStart) > 0) {
            throw new BaseException("要素[" + element.getElementName() + "]在 "
                    + periodStart + " 起的本周期已核查，请勿重复提交");
        }

        HazardCheckRecord record = new HazardCheckRecord();
        record.setElementId(element.getId());
        record.setElementCode(element.getElementCode());
        record.setElementName(element.getElementName());
        record.setElementType(element.getElementType());
        record.setCheckPeriodStart(periodStart);
        record.setCheckPeriodEnd(periodEnd);
        record.setResult(dto.getResult());
        record.setEvidence(dto.getEvidence());
        record.setOperatorId(operatorId);
        record.setOperatorName(operatorName);
        record.setStatus(RESULT_FAIL.equals(dto.getResult()) ? "3" : "2");
        record.setHitLevel("0");
        record.setRemark(dto.getRemark());
        record.setCreateBy(operatorId);
        record.setUpdateBy(operatorId);

        if (RESULT_FAIL.equals(dto.getResult())) {
            LocalDate deadline = LocalDate.now().plusDays(deadlineDays());
            if (TYPE_DIRECT.equals(element.getElementType())) {
                // 直接判定命中任一 → 疑似重大隐患提示（仅提示，不替代监管判定）
                record.setHitLevel("1");
                record.setStatus("4");
                record.setRectifyDeadline(deadline);
                recordMapper.insert(record);
                insertAutoRectify(record, "1", operatorId);
            } else if (TYPE_COMPREHENSIVE.equals(element.getElementType())) {
                recordMapper.insert(record);
                int failCount = recordMapper.countComprehensiveFail(periodStart);
                int threshold = thresholdCount();
                if (failCount >= threshold) {
                    // 达到阈值：本期所有综合判定不符合记录批量补单（含本次）
                    List<Long> pendingIds = recordMapper.selectFailRecordIdsWithoutRectify(periodStart);
                    for (Long id : pendingIds) {
                        recordMapper.markHit(id, "2", deadline);
                        HazardCheckRecord hit = recordMapper.selectById(id);
                        insertAutoRectify(hit, "2", operatorId);
                    }
                    log.warn("综合判定不符合去重达 {} 项（阈值 {}），周期 {} 批量生成整改提示工单 {} 张",
                            failCount, threshold, periodStart, pendingIds.size());
                }
            } else {
                // 排除类要素：留痕，不参与计数与工单
                recordMapper.insert(record);
            }
        } else {
            recordMapper.insert(record);
        }
        return record.getId();
    }

    @Override
    public PageResponse<HazardCheckRecordVo> recordPage(HazardCheckRecord query, Integer pageNum, Integer pageSize) {
        PageHelper.startPage(pageNum, pageSize);
        Page<HazardCheckRecord> page = recordMapper.selectPage(query);
        PageResponse<HazardCheckRecordVo> response = PageResponse.of(page, HazardCheckRecordVo.class);
        fillRectify(response.getRecords());
        return response;
    }

    @Override
    public HazardCheckRecordVo recordDetail(Long id) {
        HazardCheckRecord record = recordMapper.selectById(id);
        if (record == null) {
            throw new BaseException("核查记录不存在");
        }
        HazardCheckRecordVo vo = BeanUtil.copyProperties(record, HazardCheckRecordVo.class);
        HazardRectify rectify = rectifyMapper.selectByRecordId(id);
        if (rectify != null) {
            vo.setRectifyId(rectify.getId());
            vo.setRectifyStatus(rectify.getStatus());
            vo.setCloseOperatorName(rectify.getCloseOperatorName());
            vo.setFinishTime(rectify.getFinishTime());
        }
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateRectify(Long rectifyId, HazardRectifyUpdateDto dto, Long operatorId) {
        HazardRectify rectify = rectifyMapper.selectById(rectifyId);
        if (rectify == null) {
            throw new BaseException("整改工单不存在");
        }
        if ("2".equals(rectify.getStatus())) {
            throw new BaseException("该工单已销项，不可再修改");
        }
        if (StrUtil.isBlank(dto.getRectification())) {
            throw new BaseException("请填写整改措施");
        }
        HazardRectify entity = new HazardRectify();
        entity.setId(rectifyId);
        entity.setRectification(dto.getRectification().trim());
        entity.setDueDate(dto.getDueDate());
        entity.setRemark(dto.getRemark());
        entity.setUpdateBy(operatorId);
        rectifyMapper.updateMeasure(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void closeRectify(Long rectifyId, String closeRemark, Long operatorId, String operatorName) {
        HazardRectify rectify = rectifyMapper.selectById(rectifyId);
        if (rectify == null) {
            throw new BaseException("整改工单不存在");
        }
        if ("2".equals(rectify.getStatus())) {
            throw new BaseException("该工单已销项，请勿重复操作");
        }
        HazardRectify entity = new HazardRectify();
        entity.setId(rectifyId);
        entity.setCloseOperatorId(operatorId);
        entity.setCloseOperatorName(operatorName);
        entity.setCloseRemark(closeRemark);
        entity.setUpdateBy(operatorId);
        rectifyMapper.close(entity);
        recordMapper.markClosed(rectify.getRecordId());
        log.info("隐患整改工单 {} 销项，核查记录 {}，销项人 {}", rectifyId, rectify.getRecordId(), operatorName);
    }

    /** 生成系统自动工单（措施待人工补充），唯一键防重 */
    private void insertAutoRectify(HazardCheckRecord record, String hitLevel, Long operatorId) {
        HazardRectify rectify = new HazardRectify();
        rectify.setRecordId(record.getId());
        rectify.setElementId(record.getElementId());
        rectify.setElementCode(record.getElementCode());
        rectify.setHitLevel(hitLevel);
        rectify.setRectification(RECTIFY_AUTO_MEASURE);
        rectify.setDueDate(record.getRectifyDeadline());
        rectify.setStatus("0");
        rectify.setCreateBy(operatorId);
        rectify.setUpdateBy(operatorId);
        rectifyMapper.insert(rectify);
    }

    /** 列表页批量填充工单信息，避免逐行查库 */
    private void fillRectify(List<HazardCheckRecordVo> records) {
        if (records == null || records.isEmpty()) {
            return;
        }
        List<Long> ids = records.stream().map(HazardCheckRecordVo::getId).collect(Collectors.toList());
        List<HazardRectify> rectifies = rectifyMapper.selectByRecordIds(ids);
        if (rectifies.isEmpty()) {
            return;
        }
        Map<Long, HazardRectify> byRecordId = rectifies.stream()
                .collect(Collectors.toMap(HazardRectify::getRecordId, r -> r, (a, b) -> a));
        records.forEach(vo -> {
            HazardRectify rectify = byRecordId.get(vo.getId());
            if (rectify != null) {
                vo.setRectifyId(rectify.getId());
                vo.setRectifyStatus(rectify.getStatus());
                vo.setCloseOperatorName(rectify.getCloseOperatorName());
                vo.setFinishTime(rectify.getFinishTime());
            }
        });
    }

    private int thresholdCount() {
        return opsRuleConfigService.getInt(RULE_THRESHOLD, "thresholdCount", DEFAULT_THRESHOLD);
    }

    private int deadlineDays() {
        return opsRuleConfigService.getInt(RULE_DEADLINE_DAYS, "deadlineDays", DEFAULT_DEADLINE_DAYS);
    }
}
