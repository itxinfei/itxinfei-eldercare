package com.itxinfei.eldercare.service.impl;

import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.dto.AccountabilityDto;
import com.itxinfei.eldercare.dto.IncidentSaveDto;
import com.itxinfei.eldercare.dto.RectificationDto;
import com.itxinfei.eldercare.entity.DictData;
import com.itxinfei.eldercare.entity.Elder;
import com.itxinfei.eldercare.entity.IncidentAccountabilitySuggested;
import com.itxinfei.eldercare.entity.IncidentHandleSuggested;
import com.itxinfei.eldercare.entity.IncidentSuggested;
import com.itxinfei.eldercare.entity.RectificationSuggested;
import com.itxinfei.eldercare.exception.BaseException;
import com.itxinfei.eldercare.mapper.ElderMapper;
import com.itxinfei.eldercare.mapper.IncidentAccountabilitySuggestedMapper;
import com.itxinfei.eldercare.mapper.IncidentHandleSuggestedMapper;
import com.itxinfei.eldercare.mapper.IncidentSuggestedMapper;
import com.itxinfei.eldercare.mapper.RectificationSuggestedMapper;
import com.itxinfei.eldercare.service.DictConfigService;
import com.itxinfei.eldercare.service.IncidentService;
import com.itxinfei.eldercare.utils.UserThreadLocal;
import com.itxinfei.eldercare.vo.AccountabilityVo;
import com.itxinfei.eldercare.vo.IncidentDetailVo;
import com.itxinfei.eldercare.vo.IncidentHandleVo;
import com.itxinfei.eldercare.vo.IncidentVo;
import com.itxinfei.eldercare.vo.RectificationVo;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jakarta.annotation.Resource;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 事故管理 ServiceImpl（14.5.98 / FR-3.25.01 + 14.5.99 / FR-3.25.02）。
 * <p>
 * 流程五节点 CAS 推进；责任认定仅对已结案事故开放；系统只留痕，不产出判定结论。
 *
 * @author itxinfei-eldercare
 */
@Service
public class IncidentServiceImpl implements IncidentService {

    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @Resource
    private IncidentSuggestedMapper incidentMapper;

    @Resource
    private IncidentHandleSuggestedMapper handleMapper;

    @Resource
    private IncidentAccountabilitySuggestedMapper accountabilityMapper;

    @Resource
    private RectificationSuggestedMapper rectificationMapper;

    @Resource
    private ElderMapper elderMapper;

    @Resource
    private DictConfigService dictConfigService;

    @Override
    public PageResponse<IncidentVo> page(IncidentSuggested query, Integer pageNum, Integer pageSize) {
        PageHelper.startPage(pageNum, pageSize);
        Page<IncidentVo> page = incidentMapper.selectPage(query);
        List<IncidentVo> records = page.getResult().stream()
                .map(this::fillNames)
                .collect(Collectors.toList());
        PageResponse<IncidentVo> response = PageResponse.of(page, IncidentVo.class);
        // 与员工列表同理：of() 会重新拷贝原始数据，脱敏/翻译结果必须显式回填
        response.setRecords(records);
        return response;
    }

    @Override
    public IncidentDetailVo detail(Long id) {
        IncidentVo incident = incidentMapper.selectById(id);
        if (incident == null) {
            throw new BaseException("事故记录不存在");
        }
        IncidentDetailVo detail = new IncidentDetailVo();
        detail.setIncident(fillNames(incident));
        List<IncidentHandleVo> handles = handleMapper.selectByIncidentId(id).stream()
                .map(this::fillHandleName)
                .collect(Collectors.toList());
        detail.setHandles(handles);
        AccountabilityVo accountability = accountabilityMapper.selectByIncidentId(id);
        if (accountability != null) {
            List<RectificationVo> rectifications = rectificationMapper.selectByAccountId(accountability.getId()).stream()
                    .map(this::fillRectification)
                    .collect(Collectors.toList());
            accountability.setRectifications(rectifications);
            fillAccountability(accountability);
        }
        detail.setAccountability(accountability);
        return detail;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long save(IncidentSaveDto dto) {
        checkDto(dto);
        Elder elder = elderMapper.selectByPrimaryKey(dto.getElderId());
        if (elder == null) {
            throw new BaseException("老人不存在");
        }
        IncidentSuggested entity = new IncidentSuggested();
        entity.setElderId(dto.getElderId());
        entity.setIncidentType(dto.getIncidentType().trim());
        entity.setSeverity(dto.getSeverity());
        entity.setOccurTime(parseDateTime(dto.getOccurTime()));
        entity.setLocation(dto.getLocation());
        entity.setDescription(dto.getDescription());
        entity.setEvidenceUrls(joinUrls(dto.getEvidenceUrls()));
        entity.setStatus("0");
        Long userId = UserThreadLocal.getMgtUserId();
        entity.setReporterId(userId);
        entity.setRemark(dto.getRemark());
        entity.setCreateBy(userId);
        entity.setUpdateBy(userId);
        try {
            incidentMapper.insert(entity);
        } catch (org.springframework.dao.DuplicateKeyException e) {
            throw new BaseException("该老人同一时间同一类型的事故已登记，请勿重复提交");
        }
        return entity.getId();
    }

    @Override
    public void update(IncidentSaveDto dto) {
        if (dto.getId() == null) {
            throw new BaseException("主键不能为空");
        }
        checkDto(dto);
        IncidentVo existing = incidentMapper.selectById(dto.getId());
        if (existing == null) {
            throw new BaseException("事故记录不存在");
        }
        Elder elder = elderMapper.selectByPrimaryKey(dto.getElderId());
        if (elder == null) {
            throw new BaseException("老人不存在");
        }
        IncidentSuggested entity = new IncidentSuggested();
        entity.setId(dto.getId());
        entity.setElderId(dto.getElderId());
        entity.setIncidentType(dto.getIncidentType().trim());
        entity.setSeverity(dto.getSeverity());
        entity.setOccurTime(parseDateTime(dto.getOccurTime()));
        entity.setLocation(dto.getLocation());
        entity.setDescription(dto.getDescription());
        entity.setEvidenceUrls(joinUrls(dto.getEvidenceUrls()));
        entity.setRemark(dto.getRemark());
        entity.setUpdateBy(UserThreadLocal.getMgtUserId());
        // XML 中限定 status='0' 才可修改基础信息，避免破坏处理流程
        if (incidentMapper.update(entity) == 0) {
            throw new BaseException("当前状态不允许修改事故信息，请先完成或调整处理流程");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(Long[] ids) {
        if (ids == null || ids.length == 0) {
            throw new BaseException("请选择要删除的事故");
        }
        handleMapper.deleteByIncidentIds(ids);
        rectificationMapper.deleteByIncidentIds(ids);
        accountabilityMapper.deleteByIncidentIds(ids);
        incidentMapper.deleteByIds(ids);
    }

    @Override
    public void report(Long id, String opinion) {
        advance(id, "0", "1", "REPORT", "上报", opinion);
    }

    @Override
    public void handle(Long id, String opinion) {
        advance(id, "1", "2", "HANDLE", "处置", opinion);
    }

    @Override
    public void review(Long id, String opinion) {
        advance(id, "2", "3", "REVIEW", "复核", opinion);
    }

    @Override
    public void close(Long id, String opinion) {
        IncidentVo incident = requireIncident(id);
        if (!"3".equals(incident.getStatus())) {
            throw new BaseException("事故状态非法");
        }
        Long userId = UserThreadLocal.getMgtUserId();
        if (incidentMapper.updateCloseTime(id, "3") == 0) {
            throw new BaseException("事故状态非法");
        }
        insertHandle(id, "CLOSE", userId, opinion);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long accountability(AccountabilityDto dto) {
        if (dto.getIncidentId() == null) {
            throw new BaseException("事故ID不能为空");
        }
        if (dto.getLiablePartyType() == null || dto.getLiablePartyType().trim().isEmpty()) {
            throw new BaseException("责任主体类型不能为空");
        }
        if (dto.getAccountability() == null || dto.getAccountability().trim().isEmpty()) {
            throw new BaseException("认定说明不能为空");
        }
        IncidentVo incident = requireIncident(dto.getIncidentId());
        if (!"4".equals(incident.getStatus())) {
            throw new BaseException("事故未结案，无法认定责任");
        }
        if (accountabilityMapper.selectByIncidentId(dto.getIncidentId()) != null) {
            throw new BaseException("该事故已存在责任认定");
        }
        Long userId = UserThreadLocal.getMgtUserId();
        IncidentAccountabilitySuggested entity = new IncidentAccountabilitySuggested();
        entity.setIncidentId(dto.getIncidentId());
        entity.setLiablePartyType(dto.getLiablePartyType().trim());
        entity.setLiablePartyId(dto.getLiablePartyId());
        entity.setAccountability(dto.getAccountability().trim());
        entity.setClosedLoopStatus("0");
        entity.setRemark(dto.getRemark());
        entity.setCreateBy(userId);
        entity.setUpdateBy(userId);
        try {
            accountabilityMapper.insert(entity);
        } catch (org.springframework.dao.DuplicateKeyException e) {
            throw new BaseException("该事故已存在责任认定");
        }
        return entity.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long addRectification(RectificationDto dto) {
        if (dto.getIncidentId() == null) {
            throw new BaseException("事故ID不能为空");
        }
        if (dto.getRectification() == null || dto.getRectification().trim().isEmpty()) {
            throw new BaseException("整改措施不能为空");
        }
        Long accountId = dto.getAccountabilityId();
        if (accountId == null) {
            AccountabilityVo accountability = accountabilityMapper.selectByIncidentId(dto.getIncidentId());
            if (accountability == null) {
                throw new BaseException("尚未认定责任，无法登记整改措施");
            }
            accountId = accountability.getId();
        }
        RectificationSuggested entity = new RectificationSuggested();
        entity.setIncidentId(dto.getIncidentId());
        entity.setAccountabilityId(accountId);
        entity.setRectification(dto.getRectification().trim());
        entity.setDueDate(parseDate(dto.getDueDate(), "整改期限"));
        entity.setStatus(dto.getStatus() == null || dto.getStatus().isEmpty() ? "0" : dto.getStatus());
        Long userId = UserThreadLocal.getMgtUserId();
        entity.setCreateBy(userId);
        entity.setUpdateBy(userId);
        rectificationMapper.insert(entity);
        // 有整改措施即视为进入整改中（0→1），闭环仍须显式确认
        AccountabilityVo accountability = accountabilityMapper.selectByIncidentId(dto.getIncidentId());
        if (accountability != null && "0".equals(accountability.getClosedLoopStatus())) {
            accountabilityMapper.updateToProcessing(accountability.getId(), "0");
        }
        return entity.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateRectification(RectificationDto dto) {
        if (dto.getId() == null) {
            throw new BaseException("主键不能为空");
        }
        if (dto.getIncidentId() == null) {
            throw new BaseException("事故ID不能为空");
        }
        if (dto.getRectification() == null || dto.getRectification().trim().isEmpty()) {
            throw new BaseException("整改措施不能为空");
        }
        RectificationSuggested entity = new RectificationSuggested();
        entity.setId(dto.getId());
        entity.setRectification(dto.getRectification().trim());
        entity.setDueDate(parseDate(dto.getDueDate(), "整改期限"));
        String status = dto.getStatus() == null || dto.getStatus().isEmpty() ? "0" : dto.getStatus();
        entity.setStatus(status);
        entity.setFinishTime("2".equals(status) ? LocalDateTime.now() : null);
        entity.setRemark(dto.getRemark());
        entity.setUpdateBy(UserThreadLocal.getMgtUserId());
        rectificationMapper.update(entity);
        // 存在未完成整改时不得停留在「待整改」，兜底推进为整改中
        AccountabilityVo accountability = accountabilityMapper.selectByIncidentId(dto.getIncidentId());
        if (accountability != null && "0".equals(accountability.getClosedLoopStatus())
                && rectificationMapper.countUnfinishedByIncident(dto.getIncidentId()) > 0) {
            accountabilityMapper.updateToProcessing(accountability.getId(), "0");
        }
    }

    @Override
    public void closeLoop(Long incidentId) {
        AccountabilityVo accountability = accountabilityMapper.selectByIncidentId(incidentId);
        if (accountability == null) {
            throw new BaseException("尚未认定责任，无法闭环");
        }
        if ("2".equals(accountability.getClosedLoopStatus())) {
            throw new BaseException("该事故已闭环");
        }
        if (rectificationMapper.countUnfinishedByIncident(incidentId) > 0) {
            throw new BaseException("存在未完成的整改措施，无法闭环");
        }
        if (accountabilityMapper.updateLoopStatus(accountability.getId(),
                accountability.getClosedLoopStatus(), UserThreadLocal.getMgtUserId()) == 0) {
            throw new BaseException("闭环状态已变化，请刷新后重试");
        }
    }

    // ---------- 内部 ----------

    private void checkDto(IncidentSaveDto dto) {
        if (dto.getElderId() == null) {
            throw new BaseException("请选择事故对象老人");
        }
        if (dto.getIncidentType() == null || dto.getIncidentType().trim().isEmpty()) {
            throw new BaseException("事故类型不能为空");
        }
        if (dto.getSeverity() == null || dto.getSeverity().trim().isEmpty()) {
            throw new BaseException("事故级别不能为空");
        }
        if (dto.getOccurTime() == null || dto.getOccurTime().trim().isEmpty()) {
            throw new BaseException("发生时间不能为空");
        }
    }

    private IncidentVo requireIncident(Long id) {
        IncidentVo incident = incidentMapper.selectById(id);
        if (incident == null) {
            throw new BaseException("事故记录不存在");
        }
        return incident;
    }

    private void advance(Long id, String from, String to, String node, String nodeName, String opinion) {
        IncidentVo incident = requireIncident(id);
        if (!from.equals(incident.getStatus())) {
            throw new BaseException("事故状态非法");
        }
        Long userId = UserThreadLocal.getMgtUserId();
        if (incidentMapper.updateStatus(id, from, to) == 0) {
            throw new BaseException("事故状态非法");
        }
        insertHandle(id, node, userId, opinion);
    }

    private void insertHandle(Long incidentId, String node, Long userId, String opinion) {
        IncidentHandleSuggested handle = new IncidentHandleSuggested();
        handle.setIncidentId(incidentId);
        handle.setNode(node);
        handle.setHandlerId(userId);
        handle.setOpinion(opinion);
        handle.setCreateBy(userId);
        handleMapper.insert(handle);
    }

    private IncidentVo fillNames(IncidentVo vo) {
        if (vo == null) {
            return null;
        }
        Map<String, String> type = labelMap("incident_type");
        Map<String, String> severity = labelMap("incident_severity");
        Map<String, String> status = labelMap("incident_status");
        vo.setIncidentTypeName(type.get(vo.getIncidentType()));
        vo.setSeverityName(severity.get(vo.getSeverity()));
        vo.setStatusName(status.get(vo.getStatus()));
        return vo;
    }

    private IncidentHandleVo fillHandleName(IncidentHandleVo vo) {
        if (vo == null) {
            return null;
        }
        vo.setNodeName(nodeName(vo.getNode()));
        return vo;
    }

    private RectificationVo fillRectification(RectificationVo vo) {
        if (vo == null) {
            return null;
        }
        Map<String, String> status = labelMap("rectification_status");
        vo.setStatusName(status.get(vo.getStatus()));
        boolean overdue = vo.getDueDate() != null && !"2".equals(vo.getStatus())
                && LocalDate.parse(vo.getDueDate()).isBefore(LocalDate.now());
        vo.setOverdue(overdue);
        return vo;
    }

    private AccountabilityVo fillAccountability(AccountabilityVo vo) {
        if (vo == null) {
            return null;
        }
        Map<String, String> type = labelMap("incident_liable_party");
        Map<String, String> loop = labelMap("liability_loop_status");
        vo.setLiablePartyTypeName(type.get(vo.getLiablePartyType()));
        vo.setClosedLoopStatusName(loop.get(vo.getClosedLoopStatus()));
        return vo;
    }

    private Map<String, String> labelMap(String dictType) {
        Map<String, String> map = new HashMap<>();
        for (DictData data : dictConfigService.dataListByType(dictType)) {
            map.put(data.getDictValue(), data.getDictLabel());
        }
        return map;
    }

    private String nodeName(String node) {
        if (node == null) {
            return null;
        }
        switch (node) {
            case "REPORT":
                return "上报";
            case "HANDLE":
                return "处置";
            case "REVIEW":
                return "复核";
            case "CLOSE":
                return "结案";
            default:
                return node;
        }
    }

    private String joinUrls(List<String> urls) {
        if (urls == null || urls.isEmpty()) {
            return null;
        }
        return String.join(",", urls);
    }

    private LocalDateTime parseDateTime(String value) {
        if (value == null || value.trim().isEmpty()) {
            throw new BaseException("发生时间不能为空");
        }
        String text = value.trim().replace('T', ' ');
        try {
            if (text.length() == 16) {
                return LocalDateTime.parse(text, DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"));
            }
            return LocalDateTime.parse(text, DATE_TIME_FORMATTER);
        } catch (Exception e) {
            throw new BaseException("发生时间格式应为 yyyy-MM-dd HH:mm");
        }
    }

    private LocalDate parseDate(String value, String field) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }
        try {
            return LocalDate.parse(value.trim());
        } catch (Exception e) {
            throw new BaseException(field + "格式应为 yyyy-MM-dd");
        }
    }
}
