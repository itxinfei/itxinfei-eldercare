package com.itxinfei.eldercare.service.impl;

import cn.hutool.core.util.RandomUtil;
import cn.hutool.json.JSONUtil;
import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.dto.LeadFollowUpDto;
import com.itxinfei.eldercare.dto.LeadSaveDto;
import com.itxinfei.eldercare.dto.LeadStageDto;
import com.itxinfei.eldercare.dto.LeadTagsDto;
import com.itxinfei.eldercare.entity.ConsultationSuggested;
import com.itxinfei.eldercare.entity.LeadSuggested;
import com.itxinfei.eldercare.entity.LeadTagSuggested;
import com.itxinfei.eldercare.enums.LeadStage;
import com.itxinfei.eldercare.exception.BaseException;
import com.itxinfei.eldercare.mapper.ConsultationSuggestedMapper;
import com.itxinfei.eldercare.mapper.LeadSuggestedMapper;
import com.itxinfei.eldercare.mapper.LeadTagSuggestedMapper;
import com.itxinfei.eldercare.service.LeadService;
import com.itxinfei.eldercare.service.OpsRuleConfigService;
import com.itxinfei.eldercare.utils.MaskUtil;
import com.itxinfei.eldercare.utils.UserThreadLocal;
import com.itxinfei.eldercare.vo.LeadDetailVo;
import com.itxinfei.eldercare.vo.LeadFunnelVo;
import com.itxinfei.eldercare.vo.LeadItemVo;
import com.itxinfei.eldercare.vo.LeadOptionsVo;
import com.itxinfei.eldercare.vo.LeadSaveVo;
import com.itxinfei.eldercare.vo.LeadStageCountVo;
import com.itxinfei.eldercare.vo.LeadStageRateVo;
import com.itxinfei.eldercare.vo.UserVo;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jakarta.annotation.Resource;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 意向客户服务实现（14.5.96 / FR-3.23.01）。
 * <p>
 * 标签/渠道字典走 rule_config_suggested（marketing.lead.tagOptions /
 * marketing.lead.sourceOptions），可后台修改；页面允许自由录入新标签。
 * 手机号列表脱敏、详情明文、导出脱敏（口径建议值待 Q-188）。
 *
 * @author itxinfei-eldercare
 */
@Slf4j
@Service
public class LeadServiceImpl implements LeadService {

    /** 来源渠道字典规则键 */
    private static final String RULE_SOURCE_OPTIONS = "marketing.lead.sourceOptions";
    /** 标签字典规则键 */
    private static final String RULE_TAG_OPTIONS = "marketing.lead.tagOptions";

    private static final String RECORD_CONSULT = "CONSULT";
    private static final String RECORD_FOLLOW_UP = "FOLLOW_UP";

    /** 标签数量上限（防滥用，建议值待确认） */
    private static final int MAX_TAGS = 20;

    private static final List<String> DEFAULT_SOURCES = List.of("线上", "到访", "转介绍");
    private static final List<String> DEFAULT_TAGS = List.of("预算敏感", "失能", "临近决策");

    @Resource
    private LeadSuggestedMapper leadMapper;
    @Resource
    private ConsultationSuggestedMapper consultationMapper;
    @Resource
    private LeadTagSuggestedMapper tagMapper;
    @Resource
    private OpsRuleConfigService opsRuleConfigService;

    @Override
    public PageResponse<LeadItemVo> page(LeadSuggested query, Integer pageNum, Integer pageSize) {
        PageHelper.startPage(pageNum, pageSize);
        Page<LeadSuggested> page = leadMapper.selectPage(query);
        // 分页元数据来自 PageHelper，记录列表为手工组装（标签/阶段名/脱敏）
        PageResponse<LeadItemVo> response = PageResponse.of(page, LeadItemVo.class);
        response.setRecords(toItemVoList(page, true));
        return response;
    }

    @Override
    public LeadDetailVo detail(Long id) {
        LeadSuggested lead = leadMapper.selectById(id);
        if (lead == null) {
            throw new BaseException("线索不存在");
        }
        LeadDetailVo vo = new LeadDetailVo();
        LeadItemVo leadItem = toItemVo(lead, false);
        leadItem.setTags(tagMapper.selectTagsByLeadId(id));
        vo.setLead(leadItem);
        vo.setConsultations(consultationMapper.selectByLeadId(id));
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public LeadSaveVo save(LeadSaveDto dto) {
        if (isBlank(dto.getLeadName())) {
            throw new BaseException("客户姓名不能为空");
        }
        if (isBlank(dto.getPhone())) {
            throw new BaseException("联系电话不能为空");
        }
        String phone = dto.getPhone().trim();

        // 同手机号未关闭线索：不阻断登记，仅提示疑似重复（是否允许重复待业务确认）
        LeadSaveVo result = new LeadSaveVo();
        LeadSuggested existed = leadMapper.selectActiveByPhone(phone, null);
        if (existed != null) {
            result.setDuplicate(Boolean.TRUE);
            result.setMessage("该手机号已存在未关闭线索（" + existed.getLeadNo() + " " + existed.getLeadName() + "），请确认是否重复登记");
        }

        LocalDateTime now = LocalDateTime.now();
        UserVo user = currentUser();

        LeadSuggested entity = new LeadSuggested();
        entity.setLeadNo(generateLeadNo(now));
        entity.setLeadName(dto.getLeadName().trim());
        entity.setPhone(phone);
        entity.setSource(trimToNull(dto.getSource()));
        entity.setStage(LeadStage.NEW.getCode());
        entity.setOwnerId(user == null ? null : user.getId());
        entity.setOwnerName(user == null ? null : displayName(user));
        entity.setRemark(trimToNull(dto.getRemark()));
        entity.setCreateBy(user == null ? null : user.getId());
        entity.setUpdateBy(user == null ? null : user.getId());
        leadMapper.insert(entity);

        // 首条咨询记录
        ConsultationSuggested consult = new ConsultationSuggested();
        consult.setLeadId(entity.getId());
        consult.setRecordType(RECORD_CONSULT);
        consult.setChannel(trimToNull(dto.getSource()));
        consult.setContent(isBlank(dto.getContent()) ? "登记咨询" : dto.getContent().trim());
        consult.setCreateBy(user == null ? null : user.getId());
        consultationMapper.insert(consult);

        saveTags(entity.getId(), dto.getTags(), user == null ? null : user.getId());

        result.setId(entity.getId());
        result.setLeadNo(entity.getLeadNo());
        if (result.getMessage() == null) {
            result.setMessage("登记成功");
        }
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void followUp(Long id, LeadFollowUpDto dto) {
        LeadSuggested lead = leadMapper.selectById(id);
        if (lead == null) {
            throw new BaseException("线索不存在");
        }
        if (lead.getStage() != null && lead.getStage() == LeadStage.CLOSED.getCode()) {
            throw new BaseException("线索已关闭，不可继续跟进");
        }
        UserVo user = currentUser();
        LocalDateTime now = LocalDateTime.now();

        ConsultationSuggested record = new ConsultationSuggested();
        record.setLeadId(id);
        record.setRecordType(RECORD_FOLLOW_UP);
        record.setChannel(trimToNull(dto == null ? null : dto.getChannel()));
        record.setContent(dto == null || isBlank(dto.getContent()) ? "（无正文）" : dto.getContent().trim());
        record.setCreateBy(user == null ? null : user.getId());
        consultationMapper.insert(record);

        leadMapper.updateLastFollow(id, now, user == null ? null : user.getId());

        // 首次跟进的副作用：0 新线索 → 1 已联系（F07-1，建议值待 Q-188）
        if (lead.getStage() != null && lead.getStage() == LeadStage.NEW.getCode()) {
            leadMapper.updateStage(id, LeadStage.CONTACTED.getCode(), user == null ? null : user.getId());
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateTags(Long id, LeadTagsDto dto) {
        LeadSuggested lead = leadMapper.selectById(id);
        if (lead == null) {
            throw new BaseException("线索不存在");
        }
        UserVo user = currentUser();
        saveTags(id, dto == null ? null : dto.getTags(), user == null ? null : user.getId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void changeStage(Long id, LeadStageDto dto) {
        LeadSuggested lead = leadMapper.selectById(id);
        if (lead == null) {
            throw new BaseException("线索不存在");
        }
        LeadStage target = LeadStage.ofCode(dto == null ? null : dto.getStage());
        LeadStage current = LeadStage.ofCode(lead.getStage());
        if (target == null || current == null) {
            throw new BaseException("阶段状态非法");
        }
        if (!current.canTransitTo(target)) {
            throw new BaseException("阶段状态非法：" + current.getName() + " → " + target.getName() + " 不在允许的迁移范围内");
        }
        UserVo user = currentUser();
        leadMapper.updateStage(id, target.getCode(), user == null ? null : user.getId());
    }

    @Override
    public LeadFunnelVo funnel() {
        Map<Integer, Long> counts = new HashMap<>();
        for (Map<String, Object> row : leadMapper.selectStageCounts()) {
            Object stage = row.get("stage");
            Object count = row.get("count");
            if (stage instanceof Number && count instanceof Number) {
                counts.put(((Number) stage).intValue(), ((Number) count).longValue());
            }
        }
        LeadFunnelVo vo = new LeadFunnelVo();
        long total = counts.values().stream().mapToLong(Long::longValue).sum();
        long converted = counts.getOrDefault(LeadStage.CONVERTED.getCode(), 0L);
        vo.setTotalCount(total);
        vo.setConvertedCount(converted);
        vo.setOverallRate(total == 0 ? null : percent(converted, total));

        List<LeadStageCountVo> stageCounts = new ArrayList<>();
        for (LeadStage s : LeadStage.values()) {
            LeadStageCountVo item = new LeadStageCountVo();
            item.setStage(s.getCode());
            item.setStageName(s.getName());
            item.setCount(counts.getOrDefault(s.getCode(), 0L));
            stageCounts.add(item);
        }
        vo.setStageCounts(stageCounts);

        // 相邻阶段转化率 C = N(i+1) / N(i)，分母为 0 时不计算（建议值待 Q-190）
        List<LeadStageRateVo> conversions = new ArrayList<>();
        LeadStage[] stages = LeadStage.values();
        for (int i = 0; i < stages.length - 2; i++) {
            LeadStage from = stages[i];
            LeadStage to = stages[i + 1];
            long denominator = counts.getOrDefault(from.getCode(), 0L);
            long numerator = counts.getOrDefault(to.getCode(), 0L);
            LeadStageRateVo item = new LeadStageRateVo();
            item.setFromStage(from.getCode());
            item.setFromStageName(from.getName());
            item.setToStage(to.getCode());
            item.setToStageName(to.getName());
            item.setDenominator(denominator);
            item.setNumerator(numerator);
            item.setRate(denominator == 0 ? null : percent(numerator, denominator));
            conversions.add(item);
        }
        vo.setConversions(conversions);
        return vo;
    }

    @Override
    public LeadOptionsVo options() {
        LeadOptionsVo vo = new LeadOptionsVo();
        vo.setSources(parseOptions(RULE_SOURCE_OPTIONS, "options", DEFAULT_SOURCES));
        vo.setTags(parseOptions(RULE_TAG_OPTIONS, "tags", DEFAULT_TAGS));
        return vo;
    }

    @Override
    public List<LeadItemVo> exportList(LeadSuggested query) {
        return toItemVoList(leadMapper.selectList(query), true);
    }

    @Override
    public List<LeadItemVo> listBookable() {
        return toItemVoList(leadMapper.selectBookable(), true);
    }

    // ---------------- 内部方法 ----------------

    /**
     * 标签落库（全量覆盖语义的写入部分）：先去重清洗再插入
     */
    private void saveTags(Long leadId, List<String> tags, Long operatorId) {
        tagMapper.deleteByLeadId(leadId);
        if (tags == null || tags.isEmpty()) {
            return;
        }
        List<String> cleaned = tags.stream()
                .filter(t -> !isBlank(t))
                .map(String::trim)
                .distinct()
                .limit(MAX_TAGS)
                .collect(Collectors.toList());
        for (String tag : cleaned) {
            LeadTagSuggested entity = new LeadTagSuggested();
            entity.setLeadId(leadId);
            entity.setTag(tag);
            entity.setCreateBy(operatorId);
            tagMapper.insert(entity);
        }
    }

    /**
     * 批量转换列表项：填充标签、阶段名；mask=true 时手机号脱敏
     */
    private List<LeadItemVo> toItemVoList(List<LeadSuggested> leads, boolean mask) {
        if (leads == null || leads.isEmpty()) {
            return Collections.emptyList();
        }
        List<Long> ids = leads.stream().map(LeadSuggested::getId).collect(Collectors.toList());
        Map<Long, List<String>> tagMap = new LinkedHashMap<>();
        for (LeadTagSuggested tag : tagMapper.selectByLeadIds(ids)) {
            tagMap.computeIfAbsent(tag.getLeadId(), k -> new ArrayList<>()).add(tag.getTag());
        }
        List<LeadItemVo> items = new ArrayList<>(leads.size());
        for (LeadSuggested lead : leads) {
            LeadItemVo item = toItemVo(lead, mask);
            item.setTags(tagMap.getOrDefault(lead.getId(), Collections.emptyList()));
            items.add(item);
        }
        return items;
    }

    private LeadItemVo toItemVo(LeadSuggested lead, boolean mask) {
        LeadItemVo item = new LeadItemVo();
        item.setId(lead.getId());
        item.setLeadNo(lead.getLeadNo());
        item.setLeadName(lead.getLeadName());
        item.setPhone(mask ? MaskUtil.maskPlaintext(lead.getPhone()) : lead.getPhone());
        item.setSource(lead.getSource());
        item.setStage(lead.getStage());
        LeadStage stage = LeadStage.ofCode(lead.getStage());
        item.setStageName(stage == null ? "未知" : stage.getName());
        item.setOwnerId(lead.getOwnerId());
        item.setOwnerName(lead.getOwnerName());
        item.setLastFollowTime(lead.getLastFollowTime());
        item.setRemark(lead.getRemark());
        item.setCreateTime(lead.getCreateTime());
        return item;
    }

    /**
     * 解析字典选项（JSON 数组）；配置缺失/解析失败时回退代码默认值
     */
    private List<String> parseOptions(String ruleCode, String field, List<String> defaults) {
        String raw = opsRuleConfigService.getString(ruleCode, field, null);
        if (isBlank(raw)) {
            return defaults;
        }
        try {
            List<String> list = JSONUtil.parseArray(raw).toList(String.class);
            return list.isEmpty() ? defaults : list;
        } catch (Exception e) {
            log.warn("解析字典选项失败，回退默认值：{} -> {}", ruleCode, raw, e);
            return defaults;
        }
    }

    private String percent(long numerator, long denominator) {
        return String.format("%.2f%%", numerator * 100.0 / denominator);
    }

    private String generateLeadNo(LocalDateTime now) {
        return "LD" + now.format(DateTimeFormatter.ofPattern("yyyyMMddHHmmssSSS")) + RandomUtil.randomNumbers(2);
    }

    private String trimToNull(String s) {
        if (isBlank(s)) {
            return null;
        }
        return s.trim();
    }

    private UserVo currentUser() {
        String subject = UserThreadLocal.getSubject();
        if (isBlank(subject)) {
            return null;
        }
        try {
            return JSONUtil.toBean(subject, UserVo.class);
        } catch (Exception e) {
            log.warn("解析当前登录人失败，操作人记为空", e);
            return null;
        }
    }

    private String displayName(UserVo user) {
        return isBlank(user.getNickName()) ? user.getUsername() : user.getNickName();
    }

    private boolean isBlank(String s) {
        return s == null || s.trim().isEmpty();
    }
}
