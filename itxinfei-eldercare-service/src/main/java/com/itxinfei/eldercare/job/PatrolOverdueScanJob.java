package com.itxinfei.eldercare.job;

import com.xxl.job.core.context.XxlJobHelper;
import com.xxl.job.core.handler.annotation.XxlJob;
import com.itxinfei.eldercare.service.PatrolService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import jakarta.annotation.Resource;

/**
 * 分级巡查逾期扫描定时任务（14.5.123 / FR-3.30.06）。
 * <p>
 * cron 由 xxl-job-admin 配置；与手动接口 POST /patrol/overdue/scan 同逻辑（幂等去重）。
 *
 * @author itxinfei-eldercare
 */
@Slf4j
@Component
public class PatrolOverdueScanJob {

    @Resource
    private PatrolService patrolService;

    @XxlJob("patrolOverdueScanJob")
    public void patrolOverdueScanJob() {
        int count = patrolService.scanOverdue(null);
        XxlJobHelper.log("分级巡查逾期扫描完成，本次新增逾期 {} 条", count);
        log.info("分级巡查逾期扫描完成，本次新增逾期 {} 条", count);
    }
}
