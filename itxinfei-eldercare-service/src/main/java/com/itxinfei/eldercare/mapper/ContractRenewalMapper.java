package com.itxinfei.eldercare.mapper;

import com.github.pagehelper.Page;
import com.itxinfei.eldercare.entity.Contract;
import com.itxinfei.eldercare.entity.ContractRenewal;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.util.List;

/**
 * 合同续签单 Mapper（FR-3.20.02）
 *
 * @author itxinfei-eldercare
 */
@Mapper
public interface ContractRenewalMapper {

    Page<ContractRenewal> selectPage(ContractRenewal query);

    /**
     * 待确认列表（status=0）
     */
    Page<ContractRenewal> selectPending(ContractRenewal query);

    ContractRenewal selectById(@Param("id") Long id);

    /**
     * 指定合同是否存在未处理（0 待确认）续签单，用于扫描幂等
     */
    int countPendingByContractId(@Param("contractId") Long contractId);

    int insert(ContractRenewal entity);

    /**
     * 确认 / 关闭：仅 status=0 可迁移（CAS），返回影响行数
     */
    int updateStatus(@Param("id") Long id,
                     @Param("status") Integer status,
                     @Param("remark") String remark,
                     @Param("updateBy") Long updateBy);

    int deleteByIds(@Param("ids") Long[] ids);

    /**
     * 扫描候选合同：生效中（status=1）且到期日落在 [today, today + advanceDays] 窗口内。
     * 已过期（end_time &lt; today）合同不生成续签单——其状态由合同状态任务推进，建议值待 Q-184 确认。
     */
    List<Contract> selectRenewableContracts(@Param("deadline") LocalDate deadline,
                                            @Param("today") LocalDate today);
}
