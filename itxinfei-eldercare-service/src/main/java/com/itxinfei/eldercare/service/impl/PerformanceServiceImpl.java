package com.itxinfei.eldercare.service.impl;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.dto.PerformanceSaveDto;
import com.itxinfei.eldercare.entity.PerformanceSuggested;
import com.itxinfei.eldercare.exception.BaseException;
import com.itxinfei.eldercare.mapper.PerformanceSuggestedMapper;
import com.itxinfei.eldercare.service.OpsRuleConfigService;
import com.itxinfei.eldercare.service.PerformanceService;
import com.itxinfei.eldercare.utils.UserThreadLocal;
import com.itxinfei.eldercare.vo.PerformanceVo;
import org.springframework.stereotype.Service;

import jakarta.annotation.Resource;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * 绩效 ServiceImpl（14.5.101 / FR-3.24.02）。
 * <p>
 * 总分 = Σ(指标分×权重)；权重取 hr.performance.weights、阈值取
 * hr.performance.grade.thresholds，未配置时用代码默认值（建议值待 Q-201）。
 *
 * @author itxinfei-eldercare
 */
@Service
public class PerformanceServiceImpl implements PerformanceService {

    private static final String RULE_WEIGHTS = "hr.performance.weights";
    private static final String RULE_THRESHOLDS = "hr.performance.grade.thresholds";

    /** 与初始化 SQL 保持一致的代码兜底权重（Σ=1） */
    private static final String DEFAULT_WEIGHTS_JSON =
            "{\"items\":[{\"code\":\"work_quality\",\"name\":\"工作质量\",\"weight\":0.4},"
                    + "{\"code\":\"attendance\",\"name\":\"出勤纪律\",\"weight\":0.3},"
                    + "{\"code\":\"service\",\"name\":\"服务满意度\",\"weight\":0.3}]}";

    private static final Pattern PERIOD_PATTERN = Pattern.compile("^\\d{4}-\\d{2}$");

    @Resource
    private PerformanceSuggestedMapper performanceSuggestedMapper;

    @Resource
    private OpsRuleConfigService opsRuleConfigService;

    @Override
    public PageResponse<PerformanceVo> page(PerformanceSuggested query, Integer pageNum, Integer pageSize) {
        PageHelper.startPage(pageNum, pageSize);
        Page<PerformanceVo> page = performanceSuggestedMapper.selectPage(query);
        page.getResult().forEach(this::fillNames);
        return PageResponse.of(page, PerformanceVo.class);
    }

    @Override
    public PerformanceVo detail(Long id) {
        PerformanceVo vo = performanceSuggestedMapper.selectById(id);
        if (vo == null) {
            throw new BaseException("绩效记录不存在");
        }
        return fillNames(vo);
    }

    @Override
    public Long save(PerformanceSaveDto dto) {
        checkPeriod(dto.getStaffId(), dto.getPeriod());
        if (performanceSuggestedMapper.selectByStaffAndPeriod(dto.getStaffId(), dto.getPeriod()) != null) {
            throw new BaseException("该员工在此周期已有绩效记录：" + dto.getPeriod());
        }
        Calculated calculated = calculate(dto);
        PerformanceSuggested entity = new PerformanceSuggested();
        entity.setStaffId(dto.getStaffId());
        entity.setPeriod(dto.getPeriod().trim());
        entity.setScore(calculated.score);
        entity.setIndicatorItems(calculated.indicatorItems);
        entity.setGrade(calculated.grade);
        entity.setPerfStatus("0");
        entity.setRemark(dto.getRemark());
        Long userId = UserThreadLocal.getMgtUserId();
        entity.setCreateBy(userId);
        entity.setUpdateBy(userId);
        performanceSuggestedMapper.insert(entity);
        return entity.getId();
    }

    @Override
    public void update(PerformanceSaveDto dto) {
        if (dto.getId() == null) {
            throw new BaseException("主键不能为空");
        }
        PerformanceVo existing = performanceSuggestedMapper.selectById(dto.getId());
        if (existing == null) {
            throw new BaseException("绩效记录不存在");
        }
        if (!"0".equals(existing.getPerfStatus())) {
            throw new BaseException("已确认的评分不可修改");
        }
        if (dto.getStaffId() == null || dto.getPeriod() == null) {
            throw new BaseException("员工与考核周期不能为空");
        }
        checkPeriod(dto.getStaffId(), dto.getPeriod());
        Calculated calculated = calculate(dto);
        PerformanceSuggested entity = new PerformanceSuggested();
        entity.setId(dto.getId());
        entity.setScore(calculated.score);
        entity.setIndicatorItems(calculated.indicatorItems);
        entity.setGrade(calculated.grade);
        entity.setRemark(dto.getRemark());
        entity.setUpdateBy(UserThreadLocal.getMgtUserId());
        performanceSuggestedMapper.update(entity);
    }

    @Override
    public void confirm(Long id) {
        PerformanceVo existing = performanceSuggestedMapper.selectById(id);
        if (existing == null) {
            throw new BaseException("绩效记录不存在");
        }
        if ("1".equals(existing.getPerfStatus())) {
            throw new BaseException("评分已确认，无需重复操作");
        }
        if (performanceSuggestedMapper.confirm(id) == 0) {
            throw new BaseException("状态已变化，请刷新后重试");
        }
    }

    @Override
    public Map<String, Object> rules() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("weights", loadWeights());
        result.put("thresholds", loadThresholds());
        return result;
    }

    // ---------- 计算 ----------

    private Calculated calculate(PerformanceSaveDto dto) {
        List<Map<String, Object>> weights = loadWeights();
        BigDecimal total;
        String itemsJson;
        if (dto.getItems() != null && !dto.getItems().isEmpty()) {
            BigDecimal sum = BigDecimal.ZERO;
            List<Map<String, Object>> details = new ArrayList<>();
            for (PerformanceSaveDto.Item item : dto.getItems()) {
                if (item.getCode() == null || item.getCode().trim().isEmpty()) {
                    throw new BaseException("指标编码不能为空");
                }
                if (item.getScore() == null) {
                    throw new BaseException("指标得分不能为空：" + item.getCode());
                }
                BigDecimal score = item.getScore();
                if (score.compareTo(BigDecimal.ZERO) < 0 || score.compareTo(new BigDecimal("100")) > 0) {
                    throw new BaseException("指标得分需在 0-100 之间：" + item.getCode());
                }
                Map<String, Object> weightItem = findWeight(weights, item.getCode().trim());
                if (weightItem == null) {
                    throw new BaseException("指标不在权重配置中：" + item.getCode());
                }
                BigDecimal weight = (BigDecimal) weightItem.get("weight");
                sum = sum.add(score.multiply(weight));
                Map<String, Object> detail = new LinkedHashMap<>();
                detail.put("code", item.getCode().trim());
                detail.put("name", item.getName() == null || item.getName().trim().isEmpty()
                        ? weightItem.get("name") : item.getName().trim());
                detail.put("score", score);
                detail.put("weight", weight);
                details.add(detail);
            }
            total = sum.setScale(2, RoundingMode.HALF_UP);
            itemsJson = JSON.toJSONString(details);
        } else if (dto.getScore() != null) {
            total = dto.getScore().setScale(2, RoundingMode.HALF_UP);
            itemsJson = null;
        } else {
            throw new BaseException("请填写指标得分或总分");
        }
        String grade = gradeOf(total, loadThresholds());
        return new Calculated(total, itemsJson, grade);
    }

    private void checkPeriod(Long staffId, String period) {
        if (staffId == null) {
            throw new BaseException("员工不能为空");
        }
        if (period == null || !PERIOD_PATTERN.matcher(period.trim()).matches()) {
            throw new BaseException("考核周期格式应为 yyyy-MM");
        }
    }

    private Map<String, Object> findWeight(List<Map<String, Object>> weights, String code) {
        for (Map<String, Object> item : weights) {
            if (code.equals(item.get("code"))) {
                return item;
            }
        }
        return null;
    }

    private String gradeOf(BigDecimal score, Map<String, BigDecimal> thresholds) {
        String grade = "D";
        for (Map.Entry<String, BigDecimal> entry : thresholds.entrySet()) {
            if (score.compareTo(entry.getValue()) >= 0) {
                return entry.getKey();
            }
        }
        return grade;
    }

    private List<Map<String, Object>> loadWeights() {
        String json = opsRuleConfigService.getValue(RULE_WEIGHTS);
        if (json == null || json.trim().isEmpty()) {
            json = DEFAULT_WEIGHTS_JSON;
        }
        JSONArray items = JSON.parseObject(json).getJSONArray("items");
        List<Map<String, Object>> result = new ArrayList<>();
        for (int i = 0; i < items.size(); i++) {
            JSONObject item = items.getJSONObject(i);
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("code", item.getString("code"));
            map.put("name", item.getString("name"));
            map.put("weight", BigDecimal.valueOf(item.getDoubleValue("weight")));
            result.add(map);
        }
        return result;
    }

    private Map<String, BigDecimal> loadThresholds() {
        String json = opsRuleConfigService.getValue(RULE_THRESHOLDS);
        Map<String, BigDecimal> result = new LinkedHashMap<>();
        if (json == null || json.trim().isEmpty()) {
            result.put("A", new BigDecimal("90"));
            result.put("B", new BigDecimal("80"));
            result.put("C", new BigDecimal("70"));
            result.put("D", BigDecimal.ZERO);
            return result;
        }
        JSONObject object = JSON.parseObject(json);
        result.put("A", object.containsKey("A") ? object.getBigDecimal("A") : new BigDecimal("90"));
        result.put("B", object.containsKey("B") ? object.getBigDecimal("B") : new BigDecimal("80"));
        result.put("C", object.containsKey("C") ? object.getBigDecimal("C") : new BigDecimal("70"));
        result.put("D", object.containsKey("D") ? object.getBigDecimal("D") : BigDecimal.ZERO);
        return result;
    }

    private PerformanceVo fillNames(PerformanceVo vo) {
        if (vo == null) {
            return null;
        }
        Map<String, String> status = new HashMap<>();
        status.put("0", "草稿");
        status.put("1", "已确认");
        vo.setPerfStatusName(status.get(vo.getPerfStatus()));
        return vo;
    }

    /** 计算结果临时载体 */
    private static class Calculated {
        private final BigDecimal score;
        private final String indicatorItems;
        private final String grade;

        private Calculated(BigDecimal score, String indicatorItems, String grade) {
            this.score = score;
            this.indicatorItems = indicatorItems;
            this.grade = grade;
        }
    }
}
