package com.itxinfei.eldercare.service.impl;

import cn.hutool.core.util.RandomUtil;
import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.dto.BedReservationSaveDto;
import com.itxinfei.eldercare.entity.Bed;
import com.itxinfei.eldercare.entity.BedReservationSuggested;
import com.itxinfei.eldercare.entity.LeadSuggested;
import com.itxinfei.eldercare.enums.BedReservationStatus;
import com.itxinfei.eldercare.enums.LeadStage;
import com.itxinfei.eldercare.exception.BaseException;
import com.itxinfei.eldercare.mapper.BedMapper;
import com.itxinfei.eldercare.mapper.BedReservationSuggestedMapper;
import com.itxinfei.eldercare.mapper.LeadSuggestedMapper;
import com.itxinfei.eldercare.service.BedReservationService;
import com.itxinfei.eldercare.service.OpsRuleConfigService;
import com.itxinfei.eldercare.utils.UserThreadLocal;
import com.itxinfei.eldercare.vo.BedReservationConversionVo;
import com.itxinfei.eldercare.vo.BedReservationVo;
import com.itxinfei.eldercare.vo.UserVo;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jakarta.annotation.Resource;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 床位预定服务实现（14.5.97 / FR-3.23.02）。
 *
 * @author itxinfei-eldercare
 */
@Slf4j
@Service
public class BedReservationServiceImpl implements BedReservationService {

    /** 保留天数规则键（默认 3 天，待 Q-190 确认） */
    private static final String RULE_KEEP_DAYS = "marketing.reservation.keepDays";

    /** 可预定的床位状态：仅 0 空闲（1 已入住 / 2 入住申请中均不可订） */
    private static final int BED_STATUS_FREE = 0;

    /** 允许预定的线索阶段：2 意向 / 3 到访（F03-1 P2） */
    private static final List<Integer> BOOKABLE_STAGES = List.of(LeadStage.INTENT.getCode(), LeadStage.VISITED.getCode());

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ISO_LOCAL_DATE;

    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @Resource
    private BedReservationSuggestedMapper bedReservationMapper;
    @Resource
    private LeadSuggestedMapper leadMapper;
    @Resource
    private BedMapper bedMapper;
    @Resource
    private OpsRuleConfigService opsRuleConfigService;

    @Override
    public PageResponse<BedReservationVo> page(BedReservationSuggested query, Integer pageNum, Integer pageSize) {
        PageHelper.startPage(pageNum, pageSize);
        Page<BedReservationVo> page = bedReservationMapper.selectPage(query);
        for (BedReservationVo item : page) {
            item.setStatusName(statusName(item.getStatus()));
        }
        PageResponse<BedReservationVo> response = PageResponse.of(page, BedReservationVo.class);
        response.setRecords(page.getResult());
        return response;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public BedReservationVo save(BedReservationSaveDto dto) {
        if (dto == null || dto.getLeadId() == null || dto.getBedId() == null) {
            throw new BaseException("线索与床位不能为空");
        }
        LeadSuggested lead = leadMapper.selectById(dto.getLeadId());
        if (lead == null) {
            throw new BaseException("意向客户不存在");
        }
        if (lead.getStage() == null || !BOOKABLE_STAGES.contains(lead.getStage())) {
            LeadStage stage = LeadStage.ofCode(lead.getStage());
            throw new BaseException("仅意向/到访阶段的客户可预定床位（当前阶段："
                    + (stage == null ? "未知" : stage.getName()) + "）");
        }
        Bed bed = bedMapper.getBedById(dto.getBedId());
        if (bed == null) {
            throw new BaseException("床位不存在");
        }
        if (bed.getBedStatus() == null || bed.getBedStatus() != BED_STATUS_FREE) {
            throw new BaseException("床位不可预定（当前状态：已入住或入住申请中）");
        }

        LocalDate startDate;
        try {
            startDate = LocalDate.parse(dto.getReserveStartDate(), DATE_FORMATTER);
        } catch (Exception e) {
            throw new BaseException("生效日期格式不正确，应为 yyyy-MM-dd");
        }
        if (startDate.isBefore(LocalDate.now())) {
            throw new BaseException("生效日期不能早于今日");
        }
        int keepDays = dto.getKeepDays() != null && dto.getKeepDays() > 0
                ? dto.getKeepDays()
                : opsRuleConfigService.getInt(RULE_KEEP_DAYS, "keepDays", 3);
        LocalDateTime expireTime = startDate.plusDays(keepDays).atTime(23, 59, 59);

        UserVo user = currentUser();
        BedReservationSuggested entity = new BedReservationSuggested();
        entity.setReservationNo(generateReservationNo(LocalDateTime.now()));
        entity.setLeadId(dto.getLeadId());
        entity.setBedId(dto.getBedId());
        entity.setReserveStartDate(startDate);
        entity.setKeepDays(keepDays);
        entity.setExpireTime(expireTime);
        entity.setStatus(BedReservationStatus.PENDING.getCode());
        entity.setRemark(trimToNull(dto.getRemark()));
        entity.setCreateBy(user == null ? null : user.getId());
        entity.setUpdateBy(user == null ? null : user.getId());

        // 原子占用：同一床位保留期内已有有效预定时插入 0 行（并发安全）
        int rows = bedReservationMapper.insertIfAbsent(entity);
        if (rows == 0) {
            throw new BaseException("床位不可预定：该床位在保留期内已有有效预定");
        }

        BedReservationVo vo = new BedReservationVo();
        vo.setId(entity.getId());
        vo.setReservationNo(entity.getReservationNo());
        vo.setLeadId(lead.getId());
        vo.setLeadName(lead.getLeadName());
        vo.setBedId(bed.getId());
        vo.setBedNumber(bed.getBedNumber());
        vo.setReserveStartDate(startDate.toString());
        vo.setKeepDays(keepDays);
        vo.setExpireTime(DATE_TIME_FORMATTER.format(expireTime));
        vo.setStatus(entity.getStatus());
        vo.setStatusName(statusName(entity.getStatus()));
        vo.setRemark(entity.getRemark());
        return vo;
    }

    @Override
    public void confirm(Long id) {
        int rows = bedReservationMapper.confirm(id);
        if (rows == 0) {
            throw new BaseException(describeFailure(id, "确认"));
        }
    }

    @Override
    public void cancel(Long id) {
        int rows = bedReservationMapper.cancel(id);
        if (rows == 0) {
            throw new BaseException(describeFailure(id, "取消"));
        }
    }

    @Override
    public BedReservationConversionVo conversion() {
        Map<Integer, Long> counts = new HashMap<>();
        for (Map<String, Object> row : bedReservationMapper.selectStatusCounts()) {
            Object status = row.get("status");
            Object count = row.get("count");
            if (status instanceof Number && count instanceof Number) {
                counts.put(((Number) status).intValue(), ((Number) count).longValue());
            }
        }
        long total = counts.values().stream().mapToLong(Long::longValue).sum();
        long converted = counts.getOrDefault(BedReservationStatus.CONVERTED.getCode(), 0L);
        BedReservationConversionVo vo = new BedReservationConversionVo();
        vo.setTotal(total);
        vo.setPendingCount(counts.getOrDefault(BedReservationStatus.PENDING.getCode(), 0L));
        vo.setConfirmedCount(counts.getOrDefault(BedReservationStatus.CONFIRMED.getCode(), 0L));
        vo.setConvertedCount(converted);
        vo.setCancelledCount(counts.getOrDefault(BedReservationStatus.CANCELLED.getCode(), 0L));
        vo.setExpiredCount(counts.getOrDefault(BedReservationStatus.EXPIRED.getCode(), 0L));
        // 口径（建议值待 Q-190）：分子=已转化；分母=全部已提交预定
        vo.setNumerator(converted);
        vo.setDenominator(total);
        vo.setConversionRate(total == 0 ? null : String.format("%.2f%%", converted * 100.0 / total));
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int scanExpired() {
        return bedReservationMapper.scanExpired();
    }

    @Override
    public List<Bed> listBeds() {
        return bedMapper.getAllBeds();
    }

    // ---------------- 内部方法 ----------------

    /**
     * CAS 失败提示：区分「预定不存在」与「状态不可操作」
     */
    private String describeFailure(Long id, String action) {
        BedReservationSuggested existed = bedReservationMapper.selectById(id);
        if (existed == null) {
            return "预定不存在";
        }
        return "预定状态不可" + action + "（当前状态：" + statusName(existed.getStatus())
                + "，可能已过期/取消/确认）";
    }

    private String statusName(Integer status) {
        BedReservationStatus s = BedReservationStatus.ofCode(status);
        return s == null ? "未知" : s.getName();
    }

    private String generateReservationNo(LocalDateTime now) {
        return "BR" + now.format(DateTimeFormatter.ofPattern("yyyyMMddHHmmssSSS")) + RandomUtil.randomNumbers(2);
    }

    private UserVo currentUser() {
        String subject = UserThreadLocal.getSubject();
        if (subject == null || subject.trim().isEmpty()) {
            return null;
        }
        try {
            return cn.hutool.json.JSONUtil.toBean(subject, UserVo.class);
        } catch (Exception e) {
            log.warn("解析当前登录人失败，操作人记为空", e);
            return null;
        }
    }

    private String trimToNull(String s) {
        if (s == null || s.trim().isEmpty()) {
            return null;
        }
        return s.trim();
    }
}

