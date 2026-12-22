package com.itxinfei.eldercare.client;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 支付中心（itxinfei-housekeeping-trade）连接配置。
 * <p>
 * 业务项目不再自行对接微信/支付宝渠道，统一调用支付中心下单、退款、查单，
 * 渠道证书、验签、回调、退款回调全部由支付中心维护。
 */
@Data
@ConfigurationProperties(prefix = "itxinfei-eldercare.framework.trade.center")
public class TradeCenterProperties {

    /** 支付中心地址，例如 http://127.0.0.1:11505/trade */
    private String baseUrl = "http://127.0.0.1:11505/trade";

    /** 业务应用标识，支付中心按此归集订单来源 */
    private String productAppId = "itxinfei-eldercare.app";

    /** 调用超时，毫秒 */
    private int timeoutMillis = 15000;
}
