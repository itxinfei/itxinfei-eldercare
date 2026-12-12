package com.itxinfei.eldercare.job;

import com.xxl.job.core.context.XxlJobHelper;
import com.xxl.job.core.handler.annotation.XxlJob;
import com.itxinfei.eldercare.service.ElderAssessmentService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import jakarta.annotation.Resource;

/**
 * 复评逾期扫描定时任务（FR-3.30.02 / 14.5.116）。
 * <p>
 * cron 由 xxl-job-admin 配置；列表查询本身按 due_date 实时计算逾期，本任务仅兜底置 overdue_flag。
 *
 * @author itxinfei-eldercare
 */
@Slf4j
@Component
public class AssessmentReviewScanJob {

    @Resource
    private ElderAssessmentService elderAssessmentService;

    @XxlJob("assessmentReviewScanJob")
    public void assessmentReviewScanJob() {
        int overdue = elderAssessmentService.scanOverdue();
        XxlJobHelper.log("复评逾期扫描完成，本次标记逾期 {} 条", overdue);
        log.info("复评逾期扫描完成，本次标记逾期 {} 条", overdue);
    }
}
