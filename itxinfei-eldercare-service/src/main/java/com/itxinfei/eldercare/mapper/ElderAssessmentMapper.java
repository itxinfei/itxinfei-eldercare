package com.itxinfei.eldercare.mapper;

import com.github.pagehelper.Page;
import com.itxinfei.eldercare.entity.ElderAssessment;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;

/**
 * 能力评估主表 Mapper（14.5 FR-3.30.01 / FR-3.30.02）。
 *
 * @author itxinfei-eldercare
 */
@Mapper
public interface ElderAssessmentMapper {

    int insert(ElderAssessment entity);

    ElderAssessment selectById(Long id);

    Page<ElderAssessment> selectPage(ElderAssessment query);

    /**
     * 更新草稿字段（仅 status='0' 且未删除）。
     */
    int updateDraft(ElderAssessment entity);

    /**
     * 提交：status 0 -> 1，写入总分/等级/评估人。
     */
    int submit(@Param("id") Long id,
               @Param("totalScore") Integer totalScore,
               @Param("careLevel") String careLevel,
               @Param("assessorId") Long assessorId,
               @Param("assessorName") String assessorName);

    /**
     * 确认：status 1 -> 2，写入周期/下次复评日/确认人。
     */
    int confirm(@Param("id") Long id,
                @Param("reviewCycleDays") Integer reviewCycleDays,
                @Param("nextReviewDate") LocalDate nextReviewDate,
                @Param("operatorId") Long operatorId,
                @Param("operatorName") String operatorName);

    /**
     * 复评：把被复评的旧评估置为已复评（status 2 -> 3）。
     */
    int markReviewed(Long id);

    /**
     * 逻辑删除（仅草稿态）。
     */
    int removeLogic(Long id);

    /**
     * 最近一次已确认评估（退住流程生成出院小结时引用）。
     */
    ElderAssessment latestConfirmed(@Param("elderId") Long elderId);

    /**
     * 当天是否已存在某类型评估（退住自动生成出院小结的幂等判断）。
     */
    int existsTypeToday(@Param("elderId") Long elderId,
                        @Param("assessmentType") String assessmentType,
                        @Param("date") String date);

    /**
     * 同老人同类型的当前最大版本号（无记录返回 null）。
     */
    Integer maxVersionNo(@Param("elderId") Long elderId,
                         @Param("assessmentType") String assessmentType);
}
