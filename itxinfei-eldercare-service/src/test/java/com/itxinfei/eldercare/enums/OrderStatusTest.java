package com.itxinfei.eldercare.enums;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * {@link OrderStatus} 枚举单元测试。
 *
 * <p>固化 code → 枚举的映射正确性（防新增/调整状态时漏改 LOOKUP），以及未知 code 返回 null 的容错。
 *
 * @author itxinfei-eldercare
 */
@DisplayName("OrderStatus 订单状态枚举")
class OrderStatusTest {

    @Test
    @DisplayName("lookup：code 正确映射为对应枚举")
    void lookup_byCode() {
        assertEquals(OrderStatus.PENDING_PAY, OrderStatus.lookup(0));
        assertEquals(OrderStatus.PENDING_DO, OrderStatus.lookup(1));
        assertEquals(OrderStatus.DONE, OrderStatus.lookup(2));
        assertEquals(OrderStatus.FINISHED, OrderStatus.lookup(3));
        assertEquals(OrderStatus.CLOSE, OrderStatus.lookup(4));
        assertEquals(OrderStatus.REFUND, OrderStatus.lookup(5));
    }

    @Test
    @DisplayName("lookup：未知 code 返回 null（防 NPE）")
    void lookup_unknownCodeReturnsNull() {
        assertNull(OrderStatus.lookup(99));
        assertNull(OrderStatus.lookup(-1));
        assertNull(OrderStatus.lookup(null));
    }

    @Test
    @DisplayName("getCode/getValue：枚举常量与 code/value 一致")
    void getters_consistency() {
        assertEquals(0, OrderStatus.PENDING_PAY.getCode());
        assertEquals("PENDING_PAY", OrderStatus.PENDING_PAY.getValue());
        assertEquals(5, OrderStatus.REFUND.getCode());
        assertEquals("REFUND", OrderStatus.REFUND.getValue());
    }
}
