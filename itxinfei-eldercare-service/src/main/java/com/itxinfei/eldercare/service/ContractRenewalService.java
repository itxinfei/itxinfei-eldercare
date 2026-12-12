package com.itxinfei.eldercare.service;

import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.entity.ContractRenewal;

import java.util.List;
import java.util.Map;

/**
 * 合同续签服务（FR-3.20.02 / 14.5.95，建议值待 Q-184/Q-185/Q-186）
 *
 * @author itxinfei-eldercare
 */
public interface ContractRenewalService {

    PageResponse<ContractRenewal> page(ContractRenewal query, Integer pageNum, Integer pageSize);

    /**
     * 待确认列表（status=0）
     */
    PageResponse<ContractRenewal> pending(ContractRenewal query, Integer pageNum, Integer pageSize);

    ContractRenewal getById(Long id);

    /**
     * 到期扫描：按字典配置 advance_days 生成续签单（幂等：已有未处理单的合同跳过）
     *
     * @return 扫描统计 {scanned, generated, skippedPending, noTemplate, advanceDays}
     */
    Map<String, Object> scan();

    /**
     * 确认 / 关闭：pass=true → 1 已确认；pass=false → 2 已关闭（仅 status=0 可迁移）
     */
    void confirm(Long id, boolean pass, String remark);

    void delete(Long[] ids);
}
