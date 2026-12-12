package com.itxinfei.eldercare.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.date.LocalDateTimeUtil;
import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.dto.ReservationDto;
import com.itxinfei.eldercare.dto.VisitDto;
import com.itxinfei.eldercare.entity.Reservation;
import com.itxinfei.eldercare.enums.ReservationStatus;
import com.itxinfei.eldercare.exception.BaseException;
import com.itxinfei.eldercare.mapper.ReservationMapper;
import com.itxinfei.eldercare.service.ElderService;
import com.itxinfei.eldercare.service.OpsRuleConfigService;
import com.itxinfei.eldercare.service.ReservationService;
import com.itxinfei.eldercare.service.VisitService;
import com.itxinfei.eldercare.utils.BeanConv;
import com.itxinfei.eldercare.utils.UserThreadLocal;
import com.itxinfei.eldercare.vo.ReservationVo;
import com.itxinfei.eldercare.vo.TimeCountVo;
import com.itxinfei.eldercare.vo.retreat.ElderVo;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jakarta.annotation.Resource;
import java.text.SimpleDateFormat;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Date;
import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
@Transactional
public class ReservationServiceImpl implements ReservationService {

    @Autowired
    private ReservationMapper reservationMapper;

    @Resource
    private VisitService visitService;

    @Resource
    private ElderService elderService;

    @Resource
    private OpsRuleConfigService opsRuleConfigService;

    /**
     * 添加预约
     */
    @Override
    public void add(ReservationDto dto) {
        if (dto.getType().equals(1)) {
            ElderVo elderVo = elderService.selectByPrimaryKey(dto.getElderId());
            // 修改点：老人信息不存在时直接拦截，避免后续 NPE
            if (elderVo == null) {
                throw new BaseException("老人信息不存在");
            }
            if (elderVo.getStatus() == 3) {
                throw new BaseException("退住中，不可预约");
            }
            if (elderVo.getStatus() == 5) {
                throw new BaseException("已退住，不可预约");
            }
        }
        Long userId = UserThreadLocal.getUserId();

        // 取消次数上限：运营配置中心可改（reservation.cancel.max.count），未配置 / 停用时默认 3
        int cancelMax = opsRuleConfigService.getInt("reservation.cancel.max.count", "max", 3);
        int cancelledReservationCount = getCancelledReservationCount(userId);

        if (cancelledReservationCount >= cancelMax) {
            throw new BaseException("今天取消次数已达上限，不可进行预约");
        }

        // 否则，允许添加预约
        Reservation reservation = new Reservation();
        BeanUtils.copyProperties(dto, reservation);
        reservation.setStatus(ReservationStatus.PENDING.getOrdinal());
        reservation.setCreateBy(userId);
        try {
            reservationMapper.insert(reservation);
        }
        catch (Exception e) {
            log.info(e +"");
            throw new BaseException("此手机号已预约该时间");
        }
    }

    /**
     * 更新预约
     */
    @Override
    public void update(Long id, ReservationDto dto) {
        Reservation reservation = reservationMapper.findById(id);
        if (reservation != null) {
            BeanUtils.copyProperties(dto, reservation);
            reservation.setId(id);
            reservation.setUpdateTime(LocalDateTime.now());
            reservationMapper.update(reservation);
        }
    }

    /**
     * 修改点：取消预约前校验归属（create_by == 当前用户），防止越权取消他人预约（IDOR）。
     */
    @Override
    public void cancelReservation(Long id) {
        Reservation reservation = reservationMapper.findById(id);
        if (reservation != null) {
            assertOwnedByCurrentMember(reservation);
            reservation.setStatus(ReservationStatus.CANCELED.getOrdinal());
            reservationMapper.update(reservation);
        }
    }

    /**
     * 修改点：删除预约前校验归属（create_by == 当前用户），防止越权删除他人预约（IDOR）。
     */
    @Override
    public void deleteById(Long id) {
        Reservation reservation = reservationMapper.findById(id);
        if (reservation != null) {
            assertOwnedByCurrentMember(reservation);
        }
        reservationMapper.deleteById(id);
    }

    /**
     * 修改点：查询预约详情前校验归属（create_by == 当前用户），防止越权查看他人预约（IDOR）。
     */
    @Override
    public ReservationVo findById(Long id) {
        Reservation reservation = reservationMapper.findById(id);
        if (reservation != null) {
            assertOwnedByCurrentMember(reservation);
            // 修改点：收口重复样板，复用 BeanConv.toBean
            return BeanConv.toBean(reservation, ReservationVo.class);
        }
        return null;
    }

    /**
     * 校验指定预约是否由当前登录会员创建，不属于则抛出越权异常。
     * 预约通过 create_by 字段绑定创建会员 id。
     * 修改点：原实现直接 UserThreadLocal.getUserId()，但后台路径（/reservation/**）走 UserTokenIntercept，
     * 只填充 mgtUserId，getUserId() 恒为 null，导致后台 deleteById/cancelReservation/findById 必 NPE。
     * 现改为：优先取 C 端会员 userId；为 null 时回退取管理端 mgtUserId；若处于管理端（mgtUserId != null）
     * 则跳过 create_by 归属校验（管理员本应可管理全部预约，由后台权限体系管控）。
     * @param reservation 预约实体
     */
    private void assertOwnedByCurrentMember(Reservation reservation) {
        Long currentUserId = UserThreadLocal.getUserId();
        Long mgtUserId = UserThreadLocal.getMgtUserId();
        // 管理端调用：跳过会员归属校验（管理员可操作全部预约）
        if (currentUserId == null && mgtUserId != null) {
            return;
        }
        if (currentUserId == null) {
            throw new BaseException("未获取到登录用户信息");
        }
        if (!currentUserId.equals(reservation.getCreateBy())) {
            throw new BaseException("无权操作该预约");
        }
    }


    /**
     * 查找所有预约
     * @param mobile 预约人手机号
     * @param time 预约时间
     */
    @Override
    public List<ReservationVo> findAll(String mobile, LocalDateTime time) {
        LocalDateTime endTime = time.plusHours(24); // 计算24小时后的时间
        Long userId = UserThreadLocal.getUserId();
        List<Reservation> reservations = reservationMapper.findAll(userId, mobile, time, endTime); // 根据mobile和时间范围查询预约
        // 修改点：收口重复样板，复用 BeanConv.toBeanList
        return BeanConv.toBeanList(reservations, ReservationVo.class);
    }



    /**
     * 分页查找预约
     * @param page 页码
     * @param size 每页大小
     * @param name 预约人姓名
     * @param phone 预约人手机号
     * @param status 预约状态
     * @param type 预约类型
     * @param startTime
     * @param endTime
     * @return 预约列表
     */
    @Override
    public PageResponse<ReservationVo> findByPage(int page, int size, String name, String phone, Integer status, Integer type, LocalDateTime startTime, LocalDateTime endTime) {
        PageHelper.startPage(page, size);
        Long userId = UserThreadLocal.getUserId();
        Page<Reservation> byPage = reservationMapper.findByPage(page, size, name, phone, status, type, userId, startTime, endTime);
        return PageResponse.of(byPage, ReservationVo.class);
    }


    /**
     * 将时间戳转换为字符串
     */
    private String convertTimeToStr(Long time) {
        return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date(time));
    }

    /**
     * 如果预约未完成，则将预约状态更新为过期
     */
    @Override
    public void updateVisitReservationStatusToExpiredIfNotCompleted(Long id) {
        Reservation visitReservation = reservationMapper.findById(id);
        if (visitReservation.getStatus().equals(ReservationStatus.COMPLETED.getOrdinal())
                || visitReservation.getStatus().equals(ReservationStatus.CANCELED.getOrdinal()) ) {
            return;
        }
        LocalDateTime reservationTime = visitReservation.getTime();
        LocalDateTime currentTime = LocalDateTime.now();
        // 过期阈值：运营配置中心可改（reservation.expire.hours），未配置 / 停用时默认 1 小时
        int expireHours = opsRuleConfigService.getInt("reservation.expire.hours", "hours", 1);
        if (currentTime.isAfter(reservationTime.plusHours(expireHours))) {
            visitReservation.setStatus(ReservationStatus.EXPIRED.getOrdinal());
            reservationMapper.update(visitReservation);
        }
    }

    /**
     * 查询每个时间段剩余预约次数
     * @param time 时间 日
     * @return 每个时间段剩余预约次数
     */
    @Override
    public List<TimeCountVo> countReservationsForEachTimeWithinTimeRange(LocalDateTime time) {
        LocalDateTime endTime = time.plusHours(24);
        return reservationMapper.countReservationsForEachTimeWithinTimeRange(time, endTime);
    }

    /**
     * 获取取消预约次数
     * @param updateBy 更新人id
     * @return 取消预约次数
     */
    @Override
    public int getCancelledReservationCount(Long updateBy) {
        // 统计窗口：运营配置中心可改（reservation.cancel.window），未配置 / 停用时默认 TODAY（14.5.112 F12）
        String window = opsRuleConfigService.getString("reservation.cancel.window", "window", "TODAY");
        int days;
        switch (window) {
            case "7D":
                days = 7;
                break;
            case "30D":
                days = 30;
                break;
            default:
                days = 1;
        }
        LocalDate today = LocalDate.now();
        LocalDateTime start = days <= 1 ? today.atStartOfDay() : today.minusDays(days - 1).atStartOfDay();
        LocalDateTime end = today.atTime(23, 59, 59);
        return reservationMapper.countCancelledReservationsWithinTimeRange(start, end, updateBy);
    }

    /**
     * 来访
     * @param id ID
     * @param time 时间
     */
    @Override
    public void visit(Long id, Long time) {
        Reservation reservation = reservationMapper.findById(id);
        if (reservation != null) {
            reservation.setStatus(ReservationStatus.COMPLETED.getOrdinal());
            reservationMapper.update(reservation);
            VisitDto visitDto = BeanUtil.toBean(reservation, VisitDto.class);
            visitDto.setTime(LocalDateTimeUtil.of(time));
            visitService.add(visitDto);
        }
    }

    @Override
    public void updateReservationStatus(LocalDateTime now) {
        reservationMapper.updateReservationStatus(now);
    }
}

