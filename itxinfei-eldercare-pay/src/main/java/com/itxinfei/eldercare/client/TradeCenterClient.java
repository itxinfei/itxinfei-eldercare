package com.itxinfei.eldercare.client;

import cn.hutool.http.HttpRequest;
import cn.hutool.http.HttpResponse;
import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import com.itxinfei.eldercare.vo.TradingVo;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

/**
 * 支付中心客户端：itxinfei-eldercare 侧唯一的渠道入口。
 * <p>
 * 下单走 {@code /inner/jsapi}，退款走 {@code /inner/refund-record/refund}，
 * 查单走 {@code /inner/tradings/findTradResultByTradingOrderNo}。
 * 支付中心的内部接口失败时不返回统一包装体，错误信息放在响应头 {@code INNER_ERROR}（Base64 的 code|message）。
 */
@Slf4j
@Component
public class TradeCenterClient {

    private final TradeCenterProperties properties;

    public TradeCenterClient(TradeCenterProperties properties) {
        this.properties = properties;
    }

    /**
     * 小程序/JSAPI 预下单，返回支付中心侧的交易单号与调起支付参数。
     */
    public JSONObject createJsapi(TradingVo tradingVo, Long enterpriseId) {
        JSONObject body = new JSONObject();
        body.put("openId", tradingVo.getOpenId());
        body.put("enterpriseId", enterpriseId);
        body.put("productAppId", properties.getProductAppId());
        body.put("productOrderNo", tradingVo.getProductOrderNo());
        body.put("tradingChannel", "WECHAT_PAY");
        body.put("tradingAmount", tradingVo.getTradingAmount());
        body.put("memo", tradingVo.getMemo() == null ? "订单支付" : tradingVo.getMemo());
        return post("/inner/jsapi", body);
    }

    /**
     * 发起退款，返回退款单信息（refundNo/refundStatus/refundMsg）。
     */
    public JSONObject refund(Long tradingOrderNo, BigDecimal refundAmount) {
        String url = url("/inner/refund-record/refund")
                + "?tradingOrderNo=" + tradingOrderNo
                + "&refundAmount=" + refundAmount.toPlainString();
        return post(url, new JSONObject());
    }

    /**
     * 查询交易单，返回 tradingState（2 待付款 / 4 已付款 / 5 已取消）。
     */
    public JSONObject queryTrading(Long tradingOrderNo) {
        return get("/inner/tradings/findTradResultByTradingOrderNo?tradingOrderNo=" + tradingOrderNo);
    }

    private String url(String path) {
        String base = properties.getBaseUrl();
        if (base.endsWith("/")) {
            base = base.substring(0, base.length() - 1);
        }
        return base + path;
    }

    private JSONObject post(String path, JSONObject body) {
        String url = path.startsWith("http") ? path : url(path);
        HttpRequest request = HttpRequest.post(url)
                .timeout(properties.getTimeoutMillis())
                .header("Content-Type", "application/json;charset=utf-8")
                .body(body.toJSONString(), "application/json");
        return execute(request, url);
    }

    private JSONObject get(String path) {
        String url = path.startsWith("http") ? path : url(path);
        HttpRequest request = HttpRequest.get(url).timeout(properties.getTimeoutMillis());
        return execute(request, url);
    }

    private JSONObject execute(HttpRequest request, String url) {
        try (HttpResponse response = request.execute()) {
            int status = response.getStatus();
            String body = response.body();
            if (status < 200 || status >= 300) {
                String detail = decodeInnerError(response.header("INNER_ERROR"));
                String message = detail != null ? detail : body;
                log.error("支付中心调用失败 url={} status={} detail={}", url, status, message);
                throw new IllegalStateException("支付中心调用失败(" + status + ")：" + message);
            }
            return JSON.parseObject(body);
        }
    }

    /**
     * INNER_ERROR 头格式为 Base64(code|message)，解出 message 部分给上层提示。
     */
    private String decodeInnerError(String header) {
        if (header == null || header.isEmpty()) {
            return null;
        }
        try {
            String decoded = new String(Base64.getDecoder().decode(header), StandardCharsets.UTF_8);
            int split = decoded.indexOf('|');
            return split >= 0 ? decoded.substring(split + 1) : decoded;
        } catch (IllegalArgumentException e) {
            log.warn("INNER_ERROR 头解析失败：{}", header);
            return null;
        }
    }
}
