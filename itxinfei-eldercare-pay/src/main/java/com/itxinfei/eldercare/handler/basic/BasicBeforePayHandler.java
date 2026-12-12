package com.itxinfei.eldercare.handler.basic;

import com.itxinfei.eldercare.constant.TradingConstant;
import com.itxinfei.eldercare.entity.RefundRecord;
import com.itxinfei.eldercare.entity.Trading;
import com.itxinfei.eldercare.enums.TradingEnum;
import com.itxinfei.eldercare.exception.ProjectException;
import com.itxinfei.eldercare.handler.BeforePayHandler;
import com.itxinfei.eldercare.service.RefundRecordService;
import com.itxinfei.eldercare.service.TradingService;
import com.itxinfei.eldercare.utils.EmptyUtil;
import com.itxinfei.eldercare.utils.UUID;
import com.itxinfei.eldercare.vo.RefundRecordVo;
import com.itxinfei.eldercare.vo.TradingVo;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * @ClassName BeforePayHandlerImpl.java
 *  阿里交易前置处理接口实现
 */
@Component("beforePayHandler")
public class BasicBeforePayHandler implements BeforePayHandler {

    @Autowired
    TradingService tradingService;

    @Autowired
    RefundRecordService refundRecordService;


    @Override
    public void idempotentCreateTrading(TradingVo tradingVo) throws ProjectException {
        //查询当前订单对应的最近交易单
        Trading trading = tradingService.findTradByProductOrderNo(tradingVo.getProductOrderNo(), tradingVo.getTradingType());
        //交易单为空：之前未对此订单做过支付
        if (EmptyUtil.isNullOrEmpty(trading)) {
            tradingVo.setTradingOrderNo(UUID.getSecureRandom().nextLong());
            return;
        }
        //交易单不为空：判定交易单状态
        if (trading.getTradingState().equals(TradingConstant.TRADE_SUCCESS_4)){
            throw new ProjectException(TradingEnum.TRADING_STATE_SUCCEED);
        }else if (trading.getTradingState().equals(TradingConstant.TRADE_WAIT_BUYER_PAY_1)){
            throw new ProjectException(TradingEnum.TRADING_STATE_PAYING);
        }else if (trading.getTradingState().equals(TradingConstant.TRADE_CLOSED_5)){
            tradingVo.setTradingOrderNo(UUID.getSecureRandom().nextLong());
        }else{
            throw new ProjectException(TradingEnum.PAYING_TRADING_FAIL);
        }
    }

    @Override
    public void idempotentRefundTrading(TradingVo tradingVo) {
        //查询交易单是否为以结算订单
        Trading trading = tradingService.findTradByTradingOrderNo(tradingVo.getTradingOrderNo());
        //交易单不存在，或者不为已结算状态：抛出退款失败异常
        if (EmptyUtil.isNullOrEmpty(trading)|| !TradingConstant.TRADE_SUCCESS_4.equals(trading.getTradingState())){
            throw new ProjectException(TradingEnum.REFUND_FAIL);
        }
        // 绑定校验（双重保险）：交易单所属业务订单须与入参一致，防止越权退款
        if (trading.getProductOrderNo() == null
                || !trading.getProductOrderNo().equals(tradingVo.getProductOrderNo())) {
            throw new ProjectException(TradingEnum.REFUND_FAIL);
        }
        tradingVo.setTradingOrderNo(trading.getTradingOrderNo());
        tradingVo.setId(trading.getId());
        // 修改点：不再把原单金额(tradingAmount)覆写为本次退款额(operTionRefund)，
        // 否则部分退款报文 amount.total 与微信侧原单金额不符必被拒（仅全额退款可用）。
        // 查询是否有退款中的退款记录（按库中真实业务单号）
        RefundRecord refundRecord = refundRecordService
                .findRefundRecordByProductOrderNoAndSending(trading.getProductOrderNo());
        if (!EmptyUtil.isNullOrEmpty(refundRecord)){
            throw new ProjectException(TradingEnum.REFUND_FAIL);
        }
    }

    @Override
    public Boolean checkeCreateTrading(TradingVo tradingVo) {
        Boolean flag =null;
        //订单为空
        if (EmptyUtil.isNullOrEmpty(tradingVo)) {
            flag = false;
        }else if (EmptyUtil.isNullOrEmpty(tradingVo.getOpenId())){
            flag = false;
        //订单号为空
        }else if (EmptyUtil.isNullOrEmpty(tradingVo.getProductOrderNo())){
            flag = false;
        }else if (EmptyUtil.isNullOrEmpty(tradingVo.getTradingAmount())){
            flag = false;
        }else {
            flag = true;
        }
        return flag;
    }

    @Override
    public Boolean checkeQueryTrading(TradingVo tradingVo) {
        Boolean flag =null;
        //订单为空
        if (EmptyUtil.isNullOrEmpty(tradingVo)) {
            flag = false;
        //企业号为空
        }else if (EmptyUtil.isNullOrEmpty(tradingVo.getEnterpriseId())){
            flag = false;
         //交易号为空
        }else if (EmptyUtil.isNullOrEmpty(tradingVo.getTradingOrderNo())){
            flag = false;
        }else {
            flag = true;
        }
        return flag;
    }

    @Override
    public Boolean checkeRefundTrading(TradingVo tradingVo) {

        Boolean flag =null;
        //订单为空
        if (EmptyUtil.isNullOrEmpty(tradingVo)) {
            flag = false;
//        //企业号为空
//        }else if (EmptyUtil.isNullOrEmpty(tradingVo.getEnterpriseId())){
//            flag = false;
        //交易号为空
        }else if (EmptyUtil.isNullOrEmpty(tradingVo.getTradingOrderNo())){
            flag = false;
         //退款请求号为空
        }else if (EmptyUtil.isNullOrEmpty(tradingVo.getOutRequestNo())){
            flag = false;
        //当前退款金额为空
        }else if (EmptyUtil.isNullOrEmpty(tradingVo.getOperTionRefund())){
            flag = false;
        //退款总金额不可超剩余实付总金额
        }else if (tradingVo.getOperTionRefund().compareTo(tradingVo.getTradingAmount()) > 0){
            flag = false;
        }else {
            flag = true;
        }

        return flag;
    }

    @Override
    public Boolean checkeQueryRefundTrading(RefundRecordVo refundRecordVo) {
        Boolean flag =null;
        //订单为空
        if (EmptyUtil.isNullOrEmpty(refundRecordVo)) {
            flag = false;
        //企业号为空
        }else if (EmptyUtil.isNullOrEmpty(refundRecordVo.getEnterpriseId())){
            flag = false;
        //交易号为空
        }else if (EmptyUtil.isNullOrEmpty(refundRecordVo.getTradingOrderNo())){
            flag = false;
         //退款请求号为空
        }else if (EmptyUtil.isNullOrEmpty(refundRecordVo.getRefundNo())){
            flag = false;
        }else {
            flag = true;
        }
        return flag;
    }

    @Override
    public Boolean checkeCloseTrading(TradingVo tradingVo) {
        Boolean flag =null;
        //订单为空
        if (EmptyUtil.isNullOrEmpty(tradingVo)) {
            flag = false;
        //企业号为空
        }else if (EmptyUtil.isNullOrEmpty(tradingVo.getEnterpriseId())){
            flag = false;
        //交易号为空
        }else if (EmptyUtil.isNullOrEmpty(tradingVo.getTradingOrderNo())){
            flag = false;
        }else {
            flag = true;
        }
        return flag;
    }

    @Override
    public Boolean checkeDownLoadBill(TradingVo tradingVo) {
        Boolean flag =null;
        //订单为空
        if (EmptyUtil.isNullOrEmpty(tradingVo)) {
            flag = false;
        //企业号为空
        }else if (EmptyUtil.isNullOrEmpty(tradingVo.getEnterpriseId())){
            flag = false;
        //账单日期
        }else if (EmptyUtil.isNullOrEmpty(tradingVo.getBillDate())){
            flag = false;
        //账单账单类型
        }else if (EmptyUtil.isNullOrEmpty(tradingVo.getBillType())){
            flag = false;
        }else {
            flag = true;
        }
        return flag;
    }
}
