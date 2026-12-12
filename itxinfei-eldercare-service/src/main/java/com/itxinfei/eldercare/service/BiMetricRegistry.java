package com.itxinfei.eldercare.service;

import com.itxinfei.eldercare.mapper.BiStatMapper;
import com.itxinfei.eldercare.vo.BiMetricVo;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import jakarta.annotation.Resource;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * BI 指标域注册表（14.5 FR-3.26.01）。
 * <p>
 * 只开放预定义只读指标域（床位占用/老人在册/本月入住/本月事故/待办任务/已完成评估），
 * 不支持任意 SQL；可用域白名单来自规则中心 bi.metric.whitelist（后台可改），
 * 未配置时按内置六域兜底。所有统计口径在代码与规则备注中标注「待业务确认」。
 *
 * @author itxinfei-eldercare
 */
@Slf4j
@Component
public class BiMetricRegistry {

    /** 指标域白名单规则键 */
    public static final String RULE_METRIC_WHITELIST = "bi.metric.whitelist";

    /**
     * 查询数据范围：unlimited=true 表示不限（超管）；否则按可见用户 id 集合过滤归属人列。
     *
     * @param unlimited 是否不限范围
     * @param userIds   可见用户 id 集合（非空）
     */
    public record BiQueryScope(boolean unlimited, List<Long> userIds) {

        /** 无可见数据（非超管且集合为空），调用方应直接返回空结果 */
        public boolean emptyResult() {
            return !unlimited && (userIds == null || userIds.isEmpty());
        }
    }

    /**
     * 指标域提供者。
     */
    public interface BiMetricProvider {

        /** 域编码 */
        String code();

        /** 域名称 */
        String name();

        /** 识别关键词 */
        String[] keywords();

        /** 示例问法 */
        String example();

        /** 聚合数据 */
        Map<String, Object> fetch(BiQueryScope scope);
    }

    @Resource
    private OpsRuleConfigService opsRuleConfigService;

    @Resource
    private BiStatMapper biStatMapper;

    /** 内置六域（顺序即展示顺序） */
    private final List<BiMetricProvider> providers = Arrays.asList(
            new OccupancyMetric(),
            new ElderCountMetric(),
            new CheckInMonthMetric(),
            new IncidentMonthMetric(),
            new TaskPendingMetric(),
            new AssessmentDoneMetric());

    /**
     * 白名单内的指标域列表。
     *
     * @return 指标域 VO 列表
     */
    public List<BiMetricVo> listMetrics() {
        List<String> whitelist = whitelist();
        List<BiMetricVo> list = new ArrayList<>();
        for (BiMetricProvider provider : providers) {
            if (!whitelist.contains(provider.code())) {
                continue;
            }
            BiMetricVo vo = new BiMetricVo();
            vo.setCode(provider.code());
            vo.setName(provider.name());
            vo.setKeywords(String.join(",", provider.keywords()));
            vo.setExample(provider.example());
            list.add(vo);
        }
        return list;
    }

    /**
     * 按提问路由指标域：关键词命中即返回；未命中返回 null。
     *
     * @param question 用户问题
     * @return 命中的指标域；未命中 null
     */
    public BiMetricProvider route(String question) {
        if (question == null || question.trim().isEmpty()) {
            return null;
        }
        List<String> whitelist = whitelist();
        BiMetricProvider hit = null;
        int hitLength = -1;
        for (BiMetricProvider provider : providers) {
            if (!whitelist.contains(provider.code())) {
                continue;
            }
            for (String keyword : provider.keywords()) {
                if (keyword == null || keyword.isBlank() || !question.contains(keyword)) {
                    continue;
                }
                // 最长关键词优先：避免「本月新入住多少老人」被宽泛的「老人」提前命中
                if (keyword.length() > hitLength) {
                    hitLength = keyword.length();
                    hit = provider;
                }
            }
        }
        return hit;
    }

    /**
     * 读取指标域白名单；未配置 / 解析失败时按内置六域兜底（配置优先 + 默认兜底）。
     *
     * @return 白名单编码集合
     */
    private List<String> whitelist() {
        List<String> codes = new ArrayList<>();
        try {
            String value = opsRuleConfigService.getValue(RULE_METRIC_WHITELIST);
            if (value != null && !value.trim().isEmpty()) {
                // 规则值形如 "OCCUPANCY,ELDER_COUNT"，也兼容 JSON 数组
                String raw = value.trim();
                if (raw.startsWith("[")) {
                    raw = raw.replace("[", "").replace("]", "").replace("\"", "").replace("'", "");
                }
                for (String item : raw.split(",")) {
                    String code = item.trim();
                    if (!code.isEmpty()) {
                        codes.add(code.toUpperCase());
                    }
                }
            }
        } catch (Exception e) {
            log.warn("读取指标域白名单失败，按内置六域兜底, rule={}", RULE_METRIC_WHITELIST, e);
        }
        if (codes.isEmpty()) {
            providers.forEach(p -> codes.add(p.code()));
        }
        return codes;
    }

    /* ==================== 六个预定义指标域 ==================== */

    /**
     * 床位占用域：总数/已占/空闲/占用率。
     * 口径：bed_status=1 视为已占用，0 视为空闲；建议值待 Q-207 确认。
     */
    private class OccupancyMetric implements BiMetricProvider {
        @Override
        public String code() {
            return "OCCUPANCY";
        }

        @Override
        public String name() {
            return "床位占用";
        }

        @Override
        public String[] keywords() {
            return new String[]{"床位", "占用", "入住率", "空床", "房间"};
        }

        @Override
        public String example() {
            return "现在床位占用情况怎么样？";
        }

        @Override
        public Map<String, Object> fetch(BiQueryScope scope) {
            Map<String, Object> data = safeStat(() -> biStatMapper.statOccupancy(scope.userIds(), scope.unlimited()));
            long total = longVal(data, "total");
            long occupied = longVal(data, "occupied");
            long freeCnt = longVal(data, "freeCnt");
            BigDecimal rate = total <= 0 ? BigDecimal.ZERO
                    : BigDecimal.valueOf(occupied).multiply(BigDecimal.valueOf(100))
                    .divide(BigDecimal.valueOf(total), 1, RoundingMode.HALF_UP);
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("total", total);
            result.put("occupied", occupied);
            result.put("free", freeCnt);
            result.put("occupancyRate", rate);
            result.put("unit", "张");
            return result;
        }
    }

    /**
     * 老人在册域：总数/在住数。
     * 口径：elder.status='1' 视为在住；建议值待 Q-207 确认。
     */
    private class ElderCountMetric implements BiMetricProvider {
        @Override
        public String code() {
            return "ELDER_COUNT";
        }

        @Override
        public String name() {
            return "老人在册";
        }

        @Override
        public String[] keywords() {
            return new String[]{"老人", "长者", "人数", "在住"};
        }

        @Override
        public String example() {
            return "目前院里有多少位老人？";
        }

        @Override
        public Map<String, Object> fetch(BiQueryScope scope) {
            Map<String, Object> data = safeStat(() -> biStatMapper.statElderCount(scope.userIds(), scope.unlimited()));
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("total", longVal(data, "total"));
            result.put("active", longVal(data, "active"));
            result.put("unit", "人");
            return result;
        }
    }

    /**
     * 本月入住域：当月新入住数（按 check_in_time 落在自然月内）。
     * 口径：待 Q-207 确认（不含退住，仅按入住登记时间统计）。
     */
    private class CheckInMonthMetric implements BiMetricProvider {
        @Override
        public String code() {
            return "CHECKIN_MONTH";
        }

        @Override
        public String name() {
            return "本月入住";
        }

        @Override
        public String[] keywords() {
            return new String[]{"入住", "新入住", "接收"};
        }

        @Override
        public String example() {
            return "这个月新入住了多少位老人？";
        }

        @Override
        public Map<String, Object> fetch(BiQueryScope scope) {
            LocalDate now = LocalDate.now();
            String start = now.withDayOfMonth(1).toString();
            String end = now.plusMonths(1).withDayOfMonth(1).toString();
            Map<String, Object> data = safeStat(() -> biStatMapper.statCheckInMonth(
                    scope.userIds(), scope.unlimited(), start, end));
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("month", now.toString().substring(0, 7));
            result.put("count", longVal(data, "cnt"));
            result.put("unit", "人");
            return result;
        }
    }

    /**
     * 本月事故域：当月新增事故数（按 occur_time 落在自然月内）。
     * 口径：待 Q-207 确认。
     */
    private class IncidentMonthMetric implements BiMetricProvider {
        @Override
        public String code() {
            return "INCIDENT_MONTH";
        }

        @Override
        public String name() {
            return "本月事故";
        }

        @Override
        public String[] keywords() {
            return new String[]{"事故", "意外", "安全事件", "跌倒"};
        }

        @Override
        public String example() {
            return "本月发生了多少起事故？";
        }

        @Override
        public Map<String, Object> fetch(BiQueryScope scope) {
            LocalDate now = LocalDate.now();
            String start = now.withDayOfMonth(1).toString();
            String end = now.plusMonths(1).withDayOfMonth(1).toString();
            Map<String, Object> data = safeStat(() -> biStatMapper.statIncidentMonth(
                    scope.userIds(), scope.unlimited(), start, end));
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("month", now.toString().substring(0, 7));
            result.put("count", longVal(data, "cnt"));
            result.put("unit", "起");
            return result;
        }
    }

    /**
     * 待办任务域：未完成护理任务数。
     * 口径：mark 与 cancel_reason 均为空视为未完成（待执行标记缺失）；建议值待 Q-207 确认。
     */
    private class TaskPendingMetric implements BiMetricProvider {
        @Override
        public String code() {
            return "TASK_PENDING";
        }

        @Override
        public String name() {
            return "待办护理任务";
        }

        @Override
        public String[] keywords() {
            return new String[]{"任务", "护理任务", "待办", "未完成"};
        }

        @Override
        public String example() {
            return "还有多少护理任务没完成？";
        }

        @Override
        public Map<String, Object> fetch(BiQueryScope scope) {
            Map<String, Object> data = safeStat(() -> biStatMapper.statTaskPending(
                    scope.userIds(), scope.unlimited()));
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("count", longVal(data, "cnt"));
            result.put("unit", "项");
            return result;
        }
    }

    /**
     * 已完成评估域：近 N 天已完成健康评估数（N=30）。
     * 口径：assessment_date 落在近 30 天内且 status='1'；建议值待 Q-207 确认。
     */
    private class AssessmentDoneMetric implements BiMetricProvider {
        @Override
        public String code() {
            return "ASSESSMENT_DONE";
        }

        @Override
        public String name() {
            return "已完成评估";
        }

        @Override
        public String[] keywords() {
            return new String[]{"评估", "测评", "量表", "健康评估"};
        }

        @Override
        public String example() {
            return "最近完成了多少份健康评估？";
        }

        @Override
        public Map<String, Object> fetch(BiQueryScope scope) {
            LocalDate start = LocalDate.now().minusDays(30);
            Map<String, Object> data = safeStat(() -> biStatMapper.statAssessmentDone(
                    scope.userIds(), scope.unlimited(), start.toString()));
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("days", 30);
            result.put("count", longVal(data, "cnt"));
            result.put("unit", "份");
            return result;
        }
    }

    /* ==================== 工具方法 ==================== */

    private Map<String, Object> safeStat(java.util.concurrent.Callable<Map<String, Object>> callable) {
        try {
            Map<String, Object> data = callable.call();
            return data == null ? new LinkedHashMap<>() : data;
        } catch (Exception e) {
            log.warn("BI 指标统计失败", e);
            return new LinkedHashMap<>();
        }
    }

    private long longVal(Map<String, Object> data, String key) {
        Object value = data.get(key);
        if (value instanceof Number number) {
            return number.longValue();
        }
        return 0L;
    }
}
