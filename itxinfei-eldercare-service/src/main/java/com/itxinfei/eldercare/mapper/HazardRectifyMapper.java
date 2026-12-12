package com.itxinfei.eldercare.mapper;

import com.itxinfei.eldercare.entity.HazardRectify;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 重大事故隐患整改销项工单 Mapper（14.5.124 / FR-3.30.07）。
 *
 * @author itxinfei-eldercare
 */
@Mapper
public interface HazardRectifyMapper {

    int insert(HazardRectify entity);

    HazardRectify selectById(@Param("id") Long id);

    /** 按核查记录查工单（一记录一工单，唯一键保证） */
    HazardRectify selectByRecordId(@Param("recordId") Long recordId);

    /** 批量按核查记录查工单，供列表页拼装 */
    List<HazardRectify> selectByRecordIds(@Param("recordIds") List<Long> recordIds);

    /** 填报整改措施 / 期限（仅 0/1 状态允许） */
    int updateMeasure(HazardRectify entity);

    /** 销项：2 已销项 + 完成时间 + 销项人（CAS：0/1 → 2） */
    int close(HazardRectify entity);
}
