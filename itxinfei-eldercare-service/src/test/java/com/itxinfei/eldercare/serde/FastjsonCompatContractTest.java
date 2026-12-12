package com.itxinfei.eldercare.serde;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import com.itxinfei.eldercare.base.BaseVo;
import com.itxinfei.eldercare.client.response.QueryResponse;
import com.itxinfei.eldercare.entity.User;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Date;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * fastjson 1.2.84 -> 2.0.57 官方兼容包的契约固化测试。
 * 升级只改了坐标，业务代码零改动；因此必须由测试证明"项目真正依赖的 1.x 行为"在兼容包下不变，
 * 覆盖三类静默失效：支付回调 @JSONField 命名映射（金额核对防线）、JWT subject 反序列化（越权校验依赖）、
 * 历史库存 JSON 的日期与 null 字段格式（读写不对称会导致旧数据解析失败）。
 */
class FastjsonCompatContractTest {

    /** 微信支付查询返回原文（snake_case），对应 Common.queryTradingState 的金额核对入参 */
    private static final String WECHAT_QUERY_BODY = "{\"code\":\"SUCCESS\",\"message\":\"成功\","
            + "\"out_trade_no\":\"CF20261020123456789012\","
            + "\"trade_state\":\"SUCCESS\",\"trade_state_desc\":\"支付成功\","
            + "\"amount\":{\"total\":12800,\"payer_total\":12800,\"currency\":\"CNY\"}}";

    @Test
    @DisplayName("支付回调 snake_case 映射：@JSONField(name) 与嵌套对象必须解析成功（金额核对防线）")
    void wechatCallbackNamingAndNestedMapping() {
        QueryResponse resp = JSONObject.parseObject(WECHAT_QUERY_BODY, QueryResponse.class);

        assertNotNull(resp, "兼容包解析支付回调返回 null");
        assertEquals("SUCCESS", resp.getTradeState());
        assertEquals("支付成功", resp.getTradeStateDesc());
        assertEquals("CF20261020123456789012", resp.getOutTradeNo());
        assertNotNull(resp.getAmount(), "amount 节点未映射，实付金额核对会静默跳过");
        assertEquals(12800, resp.getAmount().getTotal());
        assertEquals(12800, resp.getAmount().getPayerTotal());
        assertEquals("CNY", resp.getAmount().getCurrency());
    }

    @Test
    @DisplayName("支付结果存库 JSON：null 字段不写出（与 1.x 一致）且能被原样读回")
    void payResultJsonRoundTripKeepsNullOmitted() {
        QueryResponse resp = new QueryResponse();
        resp.setOutTradeNo("CF20261020000000000001");
        resp.setTradeState("NOTPAY");

        String stored = JSONObject.toJSONString(resp);

        assertFalse(stored.contains("trade_state_desc"), "1.x 默认不写 null 字段，兼容包若改变会使存库格式漂移");
        QueryResponse readBack = JSONObject.parseObject(stored, QueryResponse.class);
        assertEquals("CF20261020000000000001", readBack.getOutTradeNo());
        assertEquals("NOTPAY", readBack.getTradeState());
        assertNull(readBack.getAmount());
    }

    @Test
    @DisplayName("JWT subject 反序列化：UserThreadLocal.getMgtUserId 依赖的 BaseVo.id 必须可用")
    void jwtSubjectParsesToBaseVoId() {
        String subject = "{\"id\":20261020,\"dataState\":\"1\",\"remark\":\"管理端登录态\"}";

        BaseVo baseVo = JSONObject.parseObject(subject, BaseVo.class);

        assertNotNull(baseVo);
        assertEquals(20261020L, baseVo.getId());
        assertEquals("1", baseVo.getDataState());
    }

    @Test
    @DisplayName("JWT subject 反序列化：业务层 JSON.parseObject(subject, User.class) 字段与父类字段都要映射")
    void jwtSubjectParsesToUserIncludingInheritedFields() {
        String subject = "{\"id\":88,\"username\":\"admin\",\"deptNo\":\"D001\",\"realName\":\"张三\","
                + "\"createTime\":\"2026-10-20 10:00:00\"}";

        User user = JSON.parseObject(subject, User.class);

        assertEquals(88L, user.getId(), "父类 BaseEntity.id 未映射会击穿所有归属校验");
        assertEquals("admin", user.getUsername());
        assertEquals("D001", user.getDeptNo());
        assertEquals("张三", user.getRealName());
        assertNotNull(user.getCreateTime(), "1.x 格式的历史 subject 在新包下解析失败");
        assertEquals(2026, user.getCreateTime().getYear());
        assertEquals(10, user.getCreateTime().getMonthValue());
        assertEquals(10, user.getCreateTime().getHour());
    }

    @Test
    @DisplayName("otherApplyInfo 解析：JSON.parseObject(str, JSONObject.class) 与嵌套取值保持 1.x 语义")
    void parseObjectIntoJSONObjectKeepsNestedAccess() {
        String otherApplyInfo = "{\"elderDto\":{\"name\":\"李四\",\"bedNo\":12},\"remark\":\"护理等级 1\"}";

        JSONObject root = JSON.parseObject(otherApplyInfo, JSONObject.class);
        assertNotNull(root, "显式解析成 JSONObject 是入住流程的既有用法，不能返回 null");

        JSONObject elder = root.getJSONObject("elderDto");
        assertEquals("李四", elder.getString("name"));
        assertEquals(12, elder.getIntValue("bedNo"));
        assertEquals("护理等级 1", root.getString("remark"));
    }

    @Test
    @DisplayName("未知字段容忍：多传字段不得抛异常（前端/第三方报文常带新增字段）")
    void unknownFieldsAreIgnoredNotThrowing() {
        String withExtra = "{\"id\":1,\"brandNewField\":\"x\",\"nested\":{\"a\":1}}";

        BaseVo baseVo = JSON.parseObject(withExtra, BaseVo.class);

        assertEquals(1L, baseVo.getId());
    }

    @Test
    @DisplayName("长整型与金额精度：19 位 id 不得退化为 double，BigDecimal 金额不得丢精度")
    void longAndBigDecimalPrecisionPreserved() {
        String json = "{\"id\":1234567890123456789,\"amount\":1234567.89}";

        JSONObject obj = JSON.parseObject(json);
        assertEquals(1234567890123456789L, obj.getLongValue("id"));
        assertEquals(0, new BigDecimal("1234567.89")
                .compareTo(obj.getBigDecimal("amount")), "金额精度变化会直接影响账单与退款对账");

        String back = JSONObject.toJSONString(obj);
        assertTrue(back.contains("1234567890123456789"), "Long 被写成科学计数法会让前端拿不到正确 id");
    }

    @Test
    @DisplayName("日期写出格式：LocalDateTime/Date 序列化结果必须仍是 1.x 的 yyyy-MM-dd HH:mm:ss")
    void dateSerializationKeepsLegacyFormat() {
        BaseVo vo = new BaseVo();
        vo.setId(1L);
        vo.setCreateTime(LocalDateTime.of(2026, 10, 20, 10, 30, 45));
        String json = JSONObject.toJSONString(vo);

        assertTrue(json.contains("2026-10-20 10:30:45") || json.contains("\"2026-10-20 10:30:45\""),
                "LocalDateTime 写出格式变为 ISO-T 会与库内历史 JSON 不兼容，实测串：" + json);

        Date date = new Date(1760000000000L);
        String dateJson = JSONObject.toJSONString(java.util.Collections.singletonMap("d", date));
        assertTrue(dateJson.matches(".*\"d\":(\\d+|\"\\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}:\\d{2}\").*"),
                "Date 写出格式漂移，实测串：" + dateJson);
    }
}
