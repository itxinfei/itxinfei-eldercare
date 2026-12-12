package com.itxinfei.eldercare.mapper;

import com.itxinfei.eldercare.entity.LeadTagSuggested;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 线索标签 Mapper（14.5.96 / FR-3.23.01）。
 *
 * @author itxinfei-eldercare
 */
@Mapper
public interface LeadTagSuggestedMapper {

    /** 清空某线索全部标签（全量覆盖语义） */
    int deleteByLeadId(@Param("leadId") Long leadId);

    /** 新增单个标签 */
    int insert(LeadTagSuggested entity);

    /** 批量查询多条线索的标签 */
    List<LeadTagSuggested> selectByLeadIds(@Param("leadIds") List<Long> leadIds);

    /** 单条线索的标签集合 */
    List<String> selectTagsByLeadId(@Param("leadId") Long leadId);
}
