package com.itxinfei.eldercare.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.util.StrUtil;
import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.dto.PatrolGenerateDto;
import com.itxinfei.eldercare.dto.PatrolOverdueHandleDto;
import com.itxinfei.eldercare.dto.PatrolRecordSaveDto;
import com.itxinfei.eldercare.entity.ElderAssessment;
import com.itxinfei.eldercare.entity.PatrolOverdue;
import com.itxinfei.eldercare.entity.PatrolPlan;
import com.itxinfei.eldercare.entity.PatrolRecord;
import com.itxinfei.eldercare.enums.CareGrade;
import com.itxinfei.eldercare.exception.BaseException;
import com.itxinfei.eldercare.mapper.ElderAssessmentMapper;
import com.itxinfei.eldercare.mapper.PatrolOverdueMapper;
import com.itxinfei.eldercare.mapper.PatrolPlanMapper;
import com.itxinfei.eldercare.mapper.PatrolRecordMapper;
import com.itxinfei.eldercare.service.OpsRuleConfigService;
import com.itxinfei.eldercare.service.PatrolFreqConfig;
import com.itxinfei.eldercare.service.PatrolFreqConfig.PatrolFreq;
import com.itxinfei.eldercare.service.PatrolService;
import com.itxinfei.eldercare.vo.PatrolGenerateResultVo;
import com.itxinfei.eldercare.vo.PatrolOverdueVo;
import com.itxinfei.eldercare.vo.PatrolPlanVo;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jakarta.annotation.Resource;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 分级巡查服务实现（14.5.123 / FR-3.30.06）。
 * <p>
 * 排程口径：白班 08:00 起、夜班 20:00 起，各 12 小时窗口，按 {@code intervalHours} 等步长切分；
 * 次数与每日最少次数不一致时以 intervalHours 为准并告警（配置可后台改，见 FR-3.21）。
 * 频次默认值来源：GB 48013 公开转载全文 7.1.3（v1.1-56 已核，官方原件待复核），建议值待 Q-233/Q-240。
 *
 * @author itxinfei-eldercare
 */
@Slf4j
@Service
public class PatrolServiceImpl implements PatrolService {

    /** 白班窗口起点 */
    private static final int DAY_START_HOUR = 8;
    /** 夜班窗口起点 */
    private static final int NIGHT_START_HOUR = 20;
    /** 单班次时长（小时） */
    private static final int SHIFT_WINDOW_HOURS = 12;

    /** 证据附件留存期规则键（FR-3.21 配置化） */
    private static final String RULE_RETENTION_YEARS = "patrol.retentionYears";
    /** 留存期默认值（年），建议值待业务确认（Q-240） */
    private static final int DEFAULT_RETENTION_YEARS = 3;

    /** 无排班时的责任人口径 */
    private static final String DEFAULT_OWNER = "护理管理员";

    @Resource
    private PatrolPlanMapper planMapper;
    @Resource
    private PatrolRecordMapper recordMapper;
    @Resource
    private PatrolOverdueMapper overdueMapper;
    @Resource
    private ElderAssessmentMapper assessmentMapper;
    @Resource
    private OpsRuleConfigService opsRuleConfigService;
    @Resource
    private PatrolFreqConfig patrolFreqConfig;

    @Override
    public PageResponse<PatrolPlanVo> planPage(PatrolPlan query, Integer pageNum, Integer pageSize) {
        PageHelper.startPage(pageNum, pageSize);
        Page<PatrolPlan> page = planMapper.selectPage(query);
        return PageResponse.of(page, PatrolPlanVo.class);
    }

    @Override
    public PatrolPlanVo planDetail(Long id) {
        PatrolPlan entity = requirePlan(id);
        PatrolPlanVo vo = new PatrolPlanVo();
        org.springframework.beans.BeanUtils.copyProperties(entity, vo);
        vo.setRecords(recordMapper.selectByPlanId(id));
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PatrolGenerateResultVo generate(PatrolGenerateDto dto, Long operatorId, String operatorName) {
        if (dto == null || dto.getShiftDate() == null) {
            throw new BaseException("请选择班次日期");
        }
        LocalDate shiftDate = dto.getShiftDate();
        List<String> shifts = resolveShifts(dto.getShiftCode());

        List<PatrolPlan> elders = planMapper.selectActiveElders();
        if (elders.isEmpty()) {
            throw new BaseException("当前没有在住老人，未生成计划");
        }

        PatrolGenerateResultVo result = new PatrolGenerateResultVo();
        Set<String> warnedShifts = new HashSet<>();

        // 责任护理员按班次取一次（当天该班次第一条已发布排班；无则护理管理员）
        Map<String, Map<String, Object>> dutyMap = new HashMap<>();
        for (String sc : shifts) {
            dutyMap.put(sc, planMapper.selectDuty(shiftDate, sc));
        }

        for (PatrolPlan elder : elders) {
            String levelName = resolveLevel(assessmentMapper.latestConfirmed(elder.getElderId()));
            if (StrUtil.isBlank(levelName)) {
                result.setSkipped(result.getSkipped() + 1);
                result.getWarnings().add("老人[" + elder.getElderName() + "]无已确认评估等级，已跳过");
                continue;
            }
            PatrolFreq freq = patrolFreqConfig.resolve(levelName);
            if (freq == null || freq.getIntervalHours() == null || freq.getIntervalHours() <= 0) {
                throw new BaseException("等级[" + levelName + "]未配置巡查频次，请先在运营配置中心维护规则 "
                        + PatrolFreqConfig.RULE_PATROL_FREQ);
            }

            for (String sc : shifts) {
                Map<String, Object> duty = dutyMap.get(sc);
                if (duty == null && warnedShifts.add(sc)) {
                    result.getWarnings().add("班次日期[" + shiftDate + "] " + sc
                            + " 无已发布排班，责任人按" + DEFAULT_OWNER + "处理");
                }
                Long shiftId = duty == null ? null : toLong(duty.get("shift_id"));
                // 与告警口径一致：无排班或员工姓名为空时，责任人快照记为默认责任人，避免前端显示为空
                String staffName = StrUtil.blankToDefault(
                        duty == null ? null : str(duty.get("staff_name")), DEFAULT_OWNER);

                for (LocalDateTime patrolTime : buildPatrolTimes(shiftDate, sc, freq.getIntervalHours())) {
                    PatrolPlan plan = new PatrolPlan();
                    plan.setElderId(elder.getElderId());
                    plan.setElderName(elder.getElderName());
                    plan.setBedNumber(elder.getBedNumber());
                    plan.setShiftDate(shiftDate);
                    plan.setShiftCode(sc);
                    plan.setShiftId(shiftId);
                    plan.setDutyStaffName(staffName);
                    plan.setLevelName(levelName);
                    plan.setPatrolTime(patrolTime);
                    plan.setIntervalHours(freq.getIntervalHours());
                    plan.setNightRequired(Boolean.TRUE.equals(freq.getNightRequired()) ? "1" : "0");
                    plan.setStatus("0");
                    plan.setRemark("计划生成");
                    plan.setCreateBy(operatorId);
                    plan.setUpdateBy(operatorId);
                    // MySQL 驱动默认返回匹配行数而非变更行数，ON DUPLICATE KEY UPDATE id=id 命中时已存在也会返回 1，
                    // 因此回执统计不能只看 insert 返回值，先按唯一键判定新增/幂等跳过。
                    if (planMapper.countByUk(elder.getElderId(), shiftDate, patrolTime) > 0) {
                        result.setDuplicated(result.getDuplicated() + 1);
                        continue;
                    }
                    int rows = planMapper.insert(plan);
                    if (rows > 0) {
                        result.setGenerated(result.getGenerated() + 1);
                    } else {
                        result.setDuplicated(result.getDuplicated() + 1);
                    }
                }
            }
        }

        if (!shifts.contains("NIGHT")) {
            result.getWarnings().add("仅生成白班计划：夜间 20:00–06:00 无巡查覆盖，请确认排班或补生成夜班");
        }
        log.info("巡查计划生成完成：date={} shifts={} 新增={} 幂等跳过={} 无等级跳过={} 操作人={}",
                shiftDate, shifts, result.getGenerated(), result.getDuplicated(),
                result.getSkipped(), operatorName);
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long execute(PatrolRecordSaveDto dto, Long operatorId, String operatorName) {
        if (dto == null || dto.getPlanId() == null) {
            throw new BaseException("请选择要执行的巡查计划");
        }
        PatrolPlan plan = requirePlan(dto.getPlanId());
        String status = plan.getStatus();
        if (!"0".equals(status) && !"2".equals(status)) {
            throw new BaseException("当前状态不可执行（已执行或已处理）");
        }
        if (planMapper.markExecuted(plan.getId()) == 0) {
            throw new BaseException("计划状态已变化，请刷新后重试");
        }

        PatrolRecord record = new PatrolRecord();
        record.setPlanId(plan.getId());
        record.setElderId(plan.getElderId());
        record.setOperatorId(operatorId);
        record.setOperatorName(operatorName);
        record.setExecuteTime(LocalDateTime.now());
        record.setEvidence(dto.getEvidence());
        record.setRetentionYears(opsRuleConfigService.getInt(RULE_RETENTION_YEARS, "retentionYears",
                DEFAULT_RETENTION_YEARS));
        record.setRemark(dto.getRemark());
        record.setCreateBy(operatorId);
        record.setUpdateBy(operatorId);
        recordMapper.insert(record);

        // 逾期补执行：联动闭环逾期清单，避免悬挂
        if ("2".equals(status)) {
            overdueMapper.closeByPlanId(plan.getId(), "已补执行巡查，自动闭环", operatorId, operatorName);
        }
        log.info("巡查执行留痕：planId={} elder={} 操作人={}", plan.getId(), plan.getElderName(), operatorName);
        return record.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int scanOverdue(LocalDate shiftDate) {
        LocalDateTime now = LocalDateTime.now();
        List<PatrolPlan> pending = planMapper.selectPendingOverdue(shiftDate, now);
        int count = 0;
        for (PatrolPlan plan : pending) {
            if (planMapper.markOverdue(plan.getId()) == 0) {
                continue;
            }
            PatrolOverdue overdue = new PatrolOverdue();
            overdue.setPlanId(plan.getId());
            overdue.setElderId(plan.getElderId());
            overdue.setElderName(plan.getElderName());
            overdue.setBedNumber(plan.getBedNumber());
            overdue.setLevelName(plan.getLevelName());
            overdue.setPlanTime(plan.getPatrolTime());
            overdue.setOverdueTime(now);
            overdue.setOwnerName(StrUtil.isNotBlank(plan.getDutyStaffName())
                    ? plan.getDutyStaffName() : DEFAULT_OWNER);
            overdue.setStatus("0");
            overdueMapper.insertIgnore(overdue);
            count++;
        }
        return count;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void handleOverdue(Long id, PatrolOverdueHandleDto dto, Long operatorId, String operatorName) {
        PatrolOverdue overdue = overdueMapper.selectById(id);
        if (overdue == null) {
            throw new BaseException("逾期记录不存在");
        }
        if (!"0".equals(overdue.getStatus())) {
            throw new BaseException("该逾期已处理，无需重复操作");
        }
        if (overdueMapper.handle(id, dto != null ? dto.getHandleRemark() : null, operatorId, operatorName) == 0) {
            throw new BaseException("状态已变化，请刷新后重试");
        }
        // 计划 2逾期 → 3已处理；已非逾期态（如补执行过）时不强改
        planMapper.markHandled(overdue.getPlanId());
        log.info("逾期处理：overdueId={} 计划={} 操作人={}", id, overdue.getPlanId(), operatorName);
    }

    @Override
    public PageResponse<PatrolOverdueVo> overduePage(PatrolOverdue query, Integer pageNum, Integer pageSize) {
        PageHelper.startPage(pageNum, pageSize);
        Page<PatrolOverdue> page = overdueMapper.selectPage(query);
        return PageResponse.of(page, PatrolOverdueVo.class);
    }

    @Override
    public PatrolOverdueVo overdueDetail(Long id) {
        PatrolOverdue overdue = overdueMapper.selectById(id);
        if (overdue == null) {
            throw new BaseException("逾期记录不存在");
        }
        return BeanUtil.copyProperties(overdue, PatrolOverdueVo.class);
    }

    // ==================== 内部方法 ====================

    private PatrolPlan requirePlan(Long id) {
        PatrolPlan plan = planMapper.selectById(id);
        if (plan == null) {
            throw new BaseException("巡查计划不存在");
        }
        return plan;
    }

    private List<String> resolveShifts(String shiftCode) {
        if (StrUtil.isBlank(shiftCode)) {
            return List.of("DAY", "NIGHT");
        }
        String code = shiftCode.trim().toUpperCase();
        if (!"DAY".equals(code) && !"NIGHT".equals(code)) {
            throw new BaseException("班次只能是 DAY 或 NIGHT");
        }
        return List.of(code);
    }

    /**
     * 按班次窗口生成巡查时点：白班 08:00 起、夜班 20:00 起，步长 intervalHours。
     * 夜班最后一个时点会跨到次日（如 20:00 起 2h 步长 → 次日 06:00），符合 GB 48013 夜间口径。
     */
    private List<LocalDateTime> buildPatrolTimes(LocalDate shiftDate, String shiftCode, int intervalHours) {
        int startHour = "NIGHT".equals(shiftCode) ? NIGHT_START_HOUR : DAY_START_HOUR;
        int times = Math.max(1, (int) Math.ceil(SHIFT_WINDOW_HOURS * 1.0 / intervalHours));
        LocalDateTime base = shiftDate.atTime(startHour, 0);
        List<LocalDateTime> list = new ArrayList<>(times);
        for (int i = 0; i < times; i++) {
            list.add(base.plusHours((long) i * intervalHours));
        }
        return list;
    }

    /** 老人当前等级：优先最近一次已确认评估的 care_level，否则按总分反算。 */
    private String resolveLevel(ElderAssessment latest) {
        if (latest == null) {
            return null;
        }
        if (StrUtil.isNotBlank(latest.getCareLevel())) {
            return latest.getCareLevel();
        }
        return latest.getTotalScore() != null ? CareGrade.ofTotal(latest.getTotalScore()).getName() : null;
    }

    private Long toLong(Object value) {
        return value instanceof Number ? ((Number) value).longValue() : null;
    }

    private String str(Object value) {
        return value == null ? null : value.toString();
    }
}
