package com.itxinfei.eldercare.service.impl;

import cn.hutool.core.bean.BeanUtil;
import com.itxinfei.eldercare.base.ResponseResult;
import com.itxinfei.eldercare.dto.RefundVoucherDto;
import com.itxinfei.eldercare.entity.Balance;
import com.itxinfei.eldercare.entity.Retreat;
import com.itxinfei.eldercare.entity.RetreatBill;
import com.itxinfei.eldercare.exception.BaseException;
import com.itxinfei.eldercare.mapper.BillMapper;
import com.itxinfei.eldercare.mapper.RetreatBillMapper;
import com.itxinfei.eldercare.mapper.RetreatMapper;
import com.itxinfei.eldercare.service.BalanceService;
import com.itxinfei.eldercare.service.RetreatBillService;
import com.itxinfei.eldercare.utils.UserThreadLocal;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Slf4j
@Service
public class RetreatBillServiceImpl implements RetreatBillService {

    @Autowired
    private RetreatBillMapper retreatBillMapper;

    @Autowired
    private RetreatMapper retreatMapper;

    @Autowired
    private BalanceService balanceService;

    @Autowired
    private BillMapper billMapper;

    /**
     * 上传退款凭证
     * @param refundVoucherDto
     * @return
     */
    @Override
    public ResponseResult uploadRefundVoucher(RefundVoucherDto refundVoucherDto) {

        Retreat retreat = retreatMapper.getRetreatByCode(refundVoucherDto.getRetreatCode());
        if(retreat == null){
            throw new BaseException("退住单不存在");
        }

        // 欠费未结清拦截：退住清算后若仍存在未支付账单，说明预缴款不足以抵扣欠费，
        // 此时应先安排补缴，而非上传退款凭证。与前端「无欠费方可上传」的按钮限制口径一致，
        // 此处服务端兜底，防止绕过页面直接调接口。
        int unpaidCount = billMapper.countUnpaidByElderId(retreat.getElderId());
        if (unpaidCount > 0) {
            throw new BaseException("欠费账单尚未结清，不能上传退款凭证");
        }

        RetreatBill retreatBill = new RetreatBill();
        retreatBill.setRetreatId(retreat.getId());
        // 仅复制退款渠道、凭证URL、备注等非金额字段
        BeanUtil.copyProperties(refundVoucherDto,retreatBill);
        retreatBill.setElderId(retreat.getElderId());

        // 退款金额以服务端余额为准重算，覆盖前端传入值：原实现把前端可控的 refundAmount
        // 经 BeanUtil 直接落库，抓包即可篡改（调大将在最终关账时阻断退住，调小造成账实不符）。
        // 时点说明：退住清算已把押金、月度应退全部转入预缴款，并用预缴款抵扣了欠费，
        // 故此刻剩余预缴款 prepaidBalance 即唯一应退金额（前端 computed 误加 arrearsAmount，
        // 服务端不再沿用该错误口径）。
        Balance balance = balanceService.selectByElderId(retreat.getElderId());
        BigDecimal serverRefundAmount = (balance == null || balance.getPrepaidBalance() == null)
                ? BigDecimal.ZERO : balance.getPrepaidBalance();
        if (refundVoucherDto.getRefundAmount() != null
                && refundVoucherDto.getRefundAmount().compareTo(serverRefundAmount) != 0) {
            log.warn("退款金额前端传入值与服务端重算值不一致，已以服务端值为准。retreatCode={}, elderId={}, clientAmount={}, serverAmount={}",
                    retreat.getRetreatCode(), retreat.getElderId(),
                    refundVoucherDto.getRefundAmount(), serverRefundAmount);
        }
        retreatBill.setRefundAmount(serverRefundAmount);

        retreatBill.setCreateTime(LocalDateTime.now());
        // 管理后台结算员操作，记录管理端登录用户（原取家属端 ThreadLocal，管理端操作时为 null）
        retreatBill.setCreateBy(UserThreadLocal.getMgtUserId());

        retreatBillMapper.update(retreatBill);

        return ResponseResult.success();
    }

    /**
     * 查询退住账单数据
     * @param retreatId
     * @return
     */
    @Override
    public ResponseResult getRetreatBill(Long retreatId) {
        RetreatBill retreatBill = retreatBillMapper.selectByRetreatId(retreatId);
        return ResponseResult.success(retreatBill);
    }
}
