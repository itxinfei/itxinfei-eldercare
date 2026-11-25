package com.xfyl.mapper;

import com.github.pagehelper.Page;
import com.xfyl.entity.StaffingAlert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 配比缺口预警 Mapper（14.5.119 / FR-3.30.05）
 *
 * @author xfyl
 */
@Mapper
public interface StaffingAlertMapper {

    Page<StaffingAlert> selectPage(StaffingAlert query);

    StaffingAlert selectById(@Param("id") Long id);

    int insert(StaffingAlert entity);

    /**
     * 豁免留痕：PENDING → EXEMPTED（原因必填）
     */
    int exempt(@Param("id") Long id, @Param("exemptReason") String exemptReason);
}
