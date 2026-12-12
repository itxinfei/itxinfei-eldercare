package com.itxinfei.eldercare.mapper;

import com.itxinfei.eldercare.entity.PatrolRecord;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 分级巡查执行留痕 Mapper（14.5.123 / FR-3.30.06）。追加写，无更新删除。
 *
 * @author itxinfei-eldercare
 */
@Mapper
public interface PatrolRecordMapper {

    int insert(PatrolRecord entity);

    /** 按计划查询执行留痕（时间升序） */
    List<PatrolRecord> selectByPlanId(@Param("planId") Long planId);
}
