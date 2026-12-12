package com.itxinfei.eldercare.job;

import com.xxl.job.core.context.XxlJobHelper;
import com.xxl.job.core.handler.annotation.XxlJob;
import com.itxinfei.eldercare.service.BedReservationService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import jakarta.annotation.Resource;

/**
 * 床位预定过期扫描定时任务（FR-3.23.02 / 14.5.97）。
 * <p>
 * cron 由 xxl-job-admin 配置；同时支持「手动扫描」接口（POST /bed-reservation/scanExpired）。
 * 处理口径：status∈(0待确认,1已预定) 且 expire_time &lt; NOW() → 4 已过期并释放占用。
 * 保留天数来自规则 marketing.reservation.keepDays（默认 3，待 Q-190 确认）。
 *
 * @author itxinfei-eldercare
 */
@Slf4j
@Component
public class BedReservationExpireJob {

    @Resource
    private BedReservationService bedReservationService;

    @XxlJob("bedReservationExpireJob")
    public void bedReservationExpireJob() {
        int expired = bedReservationService.scanExpired();
        XxlJobHelper.log("床位预定过期扫描完成，本次过期 {} 条", expired);
        log.info("床位预定过期扫描完成，本次过期 {} 条", expired);
    }
}
