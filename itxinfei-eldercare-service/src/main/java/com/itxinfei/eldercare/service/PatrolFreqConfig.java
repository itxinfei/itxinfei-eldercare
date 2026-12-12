package com.itxinfei.eldercare.service;

import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import jakarta.annotation.Resource;
import java.util.Map;

/**
 * 分级巡查频次配置解析（FR-3.30.06 / 14.5.123；与 FR-3.30.03 共用同一套口径）。
 * <p>
 * 配置键 {@code assessment.levelPatrolFreq}（FR-3.21 运营配置）为等级 → 结构化对象：
 * <pre>
 * {"能力完好":{"intervalHours":12,"minTimesPerDay":2,"nightRequired":true,"freqText":"每日≥2次"}, ...}
 * </pre>
 * intervalHours / minTimesPerDay / nightRequired 供本卡排程，freqText 供 FR-3.30.03 台账展示与告知。
 * 升级前为中文文案（如「每日1次」），本类同时兼容旧值，避免历史配置导致生成失败。
 * <p>
 * 取值优先级：配置存在且该等级有值 → 用配置；配置整体缺失 → 用代码默认（GB 48013 7.1.3 口径）；
 * 配置 JSON 损坏 → 记 error 并回退默认（保证计划可生成，不因一处配置写错整体停摆）。
 * 默认值均为建议值，待业务确认（Q-233），官方原件待复核。
 *
 * @author itxinfei-eldercare
 */
@Slf4j
@Component
public class PatrolFreqConfig {

    /** 等级 → 巡查频次规则键（FR-3.21 配置化；FR-3.30.03 展示与 FR-3.30.06 排程共用） */
    public static final String RULE_PATROL_FREQ = "assessment.levelPatrolFreq";

    /** 单等级频次参数（值对象） */
    @Getter
    public static class PatrolFreq {
        /** 巡查间隔小时（排程步长） */
        private final Integer intervalHours;
        /** 每日最少次数（展示与校验） */
        private final Integer minTimesPerDay;
        /** 夜间 20:00–06:00 是否必查 */
        private final Boolean nightRequired;
        /** 频次文案（台账展示） */
        private final String freqText;

        public PatrolFreq(Integer intervalHours, Integer minTimesPerDay, Boolean nightRequired, String freqText) {
            this.intervalHours = intervalHours;
            this.minTimesPerDay = minTimesPerDay;
            this.nightRequired = nightRequired;
            this.freqText = freqText;
        }
    }

    /** 代码默认（与 docs/sql/fr33006_patrol.sql 种子一致）：GB 48013 公开转载全文 7.1.3，待 Q-233 复核 */
    private static final Map<String, PatrolFreq> DEFAULT = Map.of(
            "能力完好", new PatrolFreq(12, 2, true, "每日≥2次"),
            "轻度失能", new PatrolFreq(12, 2, true, "每日≥2次"),
            "中度失能", new PatrolFreq(4, 6, true, "每4小时≥1次"),
            "中重度失能", new PatrolFreq(2, 12, true, "每2小时≥1次"),
            "重度失能", new PatrolFreq(2, 12, true, "每2小时≥1次"));

    @Resource
    private OpsRuleConfigService opsRuleConfigService;

    /**
     * 解析指定等级的巡查频次。
     *
     * @param levelName CareGrade.name
     * @return 频次参数；配置整体缺失时返回代码默认；配置存在但该等级未配置时返回 null（调用方应拒绝生成并告警）
     */
    public PatrolFreq resolve(String levelName) {
        if (levelName == null || levelName.trim().isEmpty()) {
            return null;
        }
        String value = opsRuleConfigService.getValue(RULE_PATROL_FREQ);
        if (value == null || value.isBlank()) {
            return DEFAULT.get(levelName);
        }
        try {
            JSONObject obj = JSONUtil.parseObj(value);
            Object node = obj.get(levelName);
            if (node == null) {
                // 配置已存在却缺该等级：视为未配置，交由调用方拒绝（不得静默放行）
                return null;
            }
            if (node instanceof JSONObject) {
                JSONObject freq = (JSONObject) node;
                PatrolFreq def = DEFAULT.get(levelName);
                Integer intervalHours = freq.getInt("intervalHours");
                Integer minTimesPerDay = freq.getInt("minTimesPerDay");
                Boolean nightRequired = freq.getBool("nightRequired");
                String freqText = freq.getStr("freqText");
                return new PatrolFreq(
                        intervalHours != null ? intervalHours : (def != null ? def.getIntervalHours() : null),
                        minTimesPerDay != null ? minTimesPerDay : (def != null ? def.getMinTimesPerDay() : null),
                        nightRequired != null ? nightRequired : (def != null ? def.getNightRequired() : null),
                        freqText != null ? freqText : (def != null ? def.getFreqText() : null));
            }
            // 兼容旧版纯文案配置（如 "每日1次"）：排程参数取代码默认，文案用配置原文
            PatrolFreq def = DEFAULT.get(levelName);
            return new PatrolFreq(def != null ? def.getIntervalHours() : null,
                    def != null ? def.getMinTimesPerDay() : null,
                    def != null ? def.getNightRequired() : null,
                    node.toString());
        } catch (Exception e) {
            log.error("解析规则 {} 失败，回退代码默认值：value={}", RULE_PATROL_FREQ, value, e);
            return DEFAULT.get(levelName);
        }
    }

    /** 取频次文案（FR-3.30.03 台账展示用）；未配置返回 null。 */
    public String resolveFreqText(String levelName) {
        PatrolFreq freq = resolve(levelName);
        return freq != null ? freq.getFreqText() : null;
    }
}
