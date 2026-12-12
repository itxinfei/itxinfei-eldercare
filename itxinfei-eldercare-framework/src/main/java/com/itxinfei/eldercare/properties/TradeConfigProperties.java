package com.itxinfei.eldercare.properties;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * 交易/支付相关配置。
 * <p>
 * 修改点：新增企业号（商户号）配置——原 OrderJob/BillServiceImpl/OrderServiceImpl
 * 三处硬编码 1561414331L，商户号变更需改代码；现收敛为配置项，可通过环境变量覆盖。
 */
@Data
@Configuration
@ConfigurationProperties(prefix = "itxinfei-eldercare.framework.trade")
public class TradeConfigProperties {

    /**
     * 企业号（微信支付商户号），默认值与历史硬编码保持一致
     */
    private Long enterpriseId = 1561414331L;

}
