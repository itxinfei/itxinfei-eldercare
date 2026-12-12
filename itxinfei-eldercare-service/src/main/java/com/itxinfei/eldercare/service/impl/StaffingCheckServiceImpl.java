package com.itxinfei.eldercare.service.impl;

import cn.hutool.core.util.RandomUtil;
import cn.hutool.json.JSONUtil;
import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.dto.StaffingCheckDto;
import com.itxinfei.eldercare.entity.OpsRuleConfig;
import com.itxinfei.eldercare.entity.StaffingAlert;
import com.itxinfei.eldercare.enums.CareGrade;
import com.itxinfei.eldercare.exception.BaseException;
import com.itxinfei.eldercare.mapper.StaffingAlertMapper;
import com.itxinfei.eldercare.service.OpsRuleConfigService;
import com.itxinfei.eldercare.service.StaffingCheckService;
import com.itxinfei.eldercare.vo.StaffingCheckVo;
import com.itxinfei.eldercare.vo.StaffingThresholdVo;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jakarta.annotation.Resource;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 配备校验 ServiceImpl（14.5.119 / FR-3.30.05）。
 * <p>
 * 阈值读取自 rule_config_suggested（staffing.threshold.{code}），代码不写死任何比例数值；
 * 初始参考默认值待 Q-231 书面确认。系统只留痕预警，不替代排班决策。
 *
 * @author itxinfei-eldercare
 */
@Slf4j
@Service
public class StaffingCheckServiceImpl implements StaffingCheckService {

    private static final String RULE_PREFIX = "staffing.threshold.";
    private static final String STATUS_PENDING = "PENDING";

    @Resource
    private StaffingAlertMapper alertMapper;
    @Resource
    private OpsRuleConfigService opsRuleConfigService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public StaffingCheckVo check(StaffingCheckDto dto) {
        if (dto == null || isBlank(dto.getCareLevel())) {
            throw new BaseException("护理等级不能为空");
        }
        if (dto.getElderCount() == null || dto.getElderCount() < 0) {
            throw new BaseException("老人数必须为非负整数");
        }
        CareGrade grade = parseGrade(dto.getCareLevel());
        int elderCount = dto.getElderCount();
        int careCount = dto.getCareCount() == null ? 0 : dto.getCareCount();

        // 阈值来自配置；未配置/停用返回 -1，明确拒绝而不是静默放行（D-24 拍板口径）
        String ruleCode = RULE_PREFIX + grade.name();
        int maxPerCaregiver = opsRuleConfigService.getInt(ruleCode, "maxEldersPerCaregiver", -1);
        if (maxPerCaregiver <= 0) {
            throw new BaseException("等级[" + grade.getName() + "]未配置有效配备阈值，请先在运营配置中心维护 "
                    + ruleCode + "（比例待 Q-231 书面确认）");
        }

        int required = elderCount == 0 ? 0 : (elderCount + maxPerCaregiver - 1) / maxPerCaregiver;
        int gap = required - careCount;
        boolean pass = gap <= 0;

        StaffingCheckVo vo = new StaffingCheckVo();
        vo.setCareLevelCode(grade.name());
        vo.setCareLevelName(grade.getName());
        vo.setMaxEldersPerCaregiver(maxPerCaregiver);
        vo.setRatioDesc("1:" + maxPerCaregiver);
        vo.setElderCount(elderCount);
        vo.setCareCount(careCount);
        vo.setRequiredCareCount(required);
        vo.setGap(gap);
        vo.setPass(pass);

        if (!pass) {
            LocalDateTime now = LocalDateTime.now();
            LocalDate shiftDate = parseShiftDate(dto.getShiftDate());
            String shiftCode = trimToNull(dto.getShiftCode());
            // F10 幂等：同班次同等级已有未处理预警则不再重复生成（需求建议按 thresholdVersion，
            // 现表未存版本字段，以「阈值快照值相同」为前提；DB 唯一约束会误伤豁免后重新预警，故应用层判定）
            StaffingAlert pending = alertMapper.selectPendingAlert(dto.getShiftId(), shiftDate, shiftCode, grade.name());
            if (pending != null) {
                vo.setAlertId(pending.getId());
                vo.setMessage("同班次同等级已存在未处理预警 " + pending.getAlertNo() + "，本次校验不重复生成（F10 幂等）");
                return vo;
            }

            StaffingAlert alert = new StaffingAlert();
            alert.setAlertNo(generateAlertNo(now));
            alert.setShiftId(dto.getShiftId());
            alert.setShiftDate(shiftDate);
            alert.setShiftCode(shiftCode);
            alert.setShiftName(trimToNull(dto.getShiftName()));
            alert.setCareLevel(grade.name());
            alert.setElderCount(elderCount);
            alert.setCareCount(careCount);
            alert.setRequiredCareCount(required);
            alert.setGap(gap);
            alert.setMaxEldersPerCaregiver(maxPerCaregiver);
            alert.setStatus(STATUS_PENDING);
            alert.setRemark(trimToNull(dto.getRemark()));
            alert.setAlertTime(now);
            alertMapper.insert(alert);
            vo.setAlertId(alert.getId());
            vo.setMessage("缺口 " + gap + " 人：已生成配比预警 " + alert.getAlertNo()
                    + "（未豁免前持续提示；系统仅留痕，不替代排班决策）");
        } else {
            vo.setMessage("人员充足，校验通过（阈值 1:" + maxPerCaregiver + "，待 Q-231 确认）");
        }
        return vo;
    }

    @Override
    public List<StaffingThresholdVo> listThresholds() {
        Map<String, OpsRuleConfig> ruleMap = opsRuleConfigService.selectList(null).stream()
                .filter(r -> r.getRuleCode() != null && r.getRuleCode().startsWith(RULE_PREFIX))
                .collect(Collectors.toMap(OpsRuleConfig::getRuleCode, Function.identity(),
                        (a, b) -> (a.getVersion() != null && b.getVersion() != null && a.getVersion() >= b.getVersion()) ? a : b));

        List<StaffingThresholdVo> list = new ArrayList<>();
        for (CareGrade grade : CareGrade.values()) {
            String ruleCode = RULE_PREFIX + grade.name();
            StaffingThresholdVo vo = new StaffingThresholdVo();
            vo.setRuleCode(ruleCode);
            vo.setCareLevelCode(grade.name());
            vo.setCareLevelName(grade.getName());
            OpsRuleConfig rule = ruleMap.get(ruleCode);
            if (rule == null) {
                vo.setEnabled(Boolean.FALSE);
                vo.setRemark("未配置（待维护 " + ruleCode + "）");
            } else {
                vo.setRemark(rule.getRemark());
                if ("0".equals(rule.getStatus())) {
                    vo.setEnabled(Boolean.TRUE);
                    try {
                        vo.setMaxEldersPerCaregiver(
                                JSONUtil.parseObj(rule.getRuleValue()).getInt("maxEldersPerCaregiver"));
                        vo.setRatioDesc(JSONUtil.parseObj(rule.getRuleValue()).getStr("ratioDesc"));
                    } catch (Exception e) {
                        log.warn("解析配备阈值失败：{}", ruleCode, e);
                    }
                } else {
                    vo.setEnabled(Boolean.FALSE);
                }
            }
            list.add(vo);
        }
        return list;
    }

    @Override
    public PageResponse<StaffingAlert> alertPage(StaffingAlert query, Integer pageNum, Integer pageSize) {
        PageHelper.startPage(pageNum, pageSize);
        Page<StaffingAlert> page = alertMapper.selectPage(query);
        return PageResponse.of(page, StaffingAlert.class);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void exempt(Long id, String reason) {
        if (isBlank(reason)) {
            throw new BaseException("豁免原因不能为空（须填写业务负责人与原因，F09）");
        }
        StaffingAlert alert = alertMapper.selectById(id);
        if (alert == null) {
            throw new BaseException("预警记录不存在");
        }
        if (!STATUS_PENDING.equals(alert.getStatus())) {
            throw new BaseException("该预警已豁免，请勿重复操作");
        }
        alertMapper.exempt(id, reason.trim());
    }

    /**
     * 等级归一化：优先 code（ABLE/...），其次 nursing_level.name（能力完好/...）
     */
    private CareGrade parseGrade(String raw) {
        String value = raw.trim();
        try {
            return CareGrade.valueOf(value.toUpperCase());
        } catch (IllegalArgumentException ignored) {
            // 继续按名称解析
        }
        CareGrade byName = CareGrade.ofName(value);
        if (byName == null) {
            throw new BaseException("未知护理等级：" + raw + "（支持 ABLE/MILD/MODERATE/MODERATE_SEVERE/SEVERE 或对应等级名）");
        }
        return byName;
    }

    private LocalDate parseShiftDate(String raw) {
        if (isBlank(raw)) {
            return null;
        }
        try {
            return LocalDate.parse(raw.trim());
        } catch (DateTimeParseException e) {
            throw new BaseException("班次日期格式应为 yyyy-MM-dd");
        }
    }

    private String generateAlertNo(LocalDateTime now) {
        return "ST" + now.format(DateTimeFormatter.ofPattern("yyyyMMddHHmmssSSS")) + RandomUtil.randomNumbers(2);
    }

    private String trimToNull(String s) {
        if (isBlank(s)) {
            return null;
        }
        return s.trim();
    }

    private boolean isBlank(String s) {
        return s == null || s.trim().isEmpty();
    }
}
