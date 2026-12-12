package com.itxinfei.eldercare.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.dto.MealExecuteDto;
import com.itxinfei.eldercare.dto.MealItemSaveDto;
import com.itxinfei.eldercare.dto.MealPlanGenerateDto;
import com.itxinfei.eldercare.entity.MealExecuteRecord;
import com.itxinfei.eldercare.entity.MealPlan;
import com.itxinfei.eldercare.entity.MealPlanItem;
import com.itxinfei.eldercare.exception.BaseException;
import com.itxinfei.eldercare.mapper.MealExecuteRecordMapper;
import com.itxinfei.eldercare.mapper.MealPlanItemMapper;
import com.itxinfei.eldercare.mapper.MealPlanMapper;
import com.itxinfei.eldercare.service.MealService;
import com.itxinfei.eldercare.service.OpsRuleConfigService;
import com.itxinfei.eldercare.vo.MealExecuteRecordVo;
import com.itxinfei.eldercare.vo.MealGenerateResultVo;
import com.itxinfei.eldercare.vo.MealPlanVo;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jakarta.annotation.Resource;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 机构膳食营养配餐 ServiceImpl（14.5.125 / FR-3.30.10）。
 * <p>
 * 拍板口径（2026-11-27）：
 * q1_a 计划粒度 = 周起始日 + 等级 + 膳食类别；uk(week_start, level_name, meal_type)，重复生成跳过；
 * q2_a 只要有等级未配置膳食类别，本次整体拒绝并返回告警清单，绝不静默按默认；
 * q3_a 计划必须先发布（status=1）才可登记执行，登记后进入执行中（2）。
 * 边界：不涉及 FR-3.10 点餐下单。
 *
 * @author itxinfei-eldercare
 */
@Slf4j
@Service
public class MealServiceImpl implements MealService {

    /** 等级→膳食类别映射规则键（FR-3.21，可配） */
    private static final String RULE_DIET_MAP = "meal.dietCategoryMap";

    /** 各餐次营养目标规则键（不写死，待 Q-233） */
    private static final String RULE_NUTRITION = "meal.nutritionTargets";

    /** 每周包含餐次规则键 */
    private static final String RULE_MEAL_TIMES = "meal.mealTimes";

    /** 按餐次的建议菜品规则键（仅建议，可改） */
    private static final String RULE_DISHES = "meal.dishSuggestions";

    /** 代码兜底：餐次（配置缺失时用，与需求 F05 建议值一致） */
    private static final List<String> DEFAULT_MEAL_TIMES = List.of("早餐", "午餐", "晚餐");

    /** 代码兜底：留样默认是（GB 31654 留样要求，建议默认） */
    private static final String SAMPLE_YES = "1";

    private static final String STATUS_DRAFT = "0";
    private static final String STATUS_PUBLISHED = "1";
    private static final String STATUS_EXECUTING = "2";
    private static final String ABNORMAL_YES = "1";

    @Resource
    private MealPlanMapper planMapper;
    @Resource
    private MealPlanItemMapper itemMapper;
    @Resource
    private MealExecuteRecordMapper recordMapper;
    @Resource
    private OpsRuleConfigService opsRuleConfigService;

    @Override
    public PageResponse<MealPlanVo> planPage(MealPlan query, Integer pageNum, Integer pageSize) {
        PageHelper.startPage(pageNum, pageSize);
        Page<MealPlan> page = planMapper.selectPage(query);
        return PageResponse.of(page, MealPlanVo.class);
    }

    @Override
    public MealPlanVo planDetail(Long id) {
        MealPlan plan = planMapper.selectById(id);
        if (plan == null) {
            throw new BaseException("配餐计划不存在或已删除");
        }
        MealPlanVo vo = BeanUtil.copyProperties(plan, MealPlanVo.class);
        vo.setItems(itemMapper.selectByPlanId(id));
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public MealGenerateResultVo generate(MealPlanGenerateDto dto, Long operatorId, String operatorName) {
        // 1. 待处理等级：指定优先，否则取在住老人当前有效等级
        List<String> levels = dto.getLevelNames() == null || dto.getLevelNames().isEmpty()
                ? planMapper.selectActiveLevels()
                : dto.getLevelNames().stream().filter(StrUtil::isNotBlank).distinct().collect(Collectors.toList());
        if (levels.isEmpty()) {
            throw new BaseException("没有可生成计划的护理等级：请先完成评估结论（FR-3.30.03）");
        }

        // 2. q2_a：先做全量校验，任一等级缺类别即整体拒绝并给告警清单
        Map<String, String> dietMap = parseDietMap();
        List<String> missing = levels.stream().filter(level -> !dietMap.containsKey(level)).collect(Collectors.toList());
        if (!missing.isEmpty()) {
            throw new BaseException("以下等级未配置膳食类别，无法生成计划，请先在运营配置 meal.dietCategoryMap 补齐："
                    + String.join("、", missing));
        }

        // 3. 铺建议值（全部来自配置，不写死）
        List<String> mealTimes = parseMealTimes();
        Map<String, String> dishMap = parseDishMap();
        JSONObject nutrition = parseNutrition();

        int generated = 0;
        int duplicated = 0;
        for (String level : levels) {
            String mealType = dietMap.get(level);
            if (planMapper.countByUk(dto.getWeekStart(), level, mealType) > 0) {
                duplicated++;
                continue;
            }
            MealPlan plan = new MealPlan();
            plan.setWeekStart(dto.getWeekStart());
            plan.setLevelName(level);
            plan.setMealType(mealType);
            plan.setStatus(STATUS_DRAFT);
            plan.setNutritionTarget(nutrition.toString());
            plan.setSampleRetention(SAMPLE_YES);
            plan.setCreateBy(operatorId);
            plan.setUpdateBy(operatorId);
            planMapper.insert(plan);

            int sortNo = 100;
            for (String mealTime : mealTimes) {
                MealPlanItem item = new MealPlanItem();
                item.setPlanId(plan.getId());
                item.setMealTime(mealTimeCode(mealTime));
                item.setMealTimeName(mealTime);
                item.setDish(dishMap.getOrDefault(mealTime, ""));
                item.setNutritionTarget(nutrition.getJSONObject(mealTime) != null
                        ? nutrition.getJSONObject(mealTime).toString() : null);
                item.setSampleRetention(SAMPLE_YES);
                item.setSortNo(sortNo);
                item.setCreateBy(operatorId);
                item.setUpdateBy(operatorId);
                itemMapper.insert(item);
                sortNo += 10;
            }
            generated++;
        }

        MealGenerateResultVo result = new MealGenerateResultVo();
        result.setGenerated(generated);
        result.setDuplicated(duplicated);
        result.setSkipped(0);
        result.setWarnings(new ArrayList<>());
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void publish(Long planId, Long operatorId, String operatorName) {
        MealPlan plan = planMapper.selectById(planId);
        if (plan == null) {
            throw new BaseException("配餐计划不存在或已删除");
        }
        if (!STATUS_DRAFT.equals(plan.getStatus())) {
            throw new BaseException("仅草稿状态的计划可发布，当前状态：" + plan.getStatus());
        }
        int rows = planMapper.publish(planId, operatorId, operatorName);
        if (rows <= 0) {
            throw new BaseException("发布失败：计划状态已变化，请刷新后重试");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void saveItems(MealItemSaveDto dto, Long operatorId) {
        MealPlan plan = planMapper.selectById(dto.getPlanId());
        if (plan == null) {
            throw new BaseException("配餐计划不存在或已删除");
        }
        if (!STATUS_DRAFT.equals(plan.getStatus())) {
            throw new BaseException("计划已发布，明细不可修改；如需调整请重新生成");
        }
        // 全量覆盖：逻辑删旧明细后插入新明细，保证同餐次唯一
        itemMapper.deleteByPlanId(dto.getPlanId(), operatorId);
        int sortNo = 100;
        for (MealItemSaveDto.Item item : dto.getItems()) {
            MealPlanItem entity = new MealPlanItem();
            entity.setPlanId(dto.getPlanId());
            entity.setMealTime(item.getMealTime());
            entity.setMealTimeName(mealTimeName(item.getMealTime()));
            entity.setDish(item.getDish());
            entity.setSampleRetention(StrUtil.isBlank(item.getSampleRetention())
                    ? SAMPLE_YES : item.getSampleRetention());
            entity.setSortNo(sortNo);
            entity.setCreateBy(operatorId);
            entity.setUpdateBy(operatorId);
            itemMapper.insert(entity);
            sortNo += 10;
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long execute(MealExecuteDto dto, Long operatorId, String operatorName) {
        MealPlan plan = planMapper.selectById(dto.getPlanId());
        if (plan == null) {
            throw new BaseException("配餐计划不存在或已删除");
        }
        // q3_a：必须先发布
        if (!STATUS_PUBLISHED.equals(plan.getStatus()) && !STATUS_EXECUTING.equals(plan.getStatus())) {
            throw new BaseException("计划尚未发布，不能登记执行；请先在配餐计划里发布");
        }
        boolean abnormal = ABNORMAL_YES.equals(dto.getAbnormal());
        if (abnormal && StrUtil.isBlank(dto.getAbnormalDesc())) {
            throw new BaseException("登记异常时必须填写异常说明");
        }

        MealExecuteRecord record = new MealExecuteRecord();
        record.setPlanId(dto.getPlanId());
        record.setItemId(dto.getItemId());
        record.setExecuteDate(dto.getExecuteDate());
        record.setMealTime(dto.getMealTime());
        record.setMealTimeName(mealTimeName(dto.getMealTime()));
        record.setActual(dto.getActual());
        record.setAbnormal(abnormal ? ABNORMAL_YES : "0");
        record.setAbnormalDesc(abnormal ? dto.getAbnormalDesc() : null);
        record.setSampleRetention(SAMPLE_YES);
        record.setEvidence(dto.getEvidence());
        record.setOperatorId(operatorId);
        record.setOperatorName(operatorName);
        record.setExecuteTime(LocalDateTime.now());
        record.setRemark(dto.getRemark());
        record.setCreateBy(operatorId);
        record.setUpdateBy(operatorId);
        recordMapper.insert(record);

        // 首次登记后进入执行中
        if (STATUS_PUBLISHED.equals(plan.getStatus())) {
            planMapper.updateStatus(plan.getId(), STATUS_EXECUTING);
        }
        return record.getId();
    }

    @Override
    public PageResponse<MealExecuteRecordVo> recordPage(MealExecuteRecord query, Integer pageNum, Integer pageSize) {
        PageHelper.startPage(pageNum, pageSize);
        Page<MealExecuteRecord> page = recordMapper.selectPage(query);
        PageResponse<MealExecuteRecordVo> response = PageResponse.of(page, MealExecuteRecordVo.class);
        fillPlanSnapshot(response.getRecords());
        return response;
    }

    @Override
    public MealExecuteRecordVo recordDetail(Long id) {
        MealExecuteRecord record = recordMapper.selectById(id);
        if (record == null) {
            throw new BaseException("执行记录不存在或已删除");
        }
        MealExecuteRecordVo vo = BeanUtil.copyProperties(record, MealExecuteRecordVo.class);
        fillPlanSnapshot(List.of(vo));
        return vo;
    }

    @Override
    public List<String> levelOptions() {
        return planMapper.selectActiveLevels();
    }

    /**
     * 列表/详情补计划快照（周起始、等级、类别），避免逐行回查。
     */
    private void fillPlanSnapshot(List<MealExecuteRecordVo> records) {
        if (records == null || records.isEmpty()) {
            return;
        }
        for (MealExecuteRecordVo vo : records) {
            MealPlan plan = planMapper.selectById(vo.getPlanId());
            if (plan == null) {
                continue;
            }
            vo.setWeekStart(plan.getWeekStart());
            vo.setLevelName(plan.getLevelName());
            vo.setMealType(plan.getMealType());
        }
    }

    // ---------------- 配置解析（FR-3.21） ----------------

    /** 等级→膳食类别映射；配置缺失返回空 map（由调用方拒绝并告警） */
    private Map<String, String> parseDietMap() {
        String raw = opsRuleConfigService.getValue(RULE_DIET_MAP);
        Map<String, String> map = new LinkedHashMap<>();
        if (StrUtil.isBlank(raw)) {
            return map;
        }
        JSONObject obj = JSONUtil.parseObj(raw);
        for (String key : obj.keySet()) {
            map.put(key, obj.getStr(key));
        }
        return map;
    }

    /** 每周餐次；配置缺失用代码兜底三餐 */
    private List<String> parseMealTimes() {
        String raw = opsRuleConfigService.getValue(RULE_MEAL_TIMES);
        if (StrUtil.isBlank(raw)) {
            return DEFAULT_MEAL_TIMES;
        }
        JSONArray array = JSONUtil.parseObj(raw).getJSONArray("times");
        if (array == null || array.isEmpty()) {
            return DEFAULT_MEAL_TIMES;
        }
        List<String> times = new ArrayList<>();
        for (int i = 0; i < array.size(); i++) {
            if (StrUtil.isNotBlank(array.getStr(i))) {
                times.add(array.getStr(i));
            }
        }
        return times.isEmpty() ? DEFAULT_MEAL_TIMES : times;
    }

    /** 按餐次的建议菜品 */
    private Map<String, String> parseDishMap() {
        String raw = opsRuleConfigService.getValue(RULE_DISHES);
        Map<String, String> map = new LinkedHashMap<>();
        if (StrUtil.isBlank(raw)) {
            return map;
        }
        JSONObject obj = JSONUtil.parseObj(raw);
        for (String key : obj.keySet()) {
            JSONArray dishes = obj.getJSONArray(key);
            if (dishes == null || dishes.isEmpty()) {
                continue;
            }
            List<String> names = new ArrayList<>();
            for (int i = 0; i < dishes.size(); i++) {
                if (StrUtil.isNotBlank(dishes.getStr(i))) {
                    names.add(dishes.getStr(i));
                }
            }
            map.put(key, String.join("、", names));
        }
        return map;
    }

    /** 各餐次营养目标（整份快照，待 Q-233） */
    private JSONObject parseNutrition() {
        String raw = opsRuleConfigService.getValue(RULE_NUTRITION);
        if (StrUtil.isBlank(raw)) {
            return new JSONObject();
        }
        JSONObject obj = JSONUtil.parseObj(raw);
        return obj == null ? new JSONObject() : obj;
    }

    /** 餐次名称 → 编码 */
    private String mealTimeCode(String name) {
        if (name == null) {
            return null;
        }
        switch (name) {
            case "早餐":
                return "1";
            case "午餐":
                return "2";
            case "晚餐":
                return "3";
            case "加餐":
                return "4";
            default:
                return "9";
        }
    }

    /** 餐次编码 → 名称 */
    private String mealTimeName(String code) {
        if (code == null) {
            return null;
        }
        switch (code) {
            case "1":
                return "早餐";
            case "2":
                return "午餐";
            case "3":
                return "晚餐";
            case "4":
                return "加餐";
            default:
                return code;
        }
    }
}
