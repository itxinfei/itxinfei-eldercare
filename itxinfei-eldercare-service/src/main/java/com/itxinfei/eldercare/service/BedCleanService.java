package com.itxinfei.eldercare.service;

import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.entity.BedCleanRecordSuggested;
import com.itxinfei.eldercare.vo.BedCleanRecordVo;

/**
 * 床位清洁交接留痕服务（14.5 FR-3.27.01）。
 *
 * @author itxinfei-eldercare
 */
public interface BedCleanService {

    /**
     * 退住结算完成后调用：床位由「已入住(1)」原子置为「待打扫(3)」并写进入待打扫留痕。
     * 幂等且容错：床位缺失/已是待打扫/非在住状态时只记日志跳过，不阻断退住流程。
     *
     * @param bedId      床位ID
     * @param operatorId 操作人（sys_user.id）
     */
    void markPendingClean(Long bedId, Long operatorId);

    /**
     * 保洁/护理员确认清洁：仅「待打扫(3)」可 CAS 恢复「空闲(0)」，并写清洁完成留痕。
     *
     * @param bedId      床位ID
     * @param operatorId 操作人（sys_user.id）
     * @param remark     备注（可空）
     */
    void confirmClean(Long bedId, Long operatorId, String remark);

    /**
     * 清洁留痕分页。
     */
    PageResponse<BedCleanRecordVo> pageRecords(BedCleanRecordSuggested query, Integer pageNum, Integer pageSize);
}
