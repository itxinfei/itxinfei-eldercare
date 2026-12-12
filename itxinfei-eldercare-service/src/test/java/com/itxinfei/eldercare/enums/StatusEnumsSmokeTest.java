package com.itxinfei.eldercare.enums;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * 纯常量枚举（无 lookup/业务逻辑）的冒烟测试，固化 code / name 语义，防止新增或调整枚举项时漏改。
 *
 * <p>覆盖：{@link BillStatus}、{@link BedStatus}、{@link ReservationStatus}、{@link BillType}、
 * {@link AssessmentStatus}、{@link AssessmentType}。
 *
 * @author itxinfei-eldercare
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
    @DisplayName("BedStatus：床位状态 code/name 固化（FR-3.27 四态：2=预定中保留，新增 3=待打扫）")
    void bedStatus_constants() {
        assertEquals(0, BedStatus.FREE.getOrdinal());
        assertEquals("空闲", BedStatus.FREE.getName());
        assertEquals(1, BedStatus.OCCUPIED.getOrdinal());
        assertEquals("已入住", BedStatus.OCCUPIED.getName());
        assertEquals(2, BedStatus.RESERVED.getOrdinal());
        assertEquals("预定中", BedStatus.RESERVED.getName());
        assertEquals(3, BedStatus.PENDING_CLEAN.getOrdinal());
        assertEquals("待打扫", BedStatus.PENDING_CLEAN.getName());
    }

    @Test
    @DisplayName("AssessmentStatus：能力评估状态 code/name 固化")
    void assessmentStatus_constants() {
        assertEquals("0", AssessmentStatus.DRAFT.getCode());
        assertEquals("草稿", AssessmentStatus.DRAFT.getName());
        assertEquals("1", AssessmentStatus.SUBMITTED.getCode());
        assertEquals("已提交", AssessmentStatus.SUBMITTED.getName());
        assertEquals("2", AssessmentStatus.CONFIRMED.getCode());
        assertEquals("已确认", AssessmentStatus.CONFIRMED.getName());
        assertEquals("3", AssessmentStatus.REVIEWED.getCode());
        assertEquals("已复评", AssessmentStatus.REVIEWED.getName());
        assertEquals(null, AssessmentStatus.of("9"));
        assertEquals(AssessmentStatus.CONFIRMED, AssessmentStatus.of("2"));
    }

    @Test
    @DisplayName("AssessmentType：能力评估类型 code/name 固化")
    void assessmentType_constants() {
        assertEquals("1", AssessmentType.ENTRY.getCode());
        assertEquals("入院评估", AssessmentType.ENTRY.getName());
        assertEquals("2", AssessmentType.DISCHARGE.getCode());
        assertEquals("出院评估", AssessmentType.DISCHARGE.getName());
        assertEquals("3", AssessmentType.REVIEW.getCode());
        assertEquals("周期复评", AssessmentType.REVIEW.getName());
        assertEquals(null, AssessmentType.of("9"));
        assertEquals(AssessmentType.DISCHARGE, AssessmentType.of("2"));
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
