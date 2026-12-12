package com.itxinfei.eldercare.mapper;

import com.github.pagehelper.Page;
import com.itxinfei.eldercare.entity.StaffingAlert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;

/**
 * 配比缺口预警 Mapper（14.5.119 / FR-3.30.05）
 *
 * @author itxinfei-eldercare
 */
@Mapper
public interface StaffingAlertMapper {

    Page<StaffingAlert> selectPage(StaffingAlert query);

    StaffingAlert selectById(@Param("id") Long id);

    /**
     * 查同班次同等级未处理的预警（F10 幂等：重复校验不重复生成）。
     * 优先按 shiftId 命中；无班次ID时退化为 shiftDate + shiftCode。
     */
    StaffingAlert selectPendingAlert(@Param("shiftId") Long shiftId,
                                     @Param("shiftDate") LocalDate shiftDate,
                                     @Param("shiftCode") String shiftCode,
                                     @Param("careLevel") String careLevel);

    int insert(StaffingAlert entity);

    /**
     * 豁免留痕：PENDING → EXEMPTED（原因必填）
     */
    int exempt(@Param("id") Long id, @Param("exemptReason") String exemptReason);
}
