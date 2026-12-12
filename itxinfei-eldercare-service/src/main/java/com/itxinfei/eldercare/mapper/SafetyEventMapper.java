package com.itxinfei.eldercare.mapper;

import com.github.pagehelper.Page;
import com.itxinfei.eldercare.entity.SafetyEvent;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 安全监测事件 Mapper（14.5.115 / FR-3.30.04）
 *
 * @author itxinfei-eldercare
 */
@Mapper
public interface SafetyEventMapper {

    Page<SafetyEvent> selectPage(SafetyEvent query);

    SafetyEvent selectById(@Param("id") Long id);

    /**
     * 窗口内同主体同类型最近一条事件（去重判定用）
     */
    SafetyEvent selectLatestDedup(@Param("dedupSubject") String dedupSubject,
                                  @Param("eventType") String eventType,
                                  @Param("since") LocalDateTime since);

    int insert(SafetyEvent entity);

    /**
     * 更新处置状态（转人/解除）；resolveTime 为空时保留原解除时刻
     */
    int updateStatus(@Param("id") Long id,
                     @Param("status") String status,
                     @Param("resolveTime") LocalDateTime resolveTime);
}
