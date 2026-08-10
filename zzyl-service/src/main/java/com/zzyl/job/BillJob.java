package com.zzyl.job;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.date.LocalDateTimeUtil;
import com.xxl.job.core.handler.annotation.XxlJob;
import com.zzyl.dto.BillDto;
import com.zzyl.service.BillService;
import com.zzyl.service.ElderService;
import com.zzyl.service.NursingTaskService;
import com.zzyl.vo.retreat.ElderVo;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 账单管理
 * @author itheima
 */
@Slf4j
@Component
public class BillJob {

    @Resource
    BillService billService;

    @Resource
    ElderService elderService;

    @Resource
    private NursingTaskService nursingTaskService;

    /**
     * 生成月度账单和护理任务
     */
    @XxlJob("createMothBillAndTaskJob")
    public void createMothBillAndTaskJob() {
        LocalDateTime now = LocalDateTime.now();
        String format = LocalDateTimeUtil.format(now, "yyyy-MM");
        // 修改点：护理任务的起算时间由 LocalDateTime.now() 改为「当月 1 日 0 点」。
        // 原实现传 now，NursingTaskServiceImpl 会以「任务执行当天」为首个执行日，
        // 只为本月剩余天数派任务；若任务在月中补跑，本月前半月的护理任务全部丢失。
        LocalDateTime monthStart = now.toLocalDate().withDayOfMonth(1).atStartOfDay();
        // 修改点：P2 性能优化——原实现通过 elderService.selectList() 一次性全表载入所有在住老人，
        // 老人数千时内存峰值高且单线程阻塞执行器；现改为分页游标分批处理，降低内存占用。
        final int pageSize = 200;
        int pageNum = 1;
        int success = 0;
        int failed = 0;
        while (true) {
            List<ElderVo> elderVos = elderService.selectListForJob(pageNum, pageSize);
            if (CollUtil.isEmpty(elderVos)) {
                break;
            }
            for (ElderVo elder : elderVos) {
                BillDto billDto = new BillDto();
                billDto.setElderId(elder.getId());
                billDto.setBillMonth(format);
                try {
                    billService.createMonthBill(billDto);
                    nursingTaskService.createMonthTask(elder, now, monthStart);
                    success++;
                } catch (Exception e) {
                    // 修改点：吞异常改为 SLF4J 记录，避免月度账单/护理任务生成失败被静默忽略；
                    // 单个老人失败不影响其余老人继续处理。
                    failed++;
                    log.error("生成月度账单或护理任务失败, elderId={}, billMonth={}", elder.getId(), format, e);
                }
            }
            if (elderVos.size() < pageSize) {
                break;
            }
            pageNum++;
        }
        if (success == 0 && failed == 0) {
            log.info("无在住老人，跳过月度账单与护理任务生成");
        }
        log.info("月度账单与护理任务生成完成, billMonth={}, 成功={}, 失败={}", format, success, failed);
    }
}
