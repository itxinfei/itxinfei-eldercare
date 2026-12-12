package com.itxinfei.eldercare.service.impl;

import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.github.pagehelper.Page;
import com.github.pagehelper.page.PageMethod;
import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.dto.ElderAssessmentSaveDto;
import com.itxinfei.eldercare.entity.AssessmentDimension;
import com.itxinfei.eldercare.entity.AssessmentReviewPlan;
import com.itxinfei.eldercare.entity.AssessmentVersion;
import com.itxinfei.eldercare.entity.DictData;
import com.itxinfei.eldercare.entity.ElderAssessment;
import com.itxinfei.eldercare.enums.AssessmentStatus;
import com.itxinfei.eldercare.enums.AssessmentType;
import com.itxinfei.eldercare.enums.CareGrade;
import com.itxinfei.eldercare.exception.BaseException;
import com.itxinfei.eldercare.mapper.AssessmentDimensionMapper;
import com.itxinfei.eldercare.mapper.AssessmentReviewPlanMapper;
import com.itxinfei.eldercare.mapper.AssessmentVersionMapper;
import com.itxinfei.eldercare.mapper.ElderAssessmentMapper;
import com.itxinfei.eldercare.mapper.ElderMapper;
import com.itxinfei.eldercare.service.AssessmentLinkService;
import com.itxinfei.eldercare.service.DictConfigService;
import com.itxinfei.eldercare.service.ElderAssessmentService;
import com.itxinfei.eldercare.service.OpsRuleConfigService;
import com.itxinfei.eldercare.vo.AssessmentDimensionConfigVo;
import com.itxinfei.eldercare.vo.AssessmentReviewPlanVo;
import com.itxinfei.eldercare.vo.ElderAssessmentDetailVo;
import com.itxinfei.eldercare.vo.ElderAssessmentVo;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jakarta.annotation.Resource;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 能力评估服务实现（14.5 FR-3.30.01 / FR-3.30.02）。
 * <p>
 * 口径：
 * - 既有 0–50 总分与 {@link CareGrade} 5 档反算保留，不因维度结构化被推翻；
 * - 维度清单 / 分值域 / 复评周期 / 国标映射（预留）全部走运营配置中心，后台可改；
 * - 历史版本只读：不提供已提交/已确认评估的修改入口，修改一律新建版本；
 * - 复评到期按 due_date 实时计算逾期，调度任务仅兜底置 overdue_flag。
 *
 * @author itxinfei-eldercare
 */
@Slf4j
@Service
public class ElderAssessmentServiceImpl implements ElderAssessmentService {

    private static final String DICT_DIMENSION = "assessment_dimension";
    private static final String RULE_CYCLE_DAYS = "assessment.reviewCycleDays";
    private static final String RULE_SCORE_RANGE = "assessment.dimensionScoreRange";
    /** 国标映射规则键：仅预留读取路径，待 Q-234 确认后配置 {"mapping":{"motion":"GB/T42195-M3"}} */
    private static final String RULE_NATIONAL_MAPPING = "assessment.nationalMapping";

    private static final DateTimeFormatter NO_FORMATTER = DateTimeFormatter.ofPattern("yyyyMMddHHmmssSSS");

    @Resource
    private ElderAssessmentMapper assessmentMapper;
    @Resource
    private AssessmentDimensionMapper dimensionMapper;
    @Resource
    private AssessmentVersionMapper versionMapper;
    @Resource
    private AssessmentReviewPlanMapper reviewPlanMapper;
    @Resource
    private OpsRuleConfigService opsRuleConfigService;
    @Resource
    private DictConfigService dictConfigService;
    @Resource
    private ElderMapper elderMapper;
    @Resource
    private AssessmentLinkService assessmentLinkService;

    // ==================== 查询 ====================

    @Override
    public PageResponse<ElderAssessmentVo> page(ElderAssessment query, Integer pageNum, Integer pageSize) {
        PageMethod.startPage(pageNum, pageSize);
        Page<ElderAssessment> page = assessmentMapper.selectPage(query);
        return PageResponse.of(page, ElderAssessmentVo.class);
    }

    @Override
    public ElderAssessmentDetailVo detail(Long id) {
        ElderAssessment entity = requireEntity(id);
        ElderAssessmentDetailVo vo = new ElderAssessmentDetailVo();
        cn.hutool.core.bean.BeanUtil.copyProperties(entity, vo);
        vo.setDimensions(dimensionMapper.selectByAssessmentId(id));
        vo.setVersions(versionMapper.selectByAssessmentId(id));
        return vo;
    }

    @Override
    public List<AssessmentVersion> versions(Long assessmentId) {
        if (requireEntity(assessmentId) == null) {
            return List.of();
        }
        return versionMapper.selectByAssessmentId(assessmentId);
    }

    @Override
    public List<AssessmentDimensionConfigVo> dimensionConfig() {
        List<DictData> dimensions = enabledDimensions();
        int min = scoreMin();
        int max = scoreMax();
        JSONObject mapping = nationalMapping();
        List<AssessmentDimensionConfigVo> list = new ArrayList<>(dimensions.size());
        for (DictData dim : dimensions) {
            AssessmentDimensionConfigVo vo = new AssessmentDimensionConfigVo();
            vo.setDimensionCode(dim.getDictValue());
            vo.setDimensionName(dim.getDictLabel());
            vo.setMinScore(min);
            vo.setMaxScore(max);
            vo.setNationalCode(mapping.getStr(dim.getDictValue()));
            list.add(vo);
        }
        return list;
    }

    // ==================== 保存 / 提交 / 确认 / 删除 ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long save(ElderAssessmentSaveDto dto, Long operatorId, String operatorName) {
        validateElderAndType(dto.getElderId(), dto.getAssessmentType());

        ElderAssessment entity = new ElderAssessment();
        entity.setAssessmentNo(generateAssessmentNo(LocalDateTime.now()));
        entity.setElderId(dto.getElderId());
        entity.setAssessmentType(dto.getAssessmentType());
        entity.setVersionNo(nextVersionNo(dto.getElderId(), dto.getAssessmentType()));
        entity.setTotalScore(dto.getTotalScore());
        entity.setCareLevel(careLevelOf(dto.getTotalScore()));
        entity.setStatus(AssessmentStatus.DRAFT.getCode());
        entity.setConclusion(dto.getConclusion());
        entity.setAssessorId(operatorId);
        entity.setAssessorName(operatorName);
        entity.setRemark(dto.getRemark());
        entity.setDelFlag("0");
        entity.setCreateBy(operatorId);
        entity.setUpdateBy(operatorId);
        assessmentMapper.insert(entity);

        writeDimensions(entity.getId(), dto.getDimensions());
        return entity.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, ElderAssessmentSaveDto dto, Long operatorId, String operatorName) {
        ElderAssessment exists = requireEntity(id);
        if (!AssessmentStatus.DRAFT.getCode().equals(exists.getStatus())) {
            throw new BaseException("仅草稿态可修改，请刷新后重试");
        }

        ElderAssessment entity = new ElderAssessment();
        entity.setId(id);
        entity.setTotalScore(dto.getTotalScore());
        entity.setCareLevel(careLevelOf(dto.getTotalScore()));
        entity.setConclusion(dto.getConclusion());
        entity.setAssessorId(operatorId);
        entity.setAssessorName(operatorName);
        entity.setRemark(dto.getRemark());
        entity.setUpdateBy(operatorId);
        int rows = assessmentMapper.updateDraft(entity);
        if (rows == 0) {
            throw new BaseException("评估状态已变化，请刷新后重试");
        }

        // dimensions 为 null 表示不改维度；空列表表示清空
        if (dto.getDimensions() != null) {
            dimensionMapper.deleteByAssessmentId(id);
            writeDimensions(id, dto.getDimensions());
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void submit(Long id, Long operatorId, String operatorName) {
        ElderAssessment entity = requireEntity(id);
        if (!AssessmentStatus.DRAFT.getCode().equals(entity.getStatus())) {
            throw new BaseException("仅草稿态可提交，请刷新后重试");
        }
        if (entity.getTotalScore() == null) {
            throw new BaseException("请填写评估总分（0–50）");
        }

        List<DictData> required = enabledDimensions();
        if (required.isEmpty()) {
            throw new BaseException("能力评估维度未配置，请先在运营配置中心维护字典 " + DICT_DIMENSION);
        }
        List<AssessmentDimension> saved = dimensionMapper.selectByAssessmentId(id);
        Set<String> savedCodes = saved.stream()
                .map(AssessmentDimension::getDimensionCode)
                .collect(Collectors.toSet());
        List<String> missing = required.stream()
                .filter(dim -> !savedCodes.contains(dim.getDictValue()))
                .map(DictData::getDictLabel)
                .collect(Collectors.toList());
        if (!missing.isEmpty()) {
            throw new BaseException("缺少必填维度：" + String.join("、", missing));
        }

        int min = scoreMin();
        int max = scoreMax();
        for (AssessmentDimension dim : saved) {
            if (dim.getScore() == null || dim.getScore() < min || dim.getScore() > max) {
                throw new BaseException("维度「" + dim.getDimensionName() + "」得分不在允许范围 " + min + "–" + max);
            }
        }

        String careLevel = careLevelOf(entity.getTotalScore());
        int rows = assessmentMapper.submit(id, entity.getTotalScore(), careLevel, operatorId, operatorName);
        if (rows == 0) {
            throw new BaseException("评估状态已变化，请刷新后重试");
        }

        ElderAssessment fresh = assessmentMapper.selectById(id);
        insertSnapshot(fresh, dimensionMapper.selectByAssessmentId(id), operatorId, operatorName);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void confirm(Long id, Long operatorId, String operatorName) {
        ElderAssessment entity = requireEntity(id);
        if (!AssessmentStatus.SUBMITTED.getCode().equals(entity.getStatus())) {
            throw new BaseException("仅已提交状态可确认，请刷新后重试");
        }

        int cycleDays = opsRuleConfigService.getInt(RULE_CYCLE_DAYS, "days", 90);
        LocalDate nextReviewDate = cycleDays > 0 ? LocalDate.now().plusDays(cycleDays) : null;
        int rows = assessmentMapper.confirm(id,
                cycleDays > 0 ? cycleDays : null, nextReviewDate, operatorId, operatorName);
        if (rows == 0) {
            throw new BaseException("评估状态已变化，请刷新后重试");
        }

        if (nextReviewDate != null
                && reviewPlanMapper.countActiveByElderAndDueDate(entity.getElderId(), nextReviewDate.toString()) == 0) {
            AssessmentReviewPlan plan = new AssessmentReviewPlan();
            plan.setElderId(entity.getElderId());
            plan.setAssessmentId(id);
            plan.setDueDate(nextReviewDate);
            plan.setStatus("0");
            plan.setOverdueFlag("0");
            plan.setNotified("0");
            plan.setRemark("确认评估自动生成");
            plan.setDelFlag("0");
            plan.setCreateBy(operatorId);
            plan.setUpdateBy(operatorId);
            reviewPlanMapper.insert(plan);
        }

        // FR-3.30.03：确认后自动生成联动建议（独立事务 + 内部全量兜底，失败只告警不阻塞确认）
        assessmentLinkService.autoSuggestOnConfirm(entity, operatorId, operatorName);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(Long id) {
        ElderAssessment entity = requireEntity(id);
        if (!AssessmentStatus.DRAFT.getCode().equals(entity.getStatus())) {
            throw new BaseException("仅草稿态可删除，已提交/已确认记录不可删除");
        }
        int rows = assessmentMapper.removeLogic(id);
        if (rows == 0) {
            throw new BaseException("评估状态已变化，请刷新后重试");
        }
        dimensionMapper.deleteByAssessmentId(id);
    }

    // ==================== 复评计划 ====================

    @Override
    public PageResponse<AssessmentReviewPlanVo> reviewPage(AssessmentReviewPlan query, Integer pageNum, Integer pageSize) {
        PageMethod.startPage(pageNum, pageSize);
        Page<AssessmentReviewPlan> page = reviewPlanMapper.selectPage(query);
        return PageResponse.of(page, AssessmentReviewPlanVo.class);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void reviewFinish(Long id, Long operatorId) {
        AssessmentReviewPlan plan = reviewPlanMapper.selectById(id);
        if (plan == null) {
            throw new BaseException("复评计划不存在");
        }
        if (!"0".equals(plan.getStatus())) {
            throw new BaseException("该计划已完成或已取消，无需重复操作");
        }
        int rows = reviewPlanMapper.finish(id, operatorId);
        if (rows == 0) {
            throw new BaseException("计划状态已变化，请刷新后重试");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void reviewCancel(Long id, String remark, Long operatorId) {
        AssessmentReviewPlan plan = reviewPlanMapper.selectById(id);
        if (plan == null) {
            throw new BaseException("复评计划不存在");
        }
        if (!"0".equals(plan.getStatus())) {
            throw new BaseException("该计划已完成或已取消，无需重复操作");
        }
        if (StrUtil.isBlank(remark)) {
            throw new BaseException("取消原因必填（复评计划不得静默消失）");
        }
        int rows = reviewPlanMapper.cancel(id, remark, operatorId);
        if (rows == 0) {
            throw new BaseException("计划状态已变化，请刷新后重试");
        }
    }

    @Override
    public int scanOverdue() {
        return reviewPlanMapper.scanOverdue();
    }

    // ==================== 退住联动 ====================

    /**
     * 退住流程调用：出院时确保存在出院评估小结。
     * <p>
     * 口径：当天幂等；自动生成不阻塞退住。内容引用最近一次已确认评估并明确标注来源，
     * 维度同样引自该次评估；生成后即为已提交并落版本快照（历史版本只读）。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void ensureDischargeSummary(Long elderId, Long operatorId, String operatorName) {
        if (elderId == null) {
            return;
        }
        if (assessmentMapper.existsTypeToday(elderId, AssessmentType.DISCHARGE.getCode(), LocalDate.now().toString()) > 0) {
            log.info("老人 {} 今日已有出院评估，跳过自动生成", elderId);
            return;
        }
        ElderAssessment latest = assessmentMapper.latestConfirmed(elderId);

        StringBuilder conclusion = new StringBuilder("（退住流程自动生成）出院小结：");
        if (latest == null) {
            conclusion.append("该老人无在档能力评估记录。");
        } else {
            conclusion.append("最近一次").append(typeName(latest.getAssessmentType()))
                    .append("结论为「").append(StrUtil.blankToDefault(latest.getCareLevel(), "-")).append("」")
                    .append("（单号 ").append(latest.getAssessmentNo()).append("）");
            if (latest.getConfirmTime() != null) {
                conclusion.append("，确认时间 ").append(latest.getConfirmTime()
                        .format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")));
            }
            conclusion.append("；原评估结论：")
                    .append(StrUtil.blankToDefault(latest.getConclusion(), "无"));
        }

        ElderAssessment entity = new ElderAssessment();
        entity.setAssessmentNo(generateAssessmentNo(LocalDateTime.now()));
        entity.setElderId(elderId);
        entity.setAssessmentType(AssessmentType.DISCHARGE.getCode());
        entity.setVersionNo(nextVersionNo(elderId, AssessmentType.DISCHARGE.getCode()));
        entity.setTotalScore(latest == null ? null : latest.getTotalScore());
        entity.setCareLevel(latest == null ? null : latest.getCareLevel());
        entity.setStatus(AssessmentStatus.SUBMITTED.getCode());
        entity.setConclusion(conclusion.toString());
        entity.setAssessorId(operatorId);
        entity.setAssessorName(operatorName);
        entity.setRemark("来源：退住结算自动生成"
                + (latest == null ? "" : "；维度与结论引自单号 " + latest.getAssessmentNo()));
        entity.setDelFlag("0");
        entity.setCreateBy(operatorId);
        entity.setUpdateBy(operatorId);
        assessmentMapper.insert(entity);

        if (latest != null) {
            List<AssessmentDimension> reference = dimensionMapper.selectByAssessmentId(latest.getId());
            List<AssessmentDimension> copied = new ArrayList<>(reference.size());
            for (AssessmentDimension ref : reference) {
                AssessmentDimension dim = new AssessmentDimension();
                dim.setAssessmentId(entity.getId());
                dim.setDimensionCode(ref.getDimensionCode());
                dim.setDimensionName(ref.getDimensionName());
                dim.setScore(ref.getScore());
                dim.setNationalCode(ref.getNationalCode());
                copied.add(dim);
            }
            if (!copied.isEmpty()) {
                dimensionMapper.insertBatch(copied);
            }
            insertSnapshot(entity, copied, operatorId, operatorName);
        }
        log.info("老人 {} 出院评估小结已自动生成，assessmentId={}", elderId, entity.getId());
    }

    // ==================== 私有方法 ====================

    private ElderAssessment requireEntity(Long id) {
        ElderAssessment entity = assessmentMapper.selectById(id);
        if (entity == null) {
            throw new BaseException("评估记录不存在");
        }
        return entity;
    }

    private void validateElderAndType(Long elderId, String assessmentType) {
        if (elderId == null) {
            throw new BaseException("请选择评估对象");
        }
        if (elderMapper.selectByPrimaryKey(elderId) == null) {
            throw new BaseException("评估对象不存在");
        }
        if (AssessmentType.of(assessmentType) == null) {
            throw new BaseException("评估类型不合法");
        }
    }

    private Integer nextVersionNo(Long elderId, String assessmentType) {
        Integer max = assessmentMapper.maxVersionNo(elderId, assessmentType);
        return max == null ? 1 : max + 1;
    }

    private String generateAssessmentNo(LocalDateTime now) {
        return "AS" + now.format(NO_FORMATTER) + cn.hutool.core.util.RandomUtil.randomNumbers(2);
    }

    private String careLevelOf(Integer totalScore) {
        return totalScore == null ? null : CareGrade.ofTotal(totalScore).getName();
    }

    private String typeName(String code) {
        AssessmentType type = AssessmentType.of(code);
        return type == null ? StrUtil.blankToDefault(code, "-") : type.getName();
    }

    private List<DictData> enabledDimensions() {
        List<DictData> all = dictConfigService.dataListByType(DICT_DIMENSION);
        if (all == null) {
            return List.of();
        }
        return all.stream()
                .filter(dim -> "0".equals(dim.getStatus()))
                .collect(Collectors.toList());
    }

    private int scoreMin() {
        return opsRuleConfigService.getInt(RULE_SCORE_RANGE, "min", 1);
    }

    private int scoreMax() {
        return opsRuleConfigService.getInt(RULE_SCORE_RANGE, "max", 5);
    }

    private JSONObject nationalMapping() {
        String raw = opsRuleConfigService.getValue(RULE_NATIONAL_MAPPING);
        if (StrUtil.isBlank(raw)) {
            return new JSONObject();
        }
        try {
            JSONObject parsed = JSONUtil.parseObj(raw);
            JSONObject mapping = parsed.getJSONObject("mapping");
            return mapping == null ? new JSONObject() : mapping;
        } catch (Exception e) {
            log.warn("解析国标映射规则失败，按空映射处理：ruleCode={}, value={}", RULE_NATIONAL_MAPPING, raw, e);
            return new JSONObject();
        }
    }

    /**
     * 写入维度行：编码为空的忽略，得分为空的视为未填不入库（提交时校验拦截）；同编码后者覆盖前者。
     */
    private void writeDimensions(Long assessmentId, List<ElderAssessmentSaveDto.DimensionItem> items) {
        if (items == null || items.isEmpty()) {
            return;
        }
        Map<String, ElderAssessmentSaveDto.DimensionItem> distinct = new LinkedHashMap<>();
        for (ElderAssessmentSaveDto.DimensionItem item : items) {
            if (item == null || StrUtil.isBlank(item.getDimensionCode())) {
                continue;
            }
            distinct.put(item.getDimensionCode(), item);
        }
        List<AssessmentDimension> rows = new ArrayList<>(distinct.size());
        for (Map.Entry<String, ElderAssessmentSaveDto.DimensionItem> entry : distinct.entrySet()) {
            ElderAssessmentSaveDto.DimensionItem item = entry.getValue();
            if (item.getScore() == null) {
                continue;
            }
            AssessmentDimension dim = new AssessmentDimension();
            dim.setAssessmentId(assessmentId);
            dim.setDimensionCode(entry.getKey());
            dim.setDimensionName(resolveDimensionName(entry.getKey()));
            dim.setScore(item.getScore());
            rows.add(dim);
        }
        if (!rows.isEmpty()) {
            dimensionMapper.insertBatch(rows);
        }
    }

    private String resolveDimensionName(String code) {
        return enabledDimensions().stream()
                .filter(dim -> code.equals(dim.getDictValue()))
                .map(DictData::getDictLabel)
                .findFirst()
                .orElse(code);
    }

    private void insertSnapshot(ElderAssessment entity, List<AssessmentDimension> dimensions,
                                Long operatorId, String operatorName) {
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("assessmentNo", entity.getAssessmentNo());
        root.put("elderId", entity.getElderId());
        root.put("assessmentType", entity.getAssessmentType());
        root.put("versionNo", entity.getVersionNo());
        root.put("totalScore", entity.getTotalScore());
        root.put("careLevel", entity.getCareLevel());
        root.put("status", entity.getStatus());
        root.put("conclusion", entity.getConclusion());
        root.put("snapshotTime", LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));

        List<Map<String, Object>> dimJson = new ArrayList<>();
        for (AssessmentDimension dim : dimensions) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("dimensionCode", dim.getDimensionCode());
            item.put("dimensionName", dim.getDimensionName());
            item.put("score", dim.getScore());
            item.put("nationalCode", dim.getNationalCode());
            dimJson.add(item);
        }
        root.put("dimensions", dimJson);

        AssessmentVersion version = new AssessmentVersion();
        version.setAssessmentId(entity.getId());
        version.setVersionNo(entity.getVersionNo());
        version.setSnapshot(JSONUtil.toJsonStr(root));
        version.setOperatorId(operatorId);
        version.setOperatorName(operatorName);
        versionMapper.insert(version);
    }
}
