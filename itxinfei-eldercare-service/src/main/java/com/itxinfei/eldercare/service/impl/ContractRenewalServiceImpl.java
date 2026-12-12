package com.itxinfei.eldercare.service.impl;

import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.entity.Contract;
import com.itxinfei.eldercare.entity.ContractRenewal;
import com.itxinfei.eldercare.entity.ContractTemplate;
import com.itxinfei.eldercare.entity.DictData;
import com.itxinfei.eldercare.exception.BaseException;
import com.itxinfei.eldercare.mapper.ContractRenewalMapper;
import com.itxinfei.eldercare.mapper.ContractTemplateMapper;
import com.itxinfei.eldercare.service.ContractRenewalService;
import com.itxinfei.eldercare.service.DictConfigService;
import com.itxinfei.eldercare.utils.UserThreadLocal;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jakarta.annotation.Resource;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 合同续签服务实现（FR-3.20.02 / 14.5.95）
 *
 * 口径拍板：不动现有 contract 表结构，续签仅生成续签单 + 文本快照（不自动新建/续期合同）。
 * 触发：定时任务扫描 + 「立即扫描」接口手动触发；advanceDays 默认 30、后台字典可改。
 * 建议值待业务确认（Q-184/Q-185/Q-186）：状态机、续签日期推算、幂等策略。
 *
 * @author itxinfei-eldercare
 */
@Slf4j
@Service
public class ContractRenewalServiceImpl implements ContractRenewalService {

    /** 字典类型键：合同续签配置（remark=配置键，dict_value=配置值） */
    private static final String DICT_TYPE = "contract_renewal_config";
    /** 配置键：提前天数 */
    private static final String KEY_ADVANCE_DAYS = "advance_days";
    /** 配置键：触发条件（当前仅支持 EXPIRE_DATE） */
    private static final String KEY_TRIGGER_CONDITION = "trigger_condition";

    /** 默认提前天数（字典缺失时的兜底） */
    private static final int DEFAULT_ADVANCE_DAYS = 30;
    /** 默认触发条件 */
    private static final String DEFAULT_TRIGGER_CONDITION = "EXPIRE_DATE";

    /** 续签单状态：待确认 */
    private static final int STATUS_PENDING = 0;
    /** 续签单状态：已确认 */
    private static final int STATUS_CONFIRMED = 1;
    /** 续签单状态：已关闭 */
    private static final int STATUS_CLOSED = 2;

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final Pattern VAR_PATTERN = Pattern.compile("\\$\\{([a-zA-Z0-9_]+)}");

    @Resource
    private ContractRenewalMapper renewalMapper;

    @Resource
    private ContractTemplateMapper templateMapper;

    @Resource
    private DictConfigService dictConfigService;

    @Override
    public PageResponse<ContractRenewal> page(ContractRenewal query, Integer pageNum, Integer pageSize) {
        PageHelper.startPage(pageNum, pageSize);
        Page<ContractRenewal> page = renewalMapper.selectPage(query);
        return PageResponse.of(page, ContractRenewal.class);
    }

    @Override
    public PageResponse<ContractRenewal> pending(ContractRenewal query, Integer pageNum, Integer pageSize) {
        PageHelper.startPage(pageNum, pageSize);
        Page<ContractRenewal> page = renewalMapper.selectPending(query);
        return PageResponse.of(page, ContractRenewal.class);
    }

    @Override
    public ContractRenewal getById(Long id) {
        ContractRenewal entity = renewalMapper.selectById(id);
        if (entity == null) {
            throw new BaseException("续签单不存在");
        }
        return entity;
    }

    @Override
    public Map<String, Object> scan() {
        Map<String, String> config = loadConfig();
        int advanceDays = parseIntSafe(config.get(KEY_ADVANCE_DAYS), DEFAULT_ADVANCE_DAYS);
        String triggerCondition = blankToDefault(config.get(KEY_TRIGGER_CONDITION), DEFAULT_TRIGGER_CONDITION);
        if (!DEFAULT_TRIGGER_CONDITION.equals(triggerCondition)) {
            log.warn("触发条件配置为 {}，当前仅支持 {}，按到期日扫描", triggerCondition, DEFAULT_TRIGGER_CONDITION);
        }

        LocalDate today = LocalDate.now();
        LocalDate deadline = today.plusDays(advanceDays);
        List<Contract> contracts = renewalMapper.selectRenewableContracts(deadline, today);

        int generated = 0;
        int skippedPending = 0;
        List<ContractTemplate> templates = templateMapper.selectEnabledList();
        if (templates.isEmpty()) {
            log.warn("合同续签扫描跳过：没有启用状态的合同模板，候选合同 {} 份", contracts.size());
            Map<String, Object> result = new HashMap<>();
            result.put("scanned", contracts.size());
            result.put("generated", 0);
            result.put("skippedPending", 0);
            result.put("noTemplate", contracts.size());
            result.put("advanceDays", advanceDays);
            return result;
        }
        ContractTemplate template = templates.get(0);

        for (Contract contract : contracts) {
            // 幂等：已有未处理（待确认）续签单的合同跳过
            if (renewalMapper.countPendingByContractId(contract.getId()) > 0) {
                skippedPending++;
                continue;
            }
            try {
                renewalMapper.insert(buildRenewal(contract, template, advanceDays, triggerCondition, today));
                generated++;
            } catch (Exception e) {
                log.error("合同续签单生成失败，contractId={}", contract.getId(), e);
            }
        }

        Map<String, Object> result = new HashMap<>();
        result.put("scanned", contracts.size());
        result.put("generated", generated);
        result.put("skippedPending", skippedPending);
        result.put("noTemplate", 0);
        result.put("advanceDays", advanceDays);
        log.info("合同续签扫描完成：候选 {}，生成 {}，跳过（已有待确认单）{}", contracts.size(), generated, skippedPending);
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void confirm(Long id, boolean pass, String remark) {
        if (!pass && isBlank(remark)) {
            throw new BaseException("关闭续签单必须填写原因");
        }
        ContractRenewal entity = getById(id);
        if (entity.getStatus() == null || entity.getStatus() != STATUS_PENDING) {
            throw new BaseException("只有待确认状态的续签单可以操作");
        }
        int target = pass ? STATUS_CONFIRMED : STATUS_CLOSED;
        Long userId = UserThreadLocal.getMgtUserId();
        int rows = renewalMapper.updateStatus(id, target, remark, userId);
        if (rows == 0) {
            throw new BaseException("续签单状态已变化，请刷新后重试");
        }
        // 口径拍板 no_change：不自动新建/续期 contract，仅登记续签确认结果
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long[] ids) {
        if (ids == null || ids.length == 0) {
            throw new BaseException("请选择要删除的续签单");
        }
        for (Long id : ids) {
            ContractRenewal entity = renewalMapper.selectById(id);
            if (entity != null && entity.getStatus() != null && entity.getStatus() == STATUS_CONFIRMED) {
                throw new BaseException("已确认的续签单不能删除，请先关闭");
            }
        }
        renewalMapper.deleteByIds(ids);
    }

    // ==================== 内部方法 ====================

    /**
     * 读取字典配置：remark=配置键，dict_value=配置值
     */
    private Map<String, String> loadConfig() {
        Map<String, String> config = new HashMap<>();
        List<DictData> list = dictConfigService.dataListByType(DICT_TYPE);
        if (list == null) {
            return config;
        }
        for (DictData data : list) {
            if (!isBlank(data.getRemark())) {
                config.put(data.getRemark().trim(), data.getDictValue());
            }
        }
        return config;
    }

    /**
     * 构造续签单：续签开始日期 = 原合同 end_time 次日；结束日期 = 开始日期 + 1 年 - 1 天（建议占位，待确认）
     */
    private ContractRenewal buildRenewal(Contract contract, ContractTemplate template,
                                         int advanceDays, String triggerCondition, LocalDate today) {
        LocalDate endDate = contract.getEndTime() == null ? null : contract.getEndTime().toLocalDate();
        LocalDate renewStart = endDate == null ? null : endDate.plusDays(1);
        LocalDate renewEnd = renewStart == null ? null : renewStart.plusYears(1).minusDays(1);

        ContractRenewal entity = new ContractRenewal();
        entity.setContractId(contract.getId());
        entity.setTemplateId(template.getId());
        entity.setRenewStartDate(renewStart);
        entity.setRenewEndDate(renewEnd);
        entity.setAdvanceDays(advanceDays);
        entity.setTriggerCondition(triggerCondition);
        entity.setRenewContentText(renderContent(template.getContentText(), contract, renewStart, renewEnd, today));
        entity.setStatus(STATUS_PENDING);
        entity.setDelFlag("0");
        Long userId = UserThreadLocal.getMgtUserId();
        entity.setCreateBy(userId);
        entity.setUpdateBy(userId);
        entity.setRemark("扫描生成：到期日 " + (endDate == null ? "未知" : endDate.format(DATE_FORMATTER))
                + "，提前 " + advanceDays + " 天");
        return entity;
    }

    /**
     * 变量替换：${elderName} ${memberName} ${contractNo} ${startTime} ${endTime}
     * ${renewStartDate} ${renewEndDate}；未提供值的变量保留原样并告警
     */
    private String renderContent(String contentText, Contract contract,
                                 LocalDate renewStart, LocalDate renewEnd, LocalDate today) {
        if (isBlank(contentText)) {
            return null;
        }
        Map<String, String> vars = new HashMap<>();
        vars.put("elderName", blankToEmpty(contract.getElderName()));
        vars.put("memberName", blankToEmpty(contract.getMemberName()));
        vars.put("contractNo", blankToEmpty(contract.getContractNo()));
        vars.put("startTime", contract.getStartTime() == null ? "" : contract.getStartTime().format(DATE_FORMATTER));
        vars.put("endTime", contract.getEndTime() == null ? "" : contract.getEndTime().format(DATE_FORMATTER));
        vars.put("renewStartDate", renewStart == null ? "" : renewStart.format(DATE_FORMATTER));
        vars.put("renewEndDate", renewEnd == null ? "" : renewEnd.format(DATE_FORMATTER));

        Matcher matcher = VAR_PATTERN.matcher(contentText);
        StringBuffer sb = new StringBuffer();
        while (matcher.find()) {
            String key = matcher.group(1);
            String value = vars.get(key);
            if (value == null) {
                log.warn("续签文本变量 ${{{}}} 无对应取值，保留原样", key);
                matcher.appendReplacement(sb, Matcher.quoteReplacement(matcher.group(0)));
            } else {
                matcher.appendReplacement(sb, Matcher.quoteReplacement(value));
            }
        }
        matcher.appendTail(sb);
        return sb.toString();
    }

    private int parseIntSafe(String text, int defaultValue) {
        if (isBlank(text)) {
            return defaultValue;
        }
        try {
            return Integer.parseInt(text.trim());
        } catch (NumberFormatException e) {
            log.warn("配置 {} 无法解析为整数，使用默认值 {}", text, defaultValue);
            return defaultValue;
        }
    }

    private String blankToDefault(String text, String defaultValue) {
        return isBlank(text) ? defaultValue : text.trim();
    }

    private String blankToEmpty(String text) {
        return text == null ? "" : text;
    }

    private boolean isBlank(String text) {
        return text == null || text.trim().isEmpty();
    }
}
