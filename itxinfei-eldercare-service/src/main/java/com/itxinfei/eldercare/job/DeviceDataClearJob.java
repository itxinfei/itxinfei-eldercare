package com.itxinfei.eldercare.job;

import com.xxl.job.core.handler.annotation.XxlJob;
import com.itxinfei.eldercare.mapper.DeviceDataMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * 设备上报数据清理任务
 *
 * @author itxinfei-eldercare
 */
@Slf4j
@Component
public class DeviceDataClearJob {

    /**
     * 单批最大删除条数，避免大事务长时间锁表
     */
    private static final int BATCH_SIZE = 1000;

    /**
     * 单次调度最大循环批次，兜底防止死循环
     */
    private static final int MAX_LOOP = 100;

    private final DeviceDataMapper deviceDataMapper;

    /**
     * 非告警设备数据保留天数，可通过配置覆盖，默认保留 30 天
     */
    @Value("${itxinfei-eldercare.device-data.retain-days:30}")
    private int retainDays;

    public DeviceDataClearJob(DeviceDataMapper deviceDataMapper) {
        this.deviceDataMapper = deviceDataMapper;
    }

    /**
     * 定时清理过期的非告警设备上报数据
     * 修改点：原实现直接删除全部 status != 2 的数据（无时间条件、无限流），
     * 会造成历史数据被误清空且可能长时间锁表。现改为按保留期分批删除。
     */
    @XxlJob("clearDeviceDataJob")
    public void clearDeviceDataJob() {
        int days = retainDays > 0 ? retainDays : 30;
        LocalDateTime expireTime = LocalDateTime.now().minusDays(days);
        log.info("设备上报数据定时清理开始, 保留天数={}, 过期时间点={}", days, expireTime);

        int total = 0;
        for (int i = 0; i < MAX_LOOP; i++) {
            int deleted;
            try {
                deleted = deviceDataMapper.clearExpiredDeviceData(expireTime, BATCH_SIZE);
            } catch (org.springframework.dao.DataAccessException e) {
                log.error("设备上报数据清理失败, 已删除={}, 过期时间点={}", total, expireTime, e);
                return;
            }
            total += deleted;
            if (deleted < BATCH_SIZE) {
                break;
            }
        }
        log.info("设备上报数据定时清理结束, 共删除 {} 条", total);
    }
}
