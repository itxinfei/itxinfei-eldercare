package com.itxinfei.eldercare.service.impl;

import com.github.pagehelper.Page;
import com.github.pagehelper.page.PageMethod;
import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.entity.Bed;
import com.itxinfei.eldercare.entity.BedCleanRecordSuggested;
import com.itxinfei.eldercare.exception.BaseException;
import com.itxinfei.eldercare.mapper.BedCleanRecordSuggestedMapper;
import com.itxinfei.eldercare.mapper.BedMapper;
import com.itxinfei.eldercare.service.BedCleanService;
import com.itxinfei.eldercare.vo.BedCleanRecordVo;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jakarta.annotation.Resource;
import java.time.LocalDateTime;

/**
 * 床位清洁交接留痕服务实现（14.5 FR-3.27.01）。
 *
 * @author itxinfei-eldercare
 */
@Slf4j
@Service
public class BedCleanServiceImpl implements BedCleanService {

    /** 已入住 */
    private static final int STATUS_OCCUPIED = 1;
    /** 待打扫 */
    private static final int STATUS_PENDING_CLEAN = 3;

    @Resource
    private BedMapper bedMapper;

    @Resource
    private BedCleanRecordSuggestedMapper recordMapper;

    @Override
    @Transactional
    public void markPendingClean(Long bedId, Long operatorId) {
        if (bedId == null) {
            log.warn("进入待打扫留痕跳过：床位ID为空");
            return;
        }
        Bed bed = bedMapper.getBedById(bedId);
        if (bed == null) {
            log.warn("进入待打扫留痕跳过：床位不存在 bedId={}", bedId);
            return;
        }
        Integer status = bed.getBedStatus();
        if (Integer.valueOf(STATUS_PENDING_CLEAN).equals(status)) {
            log.info("床位已是待打扫，跳过重复处理 bedId={}", bedId);
            return;
        }
        if (!Integer.valueOf(STATUS_OCCUPIED).equals(status)) {
            // 退住链路容错：床位此前已被人工改动时不强改状态，避免覆盖现场数据
            log.warn("退住结算时床位非在住状态，跳过置待打扫。bedId={}, bedStatus={}", bedId, status);
            return;
        }
        int rows = bedMapper.pendingCleanBed(bedId, LocalDateTime.now(), operatorId);
        if (rows == 0) {
            log.warn("并发：床位状态已变化，跳过置待打扫 bedId={}", bedId);
            return;
        }
        insertRecord(bed, BedCleanRecordSuggested.TYPE_ENTER_PENDING_CLEAN, operatorId, "退住结算自动置为待打扫");
    }

    @Override
    @Transactional
    public void confirmClean(Long bedId, Long operatorId, String remark) {
        if (bedId == null) {
            throw new BaseException("床位ID不能为空");
        }
        Bed bed = bedMapper.getBedById(bedId);
        if (bed == null) {
            throw new BaseException("床位不存在");
        }
        if (!Integer.valueOf(STATUS_PENDING_CLEAN).equals(bed.getBedStatus())) {
            throw new BaseException("当前床位非待打扫状态，无需确认清洁");
        }
        int rows = bedMapper.cleanBed(bedId, LocalDateTime.now(), operatorId);
        if (rows == 0) {
            throw new BaseException("清洁确认失败：床位状态已变化，请刷新后重试");
        }
        insertRecord(bed, BedCleanRecordSuggested.TYPE_CLEAN_DONE, operatorId, remark);
    }

    @Override
    public PageResponse<BedCleanRecordVo> pageRecords(BedCleanRecordSuggested query, Integer pageNum, Integer pageSize) {
        PageMethod.startPage(pageNum, pageSize);
        Page<BedCleanRecordVo> page = recordMapper.selectPage(query);
        PageResponse<BedCleanRecordVo> response = PageResponse.of(page, BedCleanRecordVo.class);
        response.setRecords(new java.util.ArrayList<>(page.getResult()));
        return response;
    }

    private void insertRecord(Bed bed, String recordType, Long operatorId, String remark) {
        BedCleanRecordSuggested record = new BedCleanRecordSuggested();
        record.setBedId(bed.getId());
        record.setBedNumber(bed.getBedNumber());
        record.setRoomId(bed.getRoomId());
        record.setRecordType(recordType);
        record.setOperatorId(operatorId);
        record.setRemark(remark);
        record.setCreateBy(operatorId);
        record.setUpdateBy(operatorId);
        recordMapper.insert(record);
    }
}
