package com.itxinfei.eldercare.service;

import com.itxinfei.eldercare.dto.RetreatClearingBillDto;
import com.itxinfei.eldercare.vo.retreat.RetreatBillVo;

import java.time.LocalDateTime;

/**
 * 退住清算服务。
 * <p>
 * 修改点：从 BillServiceImpl（1200+ 行）中拆分退住清算域（retreatSettlement / retreatClearingBill
 * 及应退/欠费/预交款抵扣等辅助逻辑），独立成 Service，降低上帝类体积、职责单一化。
 * 原 BillService 接口签名与调用方（RetreatServiceImpl 等）保持不变，BillServiceImpl 委托本服务实现。
 */
public interface RetreatSettlementService {

    /**
     * 退住结算查询：应退 + 欠费 + 余额 + 未缴订单
     *
     * @param elderId       老人ID
     * @param localDateTime 退住时间
     * @param status        状态
     * @return 退住结算详情
     */
    RetreatBillVo retreatSettlement(Long elderId, LocalDateTime localDateTime, Integer status);

    /**
     * 退住清算执行：押金转预交款 + 应退转预交款 + 预交款抵扣欠费 + 清理护理任务/绑定
     *
     * @param retreatClearingBillDto 清算参数
     */
    void retreatClearingBill(RetreatClearingBillDto retreatClearingBillDto);

}
