package com.itxinfei.eldercare.handler.wechat;

import cn.hutool.core.bean.BeanUtil;
import com.alibaba.fastjson.JSONObject;
import com.itxinfei.eldercare.client.TradeCenterClient;
import com.itxinfei.eldercare.constant.SuperConstant;
import com.itxinfei.eldercare.entity.RefundRecord;
import com.itxinfei.eldercare.entity.Trading;
import com.itxinfei.eldercare.enums.TradingEnum;
import com.itxinfei.eldercare.exception.ProjectException;
import com.itxinfei.eldercare.handler.BeforePayHandler;
import com.itxinfei.eldercare.handler.CommonPayHandler;
import com.itxinfei.eldercare.service.RefundRecordService;
import com.itxinfei.eldercare.service.TradingService;
import com.itxinfei.eldercare.utils.BeanConv;
import com.itxinfei.eldercare.utils.EmptyUtil;
import com.itxinfei.eldercare.utils.ExceptionsUtil;
import com.itxinfei.eldercare.vo.RefundRecordVo;
import com.itxinfei.eldercare.vo.TradingVo;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 微信交易基础类（支付中心版）。
 * <p>
 * 渠道 SDK、商户证书、验签、回调全部下沉到支付中心（itxinfei-housekeeping-trade），
 * 本类只负责：参数校验、调用支付中心、维护本地交易/退款台账。
 */
@Service
@Slf4j
public class WechatCommonPayHandler implements CommonPayHandler {

    @Autowired
    TradingService tradingService;

    @Autowired
    RefundRecordService refundRecordService;

    @Autowired
    BeforePayHandler beforePayHandler;

    @Autowired
    TradeCenterClient tradeCenterClient;

    @Override
    public TradingVo queryTrading(TradingVo tradingVo) {
        Boolean flag = beforePayHandler.checkeQueryTrading(tradingVo);
        if (!flag) {
            throw new ProjectException(TradingEnum.CHECK_TRADING_FAIL);
        }
        Trading tradingHandler = tradingService.findTradByTradingOrderNo(tradingVo.getTradingOrderNo());
        if (EmptyUtil.isNullOrEmpty(tradingHandler)) {
            log.error("查询交易单失败，本地交易单不存在, tradingOrderNo={}", tradingVo.getTradingOrderNo());
            throw new ProjectException(TradingEnum.NATIVE_QUERY_FAIL);
        }
        try {
            JSONObject result = tradeCenterClient.queryTrading(tradingVo.getTradingOrderNo());
            Integer state = result.getInteger("tradingState");
            if (state == null) {
                throw new ProjectException(TradingEnum.NATIVE_QUERY_FAIL);
            }
            // 支付成功时核对金额：支付中心金额单位为元，与本地交易单直接比较；缺失金额节点时跳过（兼容历史单）
            BigDecimal remoteAmount = result.getBigDecimal("tradingAmount");
            if (state == 4 && remoteAmount != null && tradingHandler.getTradingAmount() != null
                    && remoteAmount.compareTo(tradingHandler.getTradingAmount()) != 0) {
                log.error("支付金额核对失败，拒绝置为已结算。tradingOrderNo={}, 本地={}, 支付中心={}",
                        tradingVo.getTradingOrderNo(), tradingHandler.getTradingAmount(), remoteAmount);
                throw new ProjectException(TradingEnum.NATIVE_QUERY_FAIL);
            }
            tradingHandler.setTradingState(state);
            tradingHandler.setResultCode(result.getString("placeOrderCode"));
            tradingHandler.setResultMsg(result.getString("transactionId"));
            tradingHandler.setResultJson(result.toJSONString());
            tradingService.saveOrUpdate(tradingHandler);
            return BeanConv.toBean(tradingHandler, TradingVo.class);
        } catch (ProjectException e) {
            throw e;
        } catch (Exception e) {
            log.warn("调用支付中心查单失败：{}", ExceptionsUtil.getStackTraceAsString(e));
            throw new ProjectException(TradingEnum.NATIVE_QUERY_FAIL);
        }
    }

    @Override
    public TradingVo refundTrading(TradingVo tradingVo) {
        Trading tradingHandler = tradingService.findTradByTradingOrderNo(tradingVo.getTradingOrderNo());
        if (EmptyUtil.isNullOrEmpty(tradingHandler)) {
            log.error("退款失败，交易单不存在, tradingOrderNo={}", tradingVo.getTradingOrderNo());
            throw new ProjectException(TradingEnum.REFUND_FAIL);
        }
        // 防越权：交易单必须与业务订单一致，渠道与金额一律以库中数据为准
        if (tradingHandler.getProductOrderNo() == null
                || !tradingHandler.getProductOrderNo().equals(tradingVo.getProductOrderNo())) {
            log.error("退款交易单与业务订单不匹配, 入参productOrderNo={}, tradingOrderNo={}, 库中productOrderNo={}",
                    tradingVo.getProductOrderNo(), tradingVo.getTradingOrderNo(), tradingHandler.getProductOrderNo());
            throw new ProjectException(TradingEnum.REFUND_FAIL);
        }
        tradingVo.setProductOrderNo(tradingHandler.getProductOrderNo());
        tradingVo.setTradingChannel(tradingHandler.getTradingChannel());
        BigDecimal tradingAmount = tradingHandler.getTradingAmount() == null
                ? BigDecimal.ZERO : tradingHandler.getTradingAmount();
        BigDecimal refunded = tradingHandler.getRefund() == null
                ? BigDecimal.ZERO : tradingHandler.getRefund();
        tradingVo.setTradingAmount(tradingAmount);
        tradingVo.setRefund(refunded);
        BigDecimal operTionRefund = tradingVo.getOperTionRefund();
        if (operTionRefund == null || operTionRefund.compareTo(BigDecimal.ZERO) <= 0) {
            operTionRefund = tradingAmount.subtract(refunded);
        }
        if (operTionRefund.compareTo(tradingAmount.subtract(refunded)) > 0) {
            log.error("退款金额超过可退余额, tradingOrderNo={}, 申请={}, 可退={}",
                    tradingVo.getTradingOrderNo(), operTionRefund, tradingAmount.subtract(refunded));
            throw new ProjectException(TradingEnum.REFUND_FAIL);
        }
        tradingVo.setOperTionRefund(operTionRefund);
        String idempotencyKey = tradingVo.getTradingOrderNo() + "-" + operTionRefund.toPlainString();
        tradingVo.setOutRequestNo(idempotencyKey.hashCode() & 0x7FFFFFFFL);
        Boolean flag = beforePayHandler.checkeRefundTrading(tradingVo);
        if (!flag) {
            throw new ProjectException(TradingEnum.REFUND_FAIL);
        }
        beforePayHandler.idempotentRefundTrading(tradingVo);
        try {
            JSONObject result = tradeCenterClient.refund(tradingVo.getTradingOrderNo(), operTionRefund);
            tradingHandler.setIsRefund(SuperConstant.YES);
            tradingHandler.setRefund(refunded.add(operTionRefund));
            tradingService.saveOrUpdate(tradingHandler);

            Long refundNo = result.getLong("refundNo");
            if (refundNo == null) {
                refundNo = tradingVo.getOutRequestNo();
            }
            Integer refundStatus = result.getInteger("refundStatus");
            RefundRecord refundRecord = RefundRecord.builder()
                    .enterpriseId(tradingHandler.getEnterpriseId())
                    .refundNo(refundNo)
                    .refundAmount(operTionRefund)
                    .refundCode(result.getString("refundCode"))
                    .refundMsg(result.getString("refundMsg"))
                    .productOrderNo(tradingHandler.getProductOrderNo())
                    .tradingChannel(tradingHandler.getTradingChannel())
                    .tradingOrderNo(tradingHandler.getTradingOrderNo())
                    .memo(tradingVo.getTradingChannel())
                    .build();
            refundRecord.setCreateTime(LocalDateTime.now());
            refundRecord.setRemark(tradingVo.getTradingChannel());
            refundRecord.setCreateType(tradingVo.getCreateType());
            // 支付中心退款状态：1 退款中 / 2 成功 / 3 失败
            if (refundStatus != null && refundStatus == 2) {
                refundRecord.setRefundStatus(com.itxinfei.eldercare.constant.TradingConstant.REFUND_STATUS_SUCCESS_2);
            } else if (refundStatus != null && refundStatus == 3) {
                refundRecord.setRefundStatus(com.itxinfei.eldercare.constant.TradingConstant.REFUND_STATUS_FAIL_0);
            } else {
                refundRecord.setRefundStatus(com.itxinfei.eldercare.constant.TradingConstant.REFUND_STATUS_SENDING_1);
            }
            refundRecordService.saveOrUpdate(refundRecord);
        } catch (ProjectException e) {
            throw e;
        } catch (Exception e) {
            log.error("支付中心退款失败：{}", ExceptionsUtil.getStackTraceAsString(e));
            throw new ProjectException(TradingEnum.REFUND_FAIL);
        }
        return BeanConv.toBean(tradingHandler, TradingVo.class);
    }

    @Override
    public RefundRecordVo queryRefundTrading(RefundRecordVo refundRecordVo) {
        Boolean flag = beforePayHandler.checkeQueryRefundTrading(refundRecordVo);
        if (!flag) {
            throw new ProjectException(TradingEnum.TRAD_QUERY_REFUND_FAIL);
        }
        // 退款结果与状态由支付中心回调驱动并回写本地退款单，这里直接读台账，不再直连渠道查询
        RefundRecordVo refundRecordHandler = refundRecordService.findByRefundNo(refundRecordVo.getRefundNo());
        if (EmptyUtil.isNullOrEmpty(refundRecordHandler)) {
            throw new ProjectException(TradingEnum.NATIVE_QUERY_REFUND_FAIL);
        }
        return refundRecordHandler;
    }

    @Override
    public TradingVo closeTrading(TradingVo tradingVo) {
        Boolean flag = beforePayHandler.checkeCloseTrading(tradingVo);
        if (!flag) {
            throw new ProjectException(TradingEnum.CLOSE_FAIL);
        }
        Trading tradingHandler = tradingService.findTradByTradingOrderNo(tradingVo.getTradingOrderNo());
        if (EmptyUtil.isNullOrEmpty(tradingHandler)) {
            log.error("关闭交易失败，本地交易单不存在, tradingOrderNo={}", tradingVo.getTradingOrderNo());
            throw new ProjectException(TradingEnum.NATIVE_QUERY_FAIL);
        }
        // 支付中心暂未开放内部关单接口，先关闭本地台账；渠道侧关单由支付中心超时自动处理
        tradingHandler.setTradingState(com.itxinfei.eldercare.constant.TradingConstant.TRADE_CLOSED_5);
        tradingService.saveOrUpdate(tradingHandler);
        log.warn("已关闭本地交易单 {}，渠道侧关单待支付中心提供内部接口", tradingVo.getTradingOrderNo());
        return BeanConv.toBean(tradingHandler, TradingVo.class);
    }

    @Override
    public TradingVo downLoadBill(TradingVo tradingVo) {
        throw new RuntimeException("未支持：微信关下载账单!");
    }
}
