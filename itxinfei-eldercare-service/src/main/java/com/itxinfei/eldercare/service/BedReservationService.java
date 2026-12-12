package com.itxinfei.eldercare.service;

import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.dto.BedReservationSaveDto;
import com.itxinfei.eldercare.entity.Bed;
import com.itxinfei.eldercare.entity.BedReservationSuggested;
import com.itxinfei.eldercare.vo.BedReservationConversionVo;
import com.itxinfei.eldercare.vo.BedReservationVo;

import java.util.List;

/**
 * 床位预定服务（14.5.97 / FR-3.23.02）。
 * <p>
 * 口径为规划级建议值（Q-189/Q-190 待确认）：不改写 bed.status，预定占用
 * 仅以本表有效记录表达；「已转化」本期预留，由 FR-3.04 入住流程回填。
 *
 * @author itxinfei-eldercare
 */
public interface BedReservationService {

    /** 条件分页 */
    PageResponse<BedReservationVo> page(BedReservationSuggested query, Integer pageNum, Integer pageSize);

    /** 提交预定（原子占用；返回含线索姓名/床位编号的列表项） */
    BedReservationVo save(BedReservationSaveDto dto);

    /** 确认预定（CAS 0→1） */
    void confirm(Long id);

    /** 取消预定（CAS 0/1→3，释放占用） */
    void cancel(Long id);

    /** 预定转化统计 */
    BedReservationConversionVo conversion();

    /** 过期扫描（status∈(0,1) 且已到期 → 4 已过期）；返回处理条数 */
    int scanExpired();

    /** 可选床位列表（含状态；仅空闲可提交预定） */
    List<Bed> listBeds();
}
