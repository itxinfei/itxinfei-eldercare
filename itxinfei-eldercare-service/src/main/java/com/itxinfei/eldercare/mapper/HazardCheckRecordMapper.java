package com.itxinfei.eldercare.mapper;

import com.github.pagehelper.Page;
import com.itxinfei.eldercare.entity.HazardCheckRecord;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.util.List;

/**
 * 重大事故隐患核查记录 Mapper（14.5.124 / FR-3.30.07）。
 *
 * @author itxinfei-eldercare
 */
@Mapper
public interface HazardCheckRecordMapper {

    int insert(HazardCheckRecord entity);

    /** q3_a 幂等前置判定：同要素同周期起始日已核查则拒绝 */
    int countByUk(@Param("elementId") Long elementId,
                  @Param("checkPeriodStart") LocalDate checkPeriodStart);

    HazardCheckRecord selectById(@Param("id") Long id);

    Page<HazardCheckRecord> selectPage(HazardCheckRecord query);

    /**
     * 本周期「综合判定 + 不符合」去重要素数（用于 ≥ 阈值提示判定）。
     */
    int countComprehensiveFail(@Param("checkPeriodStart") LocalDate checkPeriodStart);

    /**
     * 本周期「综合判定 + 不符合」且尚未生成整改工单的记录ID（达到阈值后批量补单用）。
     */
    List<Long> selectFailRecordIdsWithoutRectify(@Param("checkPeriodStart") LocalDate checkPeriodStart);

    /** 命中后置状态：hit_level + status=4 + 整改期限 */
    int markHit(@Param("id") Long id,
                @Param("hitLevel") String hitLevel,
                @Param("rectifyDeadline") LocalDate rectifyDeadline);

    /** 销项回填：status → 5（CAS，需已销项工单） */
    int markClosed(@Param("id") Long id);
}
