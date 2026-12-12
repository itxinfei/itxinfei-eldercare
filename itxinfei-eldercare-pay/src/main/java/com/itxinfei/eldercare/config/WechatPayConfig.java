package com.itxinfei.eldercare.config;

import com.itxinfei.eldercare.client.TradeCenterProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * 支付配置入口。
 * <p>
 * 商户号、appId 等仍由 {@link WechatPayProperties} 承载（支付中心用作 enterpriseId）；
 * 渠道私钥、证书、验签参数已全部迁到支付中心，本模块不再持有。
 */
@Configuration
@EnableConfigurationProperties({WechatPayProperties.class, TradeCenterProperties.class})
public class WechatPayConfig {
}
