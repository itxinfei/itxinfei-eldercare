package com.xfyl.handler.wechat;

import cn.hutool.core.bean.BeanUtil;
import com.alibaba.fastjson.JSONObject;
import com.xfyl.client.Config;
import com.xfyl.client.Factory;
import com.xfyl.client.response.CloseResponse;
import com.xfyl.client.response.QueryResponse;
import com.xfyl.client.response.RefundResponse;
import com.xfyl.config.WechatPayConfig;
import com.xfyl.constant.SuperConstant;
import com.xfyl.constant.TradingConstant;
import com.xfyl.entity.RefundRecord;
import com.xfyl.entity.Trading;
import com.xfyl.enums.TradingEnum;
import com.xfyl.exception.ProjectException;
import com.xfyl.handler.BeforePayHandler;
import com.xfyl.handler.CommonPayHandler;
import com.xfyl.service.RefundRecordService;
import com.xfyl.service.TradingService;
import com.xfyl.utils.*;
import com.xfyl.vo.RefundRecordVo;
import com.xfyl.vo.TradingVo;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * @ClassName BasicPayHandlerImpl.java
 *  微信交易基础类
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
    WechatPayConfig wechatPayConfig;

    @Override
    public TradingVo queryTrading(TradingVo tradingVo) {
        //1、查询前置处理：检测交易单参数
        Boolean flag = beforePayHandler.checkeQueryTrading(tradingVo);
        if (!flag){
            throw new ProjectException(TradingEnum.CHECK_TRADING_FAIL);
        }
        Trading tradingHandler = tradingService.findTradByTradingOrderNo(tradingVo.getTradingOrderNo());
        // 修改点：本地交易单不存在时直接拦截，原代码后续 tradingHandler.setXxx 会 NPE
        if (EmptyUtil.isNullOrEmpty(tradingHandler)) {
            log.error("查询交易单失败，本地交易单不存在, tradingOrderNo={}", tradingVo.getTradingOrderNo());
            throw new ProjectException(TradingEnum.NATIVE_QUERY_FAIL);
        }
        //2、获得微信客户端
        Config config = wechatPayConfig.config();
        //3、配置如果为空，抛出异常
        if (EmptyUtil.isNullOrEmpty(config)){
            throw new ProjectException(TradingEnum.CONFIG_ERROR);
        }
        //4、指定配置文件
        Factory factory = new Factory();
        factory.setOptions(config);
        //5、调用接口
        try {
            QueryResponse queryResponse = factory.Common()
                .query(String.valueOf(tradingVo.getTradingOrderNo()));
            //6、判断响应是否成功
            boolean success = ResponseChecker.success(queryResponse);
            //7、响应成功，分析交易状态
            if (success&&!EmptyUtil.isNullOrEmpty(queryResponse.getTradeState())){
                //交易单状态【1-待付款,2-付款中,3-付款失败,4-已结算,5-取消订单】
                switch (queryResponse.getTradeState()){
                    case TradingConstant.WECHAT_TRADE_CLOSED:
                        tradingHandler.setTradingState(TradingConstant.TRADE_CLOSED_5);break;
                    case TradingConstant.WECHAT_TRADE_REVOKED:
                        tradingHandler.setTradingState(TradingConstant.TRADE_CLOSED_5);break;
                    case TradingConstant.WECHAT_TRADE_SUCCESS:
                        tradingHandler.setTradingState(TradingConstant.TRADE_SUCCESS_4);break;
                    case TradingConstant.WECHAT_TRADE_REFUND:
                        tradingHandler.setTradingState(TradingConstant.TRADE_SUCCESS_4);break;
                    default:
                        flag = false;break;
                }
                // 修改点：支付成功时必须核对微信返回的实付金额与本地交易单金额。
                // 原实现只认状态不认金额，若下单金额被篡改（如前端改价重新下单同一单号），
                // 系统会把「少付」的订单标记为已结算，直接造成资损。金额不符时不置成功态。
                if (TradingConstant.WECHAT_TRADE_SUCCESS.equals(queryResponse.getTradeState())
                        && !amountMatched(tradingHandler, queryResponse)) {
                    log.error("微信支付金额核对失败，拒绝置为已结算。tradingOrderNo={}, 本地金额={}, 微信返回={}",
                            tradingVo.getTradingOrderNo(), tradingHandler.getTradingAmount(),
                            queryResponse.getAmount() == null ? null : queryResponse.getAmount().getTotal());
                    throw new ProjectException(TradingEnum.NATIVE_QUERY_FAIL);
                }
                //8、修改交易单状态
                if (flag){
                    tradingHandler.setResultCode(queryResponse.getTradeState());
                    tradingHandler.setResultMsg(queryResponse.getTradeStateDesc());
                    tradingHandler.setResultJson(JSONObject.toJSONString(queryResponse));
                    tradingService.saveOrUpdate(tradingHandler);
                    return BeanConv.toBean(tradingHandler,TradingVo.class);
                }else {
//                    log.info("查询微信交易单：{},结果：{}", tradingVo.getTradingOrderNo(),queryResponse.getTradeState());
                }
            }else {
                throw new ProjectException(TradingEnum.NATIVE_QUERY_FAIL);
            }
        } catch (ProjectException e) {
            // 修改点：业务异常（含金额核对失败）原样抛出，避免被下面的 Exception 分支吞掉真实原因
            throw e;
        } catch (Exception e) {
            log.warn("查询微信统一下单失败：{}", ExceptionsUtil.getStackTraceAsString(e));
            throw new ProjectException(TradingEnum.NATIVE_QUERY_FAIL);
        }
        return tradingVo;
    }

    /**
     * 修改点：核对微信返回的订单金额与本地交易单金额是否一致。
     * <p>
     * 微信返回的 amount.total 单位为「分」，本地 tradingAmount 单位为「元」，
     * 比较前需换算。为兼容旧交易单（微信侧未返回金额节点）不做误杀：
     * 金额节点缺失时视为通过，仅记录告警日志。
     *
     * @param trading       本地交易单
     * @param queryResponse 微信查询响应
     * @return true 表示金额一致或无法核对；false 表示金额不一致
     */
    private boolean amountMatched(Trading trading, QueryResponse queryResponse) {
        if (queryResponse.getAmount() == null || queryResponse.getAmount().getTotal() == null) {
            log.warn("微信查询响应未返回金额节点，跳过金额核对。tradingOrderNo={}", trading.getTradingOrderNo());
            return true;
        }
        if (trading.getTradingAmount() == null) {
            log.warn("本地交易单金额为空，跳过金额核对。tradingOrderNo={}", trading.getTradingOrderNo());
            return true;
        }
        // 本地金额（元）换算为分，四舍五入到整数分后比较
        BigDecimal localFen = trading.getTradingAmount()
                .multiply(new BigDecimal("100"))
                .setScale(0, BigDecimal.ROUND_HALF_UP);
        return localFen.compareTo(new BigDecimal(queryResponse.getAmount().getTotal())) == 0;
    }

    @Override
    public TradingVo refundTrading(TradingVo tradingVo) {
        Trading tradingHandler = tradingService.findTradByTradingOrderNo(tradingVo.getTradingOrderNo());
        // 修改点：交易单不存在直接拦截，避免后续 NPE
        if (EmptyUtil.isNullOrEmpty(tradingHandler)) {
            log.error("退款失败，交易单不存在, tradingOrderNo={}", tradingVo.getTradingOrderNo());
            throw new ProjectException(TradingEnum.REFUND_FAIL);
        }
        // 安全校验：交易单必须与已通过归属校验的业务订单绑定一致，
        // 防止传入「自己的 productOrderNo + 他人的 tradingOrderNo」，使归属/锁加在自己订单上、退款却作用于他人交易单（越权退款）
        if (tradingHandler.getProductOrderNo() == null
                || !tradingHandler.getProductOrderNo().equals(tradingVo.getProductOrderNo())) {
            log.error("退款交易单与业务订单不匹配, 入参productOrderNo={}, tradingOrderNo={}, 库中productOrderNo={}",
                    tradingVo.getProductOrderNo(), tradingVo.getTradingOrderNo(), tradingHandler.getProductOrderNo());
            throw new ProjectException(TradingEnum.REFUND_FAIL);
        }
        // 以库中真实数据回填，后续逻辑一律不信任客户端上送的订单/渠道
        tradingVo.setProductOrderNo(tradingHandler.getProductOrderNo());
        tradingVo.setTradingChannel(tradingHandler.getTradingChannel());
        BigDecimal tradingAmount = tradingHandler.getTradingAmount() == null
                ? BigDecimal.ZERO : tradingHandler.getTradingAmount();
        BigDecimal refunded = tradingHandler.getRefund() == null
                ? BigDecimal.ZERO : tradingHandler.getRefund();
        tradingVo.setTradingAmount(tradingAmount);
        tradingVo.setRefund(refunded);
        // 修改点：原代码无条件把退款金额改成订单全额，导致部分退款变成全额退款。
        // 现在只在调用方未指定金额时才默认全额，并校验不得超过可退余额。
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
        // 修改点：退款请求号由「交易单号 + 本次退款金额」稳定派生（原实现每次 UUID 随机）。
        // 微信退款接口按 out_request_no 幂等返回原结果：退住清算等场景在事务内先发起真实退款，
        // 事务回滚后重试时相同 out_request_no 可复用微信侧原退款结果，避免重复退款资损。
        String idempotencyKey = tradingVo.getTradingOrderNo() + "-" + operTionRefund.toPlainString();
        tradingVo.setOutRequestNo(idempotencyKey.hashCode() & 0x7FFFFFFFL);
        //2、退款前置处理：检测交易单参数
        Boolean flag = beforePayHandler.checkeRefundTrading(tradingVo);
        if (!flag){
            throw new ProjectException(TradingEnum.REFUND_FAIL);
        }
        //3、退款前置处理：退款幂等性校验
        beforePayHandler.idempotentRefundTrading(tradingVo);
        //4、获得微信客户端
        Config config = wechatPayConfig.config();
        //5、配置如果为空，抛出异常
        if (EmptyUtil.isNullOrEmpty(config)){
            throw new ProjectException(TradingEnum.CONFIG_ERROR);
        }
        //6、指定配置文件
        Factory factory = new Factory();
        factory.setOptions(config);
        //7、调用接口
        try {
            RefundResponse refundResponse = factory.Common().refund(
                    String.valueOf(tradingVo.getTradingOrderNo()),
                    String.valueOf(tradingVo.getOperTionRefund()),
                    String.valueOf(tradingVo.getOutRequestNo()),
                    String.valueOf(tradingVo.getTradingAmount()));
            boolean success = ResponseChecker.success(refundResponse);
            if (success&&String.valueOf(tradingVo.getTradingOrderNo()).equals(refundResponse.getOutTradeNo())){
                // 修改点：退款受理成功后回写交易单的累计退款金额与退款标识，
                // 原逻辑被整体注释掉，导致同一交易单可被反复全额退款
                tradingHandler.setIsRefund(SuperConstant.YES);
                tradingHandler.setRefund(refunded.add(tradingVo.getOperTionRefund()));
                tradingService.saveOrUpdate(tradingHandler);
                //6、保存退款单信息
                RefundRecord refundRecord = RefundRecord.builder()
                    .enterpriseId(tradingHandler.getEnterpriseId())
                    .refundNo(tradingVo.getOutRequestNo())
                    .refundAmount(tradingVo.getOperTionRefund())
                    .refundCode(refundResponse.getCode())
                    .refundMsg(refundResponse.getMessage())
                    .productOrderNo(tradingHandler.getProductOrderNo())
                    .tradingChannel(tradingHandler.getTradingChannel())
                    .tradingOrderNo(tradingHandler.getTradingOrderNo())
                    .memo(tradingVo.getTradingChannel())
                    .build();
                refundRecord.setCreateTime(LocalDateTime.now());
                refundRecord.setRemark(tradingVo.getTradingChannel());
                refundRecord.setCreateType(tradingVo.getCreateType());
                switch (refundResponse.getStatus()){
                    //退款状态：0-未知错误 1-退款中，2-成功, 3-失败
                    case TradingConstant.WECHAT_REFUND_SUCCESS:
                        refundRecord.setRefundStatus(TradingConstant.REFUND_STATUS_SENDING_1);break;
                    case TradingConstant.WECHAT_REFUND_CLOSED:
                        refundRecord.setRefundStatus(TradingConstant.REFUND_STATUS_CLOSED_3);break;
                    case TradingConstant.WECHAT_REFUND_PROCESSING:
                        refundRecord.setRefundStatus(TradingConstant.REFUND_STATUS_SENDING_1);break;
                    default:
                        refundRecord.setRefundStatus(TradingConstant.REFUND_STATUS_FAIL_0);break;
                }
                refundRecordService.saveOrUpdate(refundRecord);
            }else {
                log.error("网关：微信统一下单退款失败：{},结果：{}", tradingVo.getTradingOrderNo(),
                        JSONObject.toJSONString(refundResponse));
                throw new ProjectException(TradingEnum.REFUND_FAIL);
            }
        } catch (Exception e) {
            log.error("微信统一下单退款失败：{}", ExceptionsUtil.getStackTraceAsString(e));
            throw new ProjectException(TradingEnum.REFUND_FAIL);
        }
        return BeanConv.toBean(tradingHandler,TradingVo.class);
    }

    @Override
    public RefundRecordVo queryRefundTrading(RefundRecordVo refundRecordVo) {
        //1、退款前置处理：检测退款单参数
        Boolean flag = beforePayHandler.checkeQueryRefundTrading(refundRecordVo);
        if (!flag){
            throw new ProjectException(TradingEnum.TRAD_QUERY_REFUND_FAIL);
        }
        RefundRecordVo refundRecordHandler = refundRecordService.findByRefundNo(refundRecordVo.getRefundNo());
        //2、获得微信客户端
        Config config = wechatPayConfig.config();
        //3、配置如果为空，抛出异常
        if (EmptyUtil.isNullOrEmpty(config)){
            throw new ProjectException(TradingEnum.CONFIG_ERROR);
        }
        //4、指定配置文件
        Factory factory = new Factory();
        factory.setOptions(config);
        try {
            RefundResponse refundResponse = factory.Common()
                .queryRefund(String.valueOf(refundRecordVo.getRefundNo()));
            //5、判断响应是否成功
            boolean success = ResponseChecker.success(refundResponse);
            //6、查询出的退款状态
            if (success&&TradingConstant.WECHAT_REFUND_SUCCESS.equals(refundResponse.getStatus())){
                refundRecordHandler.setRefundStatus(TradingConstant.REFUND_STATUS_SUCCESS_2);
                refundRecordHandler.setRefundCode(refundResponse.getCode());
                refundRecordHandler.setRefundMsg(refundResponse.getMessage());
                refundRecordService.saveOrUpdate(BeanConv.toBean(refundRecordHandler,RefundRecord.class));
            }else {
                log.error("网关：查询微信统一下单退款失败：{},结果：{}", refundRecordVo.getTradingOrderNo(),
                        JSONObject.toJSONString(refundResponse));
                throw new ProjectException(TradingEnum.NATIVE_QUERY_REFUND_FAIL);
            }
        } catch (Exception e) {
            log.warn("查询微信统一下单退款失败：{}", ExceptionsUtil.getStackTraceAsString(e));
            throw new ProjectException(TradingEnum.NATIVE_QUERY_REFUND_FAIL);
        }
        return BeanUtil.toBean(refundRecordHandler, RefundRecordVo.class);
    }

    @Override
    public TradingVo closeTrading(TradingVo tradingVo) {
        //1、退款前置处理：检测关闭参数tradingVo
        Boolean flag = beforePayHandler.checkeCloseTrading(tradingVo);
        if (!flag){
            throw new ProjectException(TradingEnum.CLOSE_FAIL);
        }
        Trading tradingHandler = tradingService.findTradByTradingOrderNo(tradingVo.getTradingOrderNo());
        // 修改点：本地交易单不存在时直接拦截，避免后续空指针
        if (EmptyUtil.isNullOrEmpty(tradingHandler)) {
            log.error("退款查询失败，本地交易单不存在, tradingOrderNo={}", tradingVo.getTradingOrderNo());
            throw new ProjectException(TradingEnum.NATIVE_QUERY_FAIL);
        }
        //2、获得微信客户端
        Config config = wechatPayConfig.config();
        //3、配置如果为空，抛出异常
        if (EmptyUtil.isNullOrEmpty(config)){
            throw new ProjectException(TradingEnum.CONFIG_ERROR);
        }
        //4、使用配置
        Factory factory = new Factory();
        factory.setOptions(config);
        try {
            //5、调用三方API关闭订单
            CloseResponse closeResponse = factory.Common()
                    .close(String.valueOf(tradingVo.getTradingOrderNo()));
            //6、关闭订单受理情况
            boolean success = ResponseChecker.success(closeResponse);
            if (success){
                tradingHandler.setTradingState(TradingConstant.TRADE_CLOSED_5);
                tradingService.saveOrUpdate(tradingHandler);
                return BeanConv.toBean(tradingHandler,TradingVo.class);
            }else {
                log.error("网关：微信关闭订单失败：{},结果：{}", tradingVo.getTradingOrderNo(),
                        JSONObject.toJSONString(closeResponse));
                throw  new RuntimeException("网关：微信关闭订单失败!");
            }
        } catch (Exception e) {
            log.warn("微信关闭订单失败：{}", ExceptionsUtil.getStackTraceAsString(e));
            throw  new ProjectException(TradingEnum.CLOSE_FAIL);
        }
    }

    @Override
    public TradingVo downLoadBill(TradingVo tradingVo) {
        throw  new RuntimeException("未支持：微信关下载账单!");
    }
}
