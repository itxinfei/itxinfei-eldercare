package com.itxinfei.eldercare.service;

import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.entity.Balance;
import com.itxinfei.eldercare.vo.BalanceVo;

import java.math.BigDecimal;

/**
* <p>
* balance Service 接口
* </p>
*
* @author itxinfei-eldercare
*/
public interface BalanceService {

    /**
     * 根据老人id查询余额信息
     * @param elderId 老人id
     * @return 余额信息
     */
    Balance selectByElderId(Long elderId);

    /**
     * 保存余额信息
     * @param balance 余额信息
     */
    void save(Balance balance);

    /**
     * 分页查询余额信息
     * @param bedNo 床位号
     * @param elderName 老人姓名
     * @param pageNum 当前页码
     * @param pageSize 每页显示数量
     * @return 分页结果
     */
    PageResponse<BalanceVo> page(String bedNo, String elderName, Integer pageNum, Integer pageSize);


    /**
     * 扣除余额
     * @param elderId
     * @param deductions
     */
    void close(Long elderId, BigDecimal deductions);

    /**
     * 原子增减预交款余额（SQL 级别加减，避免并发读-改-写丢失更新）。
     * amount 为正表示充值，为负表示扣减。
     * @param elderId 老人id
     * @param amount 增减金额（可正可负）
     */
    void incrementPrepaid(Long elderId, BigDecimal amount);

}

