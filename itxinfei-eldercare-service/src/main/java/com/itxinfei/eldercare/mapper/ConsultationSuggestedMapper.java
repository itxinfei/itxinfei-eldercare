package com.itxinfei.eldercare.mapper;

import com.itxinfei.eldercare.entity.ConsultationSuggested;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 咨询 / 跟进记录 Mapper（14.5.96 / FR-3.23.01）。
 *
 * @author itxinfei-eldercare
 */
@Mapper
public interface ConsultationSuggestedMapper {

    /** 新增 */
    int insert(ConsultationSuggested entity);

    /** 按线索查询记录（时间升序） */
    List<ConsultationSuggested> selectByLeadId(@Param("leadId") Long leadId);
}
