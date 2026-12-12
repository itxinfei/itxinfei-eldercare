package com.itxinfei.eldercare.client.response;

import com.alibaba.fastjson.annotation.JSONField;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * @ClassName QueryResponse.java
 *  统一收单线下交易查询返回
 */
@Data
@NoArgsConstructor
public class QueryResponse extends BasicResponse{

    //商户订单号
    @JSONField(name="out_trade_no")
    private String outTradeNo;

    //交易状态:SUCCESS：支付成功，REFUND：转入退款，NOTPAY：未支付，CLOSED：已关闭，REVOKED：已撤销（仅付款码支付会返回）
    //USERPAYING：用户支付中（仅付款码支付会返回），PAYERROR：支付失败（仅付款码支付会返回）
    @JSONField(name="trade_state")
    private String tradeState;

    //交易状态描述
    @JSONField(name="trade_state_desc")
    private String tradeStateDesc;

    /**
     * 修改点：新增订单金额节点，用于支付成功后核对实付金额与本地交易单金额是否一致，
     * 防止「改价 / 少付」被系统误判为已结算造成资损。
     */
    @JSONField(name="amount")
    private Amount amount;

    /**
     * 微信支付返回的订单金额信息。
     */
    @Data
    @NoArgsConstructor
    public static class Amount {

        /** 订单总金额，单位为分 */
        @JSONField(name="total")
        private Integer total;

        /** 用户支付金额，单位为分 */
        @JSONField(name="payer_total")
        private Integer payerTotal;

        /** 货币类型 */
        @JSONField(name="currency")
        private String currency;
    }
}
