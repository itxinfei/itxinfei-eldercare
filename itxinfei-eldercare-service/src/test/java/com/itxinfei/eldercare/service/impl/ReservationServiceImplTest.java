package com.itxinfei.eldercare.service.impl;

import com.itxinfei.eldercare.mapper.ReservationMapper;
import com.itxinfei.eldercare.service.ElderService;
import com.itxinfei.eldercare.service.OpsRuleConfigService;
import com.itxinfei.eldercare.service.VisitService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * {@link ReservationServiceImpl} 取消次数统计窗口单元测试。
 *
 * <p>固化 14.5.112 F12：窗口值来自运营配置中心（reservation.cancel.window），
 * 默认 TODAY，支持 7D / 30D，未知值回退 TODAY。
 *
 * @author itxinfei-eldercare
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("预约取消次数统计窗口")
class ReservationServiceImplTest {

    @Mock
    private ReservationMapper reservationMapper;
    @Mock
    private OpsRuleConfigService opsRuleConfigService;
    @Mock
    private ElderService elderService;
    @Mock
    private VisitService visitService;

    @InjectMocks
    private ReservationServiceImpl service;

    private void mockCount(int count) {
        when(reservationMapper.countCancelledReservationsWithinTimeRange(
                any(LocalDateTime.class), any(LocalDateTime.class), anyLong())).thenReturn(count);
    }

    private LocalDateTime[] captureRange() {
        ArgumentCaptor<LocalDateTime> start = ArgumentCaptor.forClass(LocalDateTime.class);
        ArgumentCaptor<LocalDateTime> end = ArgumentCaptor.forClass(LocalDateTime.class);
        verify(reservationMapper).countCancelledReservationsWithinTimeRange(start.capture(), end.capture(), anyLong());
        return new LocalDateTime[]{start.getValue(), end.getValue()};
    }

    @Test
    @DisplayName("默认 TODAY：今天 00:00 ~ 23:59:59")
    void countWindow_today() {
        when(opsRuleConfigService.getString("reservation.cancel.window", "window", "TODAY")).thenReturn("TODAY");
        mockCount(1);
        assertEquals(1, service.getCancelledReservationCount(9L));
        LocalDateTime[] range = captureRange();
        LocalDate today = LocalDate.now();
        assertEquals(today.atStartOfDay(), range[0]);
        assertEquals(today.atTime(23, 59, 59), range[1]);
    }

    @Test
    @DisplayName("7D：近 7 天 00:00 ~ 今天 23:59:59")
    void countWindow_7d() {
        when(opsRuleConfigService.getString("reservation.cancel.window", "window", "TODAY")).thenReturn("7D");
        mockCount(3);
        assertEquals(3, service.getCancelledReservationCount(9L));
        LocalDateTime[] range = captureRange();
        LocalDate today = LocalDate.now();
        assertEquals(today.minusDays(6).atStartOfDay(), range[0]);
        assertEquals(today.atTime(23, 59, 59), range[1]);
    }

    @Test
    @DisplayName("30D：近 30 天 00:00 ~ 今天 23:59:59")
    void countWindow_30d() {
        when(opsRuleConfigService.getString("reservation.cancel.window", "window", "TODAY")).thenReturn("30D");
        mockCount(10);
        assertEquals(10, service.getCancelledReservationCount(9L));
        LocalDateTime[] range = captureRange();
        LocalDate today = LocalDate.now();
        assertEquals(today.minusDays(29).atStartOfDay(), range[0]);
        assertEquals(today.atTime(23, 59, 59), range[1]);
    }

    @Test
    @DisplayName("未知值：回退 TODAY")
    void countWindow_unknown() {
        when(opsRuleConfigService.getString("reservation.cancel.window", "window", "TODAY")).thenReturn("XYZ");
        mockCount(0);
        assertEquals(0, service.getCancelledReservationCount(9L));
        LocalDateTime[] range = captureRange();
        assertEquals(LocalDate.now().atStartOfDay(), range[0]);
    }
}
