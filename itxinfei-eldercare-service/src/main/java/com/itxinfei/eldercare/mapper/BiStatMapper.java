package com.itxinfei.eldercare.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;

/**
 * BI 指标域统计 Mapper（14.5 FR-3.26.01）。
 * <p>
 * 仅聚合预定义只读指标域，不支持任意 SQL；数据范围统一按「归属人集合」过滤：
 * 超管（unlimited=true）不限；否则传入同部门/自定义/本人可见的用户 id 集合。
 *
 * @author itxinfei-eldercare
 */
@Mapper
public interface BiStatMapper {

    /**
     * 解析当前用户可见的 sys_user.id 集合（五档数据范围）。
     *
     * @param selfId  当前用户 id（SELF 档）
     * @param deptNo  当前用户部门编号（DEPT / DEPT_AND_CHILD 档）
     * @param scopes  角色数据范围集合（0自定义/1本人/2部门及以下/3本部门/4全部）
     * @param roleIds 角色 id 集合（CUSTOM 档取授权部门）
     * @return 可见用户 id 列表
     */
    List<Long> selectVisibleUserIds(@Param("selfId") Long selfId,
                                    @Param("deptNo") String deptNo,
                                    @Param("scopes") List<String> scopes,
                                    @Param("roleIds") List<Long> roleIds);

    /** 床位占用：总数/已占/空闲（owner=bed.create_by） */
    Map<String, Object> statOccupancy(@Param("userIds") List<Long> userIds,
                                      @Param("unlimited") boolean unlimited);

    /** 老人在册数：总数/在住（status=1）（owner=elder.create_by） */
    Map<String, Object> statElderCount(@Param("userIds") List<Long> userIds,
                                       @Param("unlimited") boolean unlimited);

    /** 本月新入住数（owner=check_in.applicat_id） */
    Map<String, Object> statCheckInMonth(@Param("userIds") List<Long> userIds,
                                         @Param("unlimited") boolean unlimited,
                                         @Param("monthStart") String monthStart,
                                         @Param("monthEnd") String monthEnd);

    /** 本月新增事故数（owner=incident_suggested.reporter_id） */
    Map<String, Object> statIncidentMonth(@Param("userIds") List<Long> userIds,
                                          @Param("unlimited") boolean unlimited,
                                          @Param("monthStart") String monthStart,
                                          @Param("monthEnd") String monthEnd);

    /** 未完成护理任务数：mark/cancel_reason 均为空视为未完成（owner=nursing_task.nursing_id） */
    Map<String, Object> statTaskPending(@Param("userIds") List<Long> userIds,
                                        @Param("unlimited") boolean unlimited);

    /** 近 N 天已完成评估数（status='1'）（owner=health_assessment_suggested.assessor_id） */
    Map<String, Object> statAssessmentDone(@Param("userIds") List<Long> userIds,
                                           @Param("unlimited") boolean unlimited,
                                           @Param("startDate") String startDate);
}
