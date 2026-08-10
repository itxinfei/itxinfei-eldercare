package com.zzyl.enums;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * 纯常量枚举（无 lookup/业务逻辑）的冒烟测试，固化 code / name 语义，防止新增或调整枚举项时漏改。
 *
 * <p>覆盖：{@link BillStatus}、{@link BedStatus}、{@link ReservationStatus}、{@link BillType}。
 *
 * @author zzyl
 */
@DisplayName("常量枚举冒烟测试")
class StatusEnumsSmokeTest {

    @Test
    @DisplayName("BillStatus：账单状态 code/name 固化")
    void billStatus_constants() {
        assertEquals(0, BillStatus.UN_PAY.getOrdinal());
        assertEquals("未支付", BillStatus.UN_PAY.getName());
        assertEquals(1, BillStatus.PAY.getOrdinal());
        assertEquals("已支付", BillStatus.PAY.getName());
        assertEquals(2, BillStatus.CLOSE.getOrdinal());
        assertEquals("已关闭", BillStatus.CLOSE.getName());
    }

    @Test
    @DisplayName("BedStatus：床位状态 code/name 固化")
    void bedStatus_constants() {
        assertEquals(0, BedStatus.UNOCCUPIED.getOrdinal());
        assertEquals("未入住", BedStatus.UNOCCUPIED.getName());
        assertEquals(1, BedStatus.OCCUPIED.getOrdinal());
        assertEquals("已入住", BedStatus.OCCUPIED.getName());
    }

    @Test
    @DisplayName("BillType：账单类型 code/name 固化")
    void billType_constants() {
        assertEquals(0, BillType.MONTH.getOrdinal());
        assertEquals("月度账单", BillType.MONTH.getName());
        assertEquals(1, BillType.PROJECT.getOrdinal());
        assertEquals("服务账单", BillType.PROJECT.getName());
    }

    @Test
    @DisplayName("ReservationStatus：预约状态 ordinal/name 固化")
    void reservationStatus_constants() {
        assertEquals(0, ReservationStatus.PENDING.getOrdinal());
        assertEquals("待报道", ReservationStatus.PENDING.getName());
        assertEquals(1, ReservationStatus.COMPLETED.getOrdinal());
        assertEquals("已完成", ReservationStatus.COMPLETED.getName());
        assertEquals(2, ReservationStatus.CANCELED.getOrdinal());
        assertEquals("取消", ReservationStatus.CANCELED.getName());
        assertEquals(3, ReservationStatus.EXPIRED.getOrdinal());
        assertEquals("过期", ReservationStatus.EXPIRED.getName());
    }
}
