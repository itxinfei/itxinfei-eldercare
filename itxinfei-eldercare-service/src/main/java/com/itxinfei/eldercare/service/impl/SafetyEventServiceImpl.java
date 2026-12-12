package com.itxinfei.eldercare.service.impl;

import cn.hutool.core.util.RandomUtil;
import cn.hutool.json.JSONUtil;
import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.dto.SafetyEventActionDto;
import com.itxinfei.eldercare.dto.SafetyEventReportDto;
import com.itxinfei.eldercare.entity.SafetyEvent;
import com.itxinfei.eldercare.entity.SafetyEventHandle;
import com.itxinfei.eldercare.exception.BaseException;
import com.itxinfei.eldercare.mapper.SafetyEventHandleMapper;
import com.itxinfei.eldercare.mapper.SafetyEventMapper;
import com.itxinfei.eldercare.service.OpsRuleConfigService;
import com.itxinfei.eldercare.service.SafetyEventService;
import com.itxinfei.eldercare.utils.UserThreadLocal;
import com.itxinfei.eldercare.vo.SafetyEventDetailVo;
import com.itxinfei.eldercare.vo.SafetyEventReportVo;
import com.itxinfei.eldercare.vo.UserVo;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jakarta.annotation.Resource;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * 安全监测事件 ServiceImpl（14.5.115 / FR-3.30.04）。
 * <p>
 * 运行规则走 rule_config_suggested：safety.event.dedupMinutes（默认 30）、
 * safety.event.levelMapping、safety.event.enabledTypes；均可后台修改，建议值待 Q-235。
 *
 * @author itxinfei-eldercare
 */
@Slf4j
@Service
public class SafetyEventServiceImpl implements SafetyEventService {

    /** 去重窗口规则键 */
    private static final String RULE_DEDUP = "safety.event.dedupMinutes";
    /** 分级映射规则键 */
    private static final String RULE_LEVEL_MAPPING = "safety.event.levelMapping";
    /** 接收类型白名单规则键 */
    private static final String RULE_ENABLED_TYPES = "safety.event.enabledTypes";

    private static final String STATUS_NOTIFIED = "NOTIFIED";
    private static final String STATUS_HANDLING = "HANDLING";
    private static final String STATUS_RESOLVED = "RESOLVED";
    private static final String STATUS_INVALID = "INVALID";

    private static final String ACTION_NOTIFY = "NOTIFY";
    private static final String ACTION_HANDLER_CHANGE = "HANDLER_CHANGE";
    private static final String ACTION_RESOLVE = "RESOLVE";
    /** 标记误报作废轨迹 */
    private static final String ACTION_INVALID = "INVALID";

    @Resource
    private SafetyEventMapper eventMapper;
    @Resource
    private SafetyEventHandleMapper handleMapper;
    @Resource
    private OpsRuleConfigService opsRuleConfigService;

    @Override
    public PageResponse<SafetyEvent> page(SafetyEvent query, Integer pageNum, Integer pageSize) {
        PageHelper.startPage(pageNum, pageSize);
        Page<SafetyEvent> page = eventMapper.selectPage(query);
        return PageResponse.of(page, SafetyEvent.class);
    }

    @Override
    public SafetyEventDetailVo detail(Long id) {
        SafetyEvent event = eventMapper.selectById(id);
        if (event == null) {
            throw new BaseException("安全事件不存在");
        }
        SafetyEventDetailVo vo = new SafetyEventDetailVo();
        vo.setEvent(event);
        vo.setHandles(handleMapper.selectByEventId(id));
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SafetyEventReportVo report(SafetyEventReportDto dto) {
        if (dto == null || isBlank(dto.getEventType())) {
            throw new BaseException("事件类型不能为空");
        }
        String eventType = dto.getEventType().trim().toUpperCase();

        // 1) 接收范围校验（未配置白名单则全部接收）
        List<String> enabled = parseEnabledTypes();
        if (!enabled.isEmpty() && !enabled.contains(eventType)) {
            throw new BaseException("该事件类型未在系统接收范围内：" + eventType);
        }

        // 2) 去重判定：同主体 + 同类型 + 窗口内已存在则幂等返回既有事件
        String dedupSubject = resolveDedupSubject(dto);
        if (dedupSubject != null) {
            int windowMinutes = opsRuleConfigService.getInt(RULE_DEDUP, "window", 30);
            SafetyEvent latest = eventMapper.selectLatestDedup(dedupSubject, eventType,
                    LocalDateTime.now().minusMinutes(windowMinutes));
            if (latest != null) {
                SafetyEventReportVo dup = new SafetyEventReportVo();
                dup.setId(latest.getId());
                dup.setEventNo(latest.getEventNo());
                dup.setLevel(latest.getLevel());
                dup.setStatus(latest.getStatus());
                dup.setDuplicated(Boolean.TRUE);
                dup.setMessage("去重窗口内重复上报，已返回既有事件（不重复生成）");
                return dup;
            }
        }

        // 3) 事件落库（创建即按留痕方式记录「已通知护理站」，无外部消息通道）
        LocalDateTime now = LocalDateTime.now();
        SafetyEvent entity = new SafetyEvent();
        entity.setEventNo(generateEventNo(now));
        entity.setDeviceId(dto.getDeviceId());
        entity.setDeviceName(dto.getDeviceName());
        entity.setElderId(dto.getElderId());
        entity.setElderName(dto.getElderName());
        entity.setEventType(eventType);
        entity.setDedupSubject(dedupSubject);
        entity.setLevel(resolveLevel(eventType));
        entity.setStatus(STATUS_NOTIFIED);
        entity.setSnapshotUrl(dto.getSnapshotUrl());
        entity.setNotifyTime(now);
        entity.setNotifyStatus("SUCCESS");
        entity.setOccurTime(dto.getOccurTime() != null ? dto.getOccurTime() : now);
        entity.setRemark(dto.getRemark());
        eventMapper.insert(entity);

        // 4) 通知留痕：NOTIFY 轨迹一行（from CREATED → NOTIFIED）
        SafetyEventHandle notify = new SafetyEventHandle();
        notify.setEventId(entity.getId());
        notify.setAction(ACTION_NOTIFY);
        notify.setFromStatus("CREATED");
        notify.setToStatus(STATUS_NOTIFIED);
        notify.setActionTime(now);
        notify.setRemark("系统留痕：事件已按分级推送值班护理站视图（仅留痕，无外部通道）");
        handleMapper.insert(notify);

        SafetyEventReportVo vo = new SafetyEventReportVo();
        vo.setId(entity.getId());
        vo.setEventNo(entity.getEventNo());
        vo.setLevel(entity.getLevel());
        vo.setStatus(entity.getStatus());
        vo.setDuplicated(Boolean.FALSE);
        vo.setMessage("事件已建档并通知（留痕）");
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void handle(Long id, SafetyEventActionDto dto) {
        SafetyEvent event = eventMapper.selectById(id);
        if (event == null) {
            throw new BaseException("安全事件不存在");
        }
        // 先校验动作合法性，再判状态，避免非法动作被状态提示掩盖
        if (dto == null || dto.getAction() == null
                || (dto.getAction() != 1 && dto.getAction() != 2 && dto.getAction() != 3)) {
            throw new BaseException("动作不合法：仅支持 1转人 / 2解除 / 3标记误报作废");
        }
        String from = event.getStatus();
        if (STATUS_RESOLVED.equals(from) || STATUS_INVALID.equals(from)) {
            throw new BaseException("已解除或已作废的事件不可再处置");
        }
        LocalDateTime now = LocalDateTime.now();
        UserVo user = currentUser();
        SafetyEventHandle track = new SafetyEventHandle();
        track.setEventId(id);
        track.setOperatorId(user == null ? null : user.getId());
        track.setOperatorName(user == null ? null : displayName(user));
        track.setOperatorRole(dto.getHandlerRole());
        track.setFromStatus(from);
        track.setActionTime(now);

        if (dto.getAction() == 1) {
            if (isBlank(dto.getHandler())) {
                throw new BaseException("转人时处置人姓名不能为空");
            }
            track.setAction(ACTION_HANDLER_CHANGE);
            track.setToStatus(STATUS_HANDLING);
            track.setRemark("转人给 " + dto.getHandler() + "（角色：" + (isBlank(dto.getHandlerRole()) ? "未填" : dto.getHandlerRole()) + "）"
                    + (isBlank(dto.getRemark()) ? "" : "；备注：" + dto.getRemark()));
            eventMapper.updateStatus(id, STATUS_HANDLING, null);
        } else if (dto.getAction() == 3) {
            if (isBlank(dto.getResult())) {
                throw new BaseException("标记误报必须填写误报依据（供阈值调优，Q-235）");
            }
            track.setAction(ACTION_INVALID);
            track.setToStatus(STATUS_INVALID);
            track.setRemark("标记误报：" + dto.getResult()
                    + (isBlank(dto.getRemark()) ? "" : "；备注：" + dto.getRemark()));
            eventMapper.updateStatus(id, STATUS_INVALID, null);
        } else {
            if (isBlank(dto.getResult())) {
                throw new BaseException("解除结果说明不能为空（误报须有依据）");
            }
            track.setAction(ACTION_RESOLVE);
            track.setToStatus(STATUS_RESOLVED);
            track.setRemark(dto.getResult() + (isBlank(dto.getRemark()) ? "" : "；备注：" + dto.getRemark()));
            eventMapper.updateStatus(id, STATUS_RESOLVED, now);
        }
        handleMapper.insert(track);
    }

    /**
     * 去重主体：优先设备 D:{deviceId}，其次老人 E:{elderId}；均空则不去重（一键呼救无设备且无老人时每次新建）
     */
    private String resolveDedupSubject(SafetyEventReportDto dto) {
        if (dto.getDeviceId() != null) {
            return "D:" + dto.getDeviceId();
        }
        if (dto.getElderId() != null) {
            return "E:" + dto.getElderId();
        }
        return null;
    }

    /**
     * 解析接收类型白名单（JSON 数组字符串），解析失败或无配置返回空列表（=全部接收）
     */
    private List<String> parseEnabledTypes() {
        String raw = opsRuleConfigService.getString(RULE_ENABLED_TYPES, "types", "[]");
        try {
            return JSONUtil.parseArray(raw).toList(String.class);
        } catch (Exception e) {
            log.warn("解析接收类型白名单失败，按全部接收处理：{}", raw, e);
            return List.of();
        }
    }

    /**
     * 分级映射：mapping.{eventType}，缺失类型兜底 P3（Q-235 待确认）
     */
    private String resolveLevel(String eventType) {
        String raw = opsRuleConfigService.getString(RULE_LEVEL_MAPPING, "mapping", "{}");
        try {
            Object level = JSONUtil.parseObj(raw).get(eventType);
            return level == null ? "P3" : level.toString();
        } catch (Exception e) {
            log.warn("解析分级映射失败，兜底 P3：{}", raw, e);
            return "P3";
        }
    }

    private String generateEventNo(LocalDateTime now) {
        return "SE" + now.format(DateTimeFormatter.ofPattern("yyyyMMddHHmmssSSS")) + RandomUtil.randomNumbers(2);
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
