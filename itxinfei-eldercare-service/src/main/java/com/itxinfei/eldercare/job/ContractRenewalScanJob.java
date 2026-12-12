package com.itxinfei.eldercare.job;

import com.xxl.job.core.context.XxlJobHelper;
import com.xxl.job.core.handler.annotation.XxlJob;
import com.itxinfei.eldercare.service.ContractRenewalService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import jakarta.annotation.Resource;
import java.util.Map;

/**
 * 合同续签扫描定时任务（FR-3.20.02）
 * cron 由 xxl-job-admin 配置；同时支持「立即扫描」接口手动触发。
 * advanceDays 后台字典可配（dict_type=contract_renewal_config）。
 *
 * @author itxinfei-eldercare
 */
@Slf4j
@Component
public class ContractRenewalScanJob {

    @Resource
    private ContractRenewalService contractRenewalService;

    @XxlJob("contractRenewalScanJob")
    public void contractRenewalScanJob() {
        Map<String, Object> result = contractRenewalService.scan();
        XxlJobHelper.log("合同续签扫描完成：{}", result);
        log.info("合同续签扫描完成：{}", result);
    }
}
