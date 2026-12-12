package com.itxinfei.eldercare.job;

import cn.hutool.core.collection.CollUtil;
import com.xxl.job.core.context.XxlJobHelper;
import com.xxl.job.core.handler.annotation.XxlJob;
import com.itxinfei.eldercare.entity.Contract;
import com.itxinfei.eldercare.enums.ContractStatusEnum;
import com.itxinfei.eldercare.service.ContractService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import jakarta.annotation.Resource;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 合同管理
 * @author itxinfei-eldercare
 */
@Slf4j
@Component
public class ContractJob {

    @Resource
    ContractService contractService;

    /**
     * 合同状态更新
     * 修改点：由 @Scheduled(cron="0 0 * * * *") 迁移到 @XxlJob——与其他 Job（BillJob/TradeJob 等）
     * 统一使用 xxl-job 调度体系，cron 由 xxl-job-admin 配置，失败可由调度中心告警，避免框架混用。
     */
    @XxlJob("contractJob")
    public void contractJob() {

        List<Contract> contractList = contractService.listAllContracts();
        if (CollUtil.isNotEmpty(contractList)) {
            List<Contract> updateList = new ArrayList<>();
            List<Contract> effUpdateList = new ArrayList<>();
            LocalDateTime now = LocalDateTime.now();
            for (Contract contract : contractList) {
                // UN_EFFECTIVE(3) 语义为「已失效」（退住/解约终止），属于终态，不再参与状态推进
                if (ContractStatusEnum.UN_EFFECTIVE.getOrdinal().equals(contract.getStatus())) {
                    continue;
                }
                // 修改点1：补空值防御，起止时间缺失的脏数据不再让整个任务抛异常中断。
                if (contract.getStartTime() == null || contract.getEndTime() == null) {
                    log.warn("合同起止时间为空，跳过状态推进。contractId={}", contract.getId());
                    continue;
                }
                if (contract.getEndTime().isBefore(now)) {
                    // 已过期且状态尚未标记为过期
                    if (!ContractStatusEnum.EXPIRED.getOrdinal().equals(contract.getStatus())) {
                        contract.setStatus(ContractStatusEnum.EXPIRED.getOrdinal());
                        updateList.add(contract);
                    }
                } else if (!contract.getStartTime().isAfter(now)) {
                    // 已到生效时间且尚未过期，状态尚未标记为生效
                    if (!ContractStatusEnum.EFFECTIVE.getOrdinal().equals(contract.getStatus())) {
                        contract.setStatus(ContractStatusEnum.EFFECTIVE.getOrdinal());
                        effUpdateList.add(contract);
                    }
                }
            }
            if (CollUtil.isNotEmpty(updateList)) {
                contractService.updateBatchById(updateList);
            }
            // 修改点2：原条件误写为 CollUtil.isNotEmpty(updateList)，
            // 导致「只有存在过期合同时，生效合同才会被更新」，且 effUpdateList 为空时
            // 仍会调用批量更新。现改为判断 effUpdateList 自身。
            if (CollUtil.isNotEmpty(effUpdateList)) {
                contractService.updateBatchById(effUpdateList);
            }
            log.info("合同状态推进完成，置为过期 {} 条，置为生效 {} 条", updateList.size(), effUpdateList.size());
        }


    }

}
