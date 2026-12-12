package com.itxinfei.eldercare.mapper;

import com.github.pagehelper.Page;
import com.itxinfei.eldercare.entity.BedReservationSuggested;
import com.itxinfei.eldercare.vo.BedReservationVo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;

/**
 * 床位预定 Mapper（14.5.97 / FR-3.23.02）。
 * <p>
 * 并发口径：插入使用 {@link #insertIfAbsent} 的原子条件插入
 * （仅当该床位无「有效预定」——status∈(0,1) 且未过期——时才写入），
 * 确认/取消/过期均为条件更新（CAS）。
 *
 * @author itxinfei-eldercare
 */
@Mapper
public interface BedReservationSuggestedMapper {

    /** 条件分页（联查线索姓名与床位编号，配合 PageHelper，返回 Page 携带总数） */
    Page<BedReservationVo> selectPage(BedReservationSuggested query);

    /** 主键查询 */
    BedReservationSuggested selectById(@Param("id") Long id);

    /**
     * 原子创建：仅当该床位当前无有效预定（status∈(0,1) 且 expire_time &gt;= NOW()）时插入。
     *
     * @return 影响行数：1 成功；0 表示被并发抢占 / 已有有效预定
     */
    int insertIfAbsent(BedReservationSuggested entity);

    /**
     * 确认预定（CAS：0 待确认 → 1 已预定，且未过期）。
     *
     * @return 影响行数：1 成功；0 状态不符或已过期
     */
    int confirm(@Param("id") Long id);

    /**
     * 取消预定（CAS：0/1 → 3 已取消，释放占用）。
     *
     * @return 影响行数：1 成功；0 状态不符
     */
    int cancel(@Param("id") Long id);

    /**
     * 过期扫描：status∈(0,1) 且 expire_time &lt; NOW() → 4 已过期，释放占用。
     *
     * @return 本次过期条数
     */
    int scanExpired();

    /** 按状态分组计数（转化统计） */
    List<Map<String, Object>> selectStatusCounts();
}
