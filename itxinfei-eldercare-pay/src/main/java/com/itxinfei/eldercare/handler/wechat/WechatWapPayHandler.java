package com.itxinfei.eldercare.handler.wechat;

import cn.hutool.core.util.StrUtil;
import com.alibaba.fastjson.JSONObject;
import com.itxinfei.eldercare.client.TradeCenterClient;
import com.itxinfei.eldercare.config.WechatPayProperties;
import com.itxinfei.eldercare.constant.SuperConstant;
import com.itxinfei.eldercare.constant.TradingConstant;
import com.itxinfei.eldercare.entity.Trading;
import com.itxinfei.eldercare.enums.TradingEnum;
import com.itxinfei.eldercare.exception.ProjectException;
import com.itxinfei.eldercare.handler.WapPayHandler;
import com.itxinfei.eldercare.utils.BeanConv;
import com.itxinfei.eldercare.utils.EmptyUtil;
import com.itxinfei.eldercare.utils.ExceptionsUtil;
import com.itxinfei.eldercare.vo.TradingVo;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * 小程序/JSAPI 支付（支付中心版）。
 * <p>
 * 调起支付所需的 timeStamp/nonceStr/package/paySign 由支付中心用商户私钥生成，
 * 本类不再持有商户证书，也不解析 PEM。
 */
@Slf4j
@Component
public class WechatWapPayHandler extends WechatCommonPayHandler implements WapPayHandler {

    @Autowired
    TradeCenterClient tradeCenterClient;

    @Autowired
    WechatPayProperties wechatPayProperties;

    @Override
    public TradingVo wapTrading(TradingVo tradingVo) {
        Boolean flag = beforePayHandler.checkeCreateTrading(tradingVo);
        if (!flag) {
            throw new ProjectException(TradingEnum.CHECK_TRADING_FAIL);
        }
        beforePayHandler.idempotentCreateTrading(tradingVo);

        Long enterpriseId = resolveEnterpriseId();
        try {
            JSONObject result = tradeCenterClient.createJsapi(tradingVo, enterpriseId);
            Long tradingOrderNo = result.getLong("tradingOrderNo");
            String placeOrderJson = result.getString("placeOrderJson");
            if (tradingOrderNo == null || EmptyUtil.isNullOrEmpty(placeOrderJson)) {
                log.error("支付中心 JSAPI 下单返回不完整：{}", result.toJSONString());
                throw new ProjectException(TradingEnum.NATIVE_PAY_FAIL);
            }
            // 统一使用支付中心生成的交易单号，保证后续查单、退款、回调路由一致
            tradingVo.setTradingOrderNo(tradingOrderNo);
            tradingVo.setEnterpriseId(enterpriseId);
            tradingVo.setPlaceOrderCode(result.getString("placeOrderCode"));
            tradingVo.setPlaceOrderMsg(result.getString("placeOrderMsg"));
            tradingVo.setPlaceOrderJson(placeOrderJson);
            tradingVo.setIsRefund(SuperConstant.NO);
            tradingVo.setTradingState(TradingConstant.TRADE_WAIT_BUYER_PAY_1);

            Trading trading = BeanConv.toBean(tradingVo, Trading.class);
            trading.setTradingChannel("微信支付");
            tradingService.saveOrUpdate(trading);
            return BeanConv.toBean(trading, TradingVo.class);
        } catch (ProjectException e) {
            throw e;
        } catch (Exception e) {
            log.error("支付中心 JSAPI 下单失败：{}", ExceptionsUtil.getStackTraceAsString(e));
            throw new ProjectException(TradingEnum.NATIVE_PAY_FAIL);
        }
    }

    /**
     * 支付中心的 enterpriseId 就是微信商户号，配置缺失时直接拒绝下单，避免带着空商户号请求。
     */
    private Long resolveEnterpriseId() {
        String mchId = wechatPayProperties.getMchId();
        if (StrUtil.isBlank(mchId) || !mchId.chars().allMatch(Character::isDigit)) {
            log.error("微信商户号未配置或非数字，mchId={}", mchId);
            throw new ProjectException(TradingEnum.CONFIG_EMPTY);
        }
        return Long.valueOf(mchId);
    }
}
