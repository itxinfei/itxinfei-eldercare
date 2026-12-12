package com.itxinfei.eldercare.mapper;

import com.github.pagehelper.Page;
import com.itxinfei.eldercare.entity.LeadSuggested;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 意向客户线索 Mapper（14.5.96 / FR-3.23.01）。
 *
 * @author itxinfei-eldercare
 */
@Mapper
public interface LeadSuggestedMapper {

    /** 条件分页（配合 PageHelper，返回 Page 以携带总数/总页数） */
    Page<LeadSuggested> selectPage(LeadSuggested query);

    /** 条件全量（导出用） */
    List<LeadSuggested> selectList(LeadSuggested query);

    /** 主键查询 */
    LeadSuggested selectById(@Param("id") Long id);

    /**
     * 按手机号查未关闭线索（查重提示用）。
     *
     * @param phone     手机号（精确）
     * @param excludeId 排除的线索ID（可空）
     */
    LeadSuggested selectActiveByPhone(@Param("phone") String phone, @Param("excludeId") Long excludeId);

    /** 新增 */
    int insert(LeadSuggested entity);

    /** 阶段变更（同时记录更新人/时间） */
    int updateStage(@Param("id") Long id, @Param("stage") Integer stage, @Param("updateBy") Long updateBy);

    /** 更新最近跟进时间 */
    int updateLastFollow(@Param("id") Long id,
                         @Param("lastFollowTime") LocalDateTime lastFollowTime,
                         @Param("updateBy") Long updateBy);

    /** 按阶段分组计数（漏斗统计） */
    List<Map<String, Object>> selectStageCounts();

    /** 可预定线索（阶段为意向/到访，供床位预定下拉） */
    List<LeadSuggested> selectBookable();
}
