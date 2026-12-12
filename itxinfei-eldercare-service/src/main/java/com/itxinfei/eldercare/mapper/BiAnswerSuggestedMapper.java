package com.itxinfei.eldercare.mapper;

import com.itxinfei.eldercare.entity.BiAnswerSuggested;
import com.itxinfei.eldercare.vo.BiAnswerVo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * BI 回答 Mapper（14.5 FR-3.26.01）。
 *
 * @author itxinfei-eldercare
 */
@Mapper
public interface BiAnswerSuggestedMapper {

    int insert(BiAnswerSuggested entity);

    /** 会话内回答列表（按时间正序，用于多轮上下文展示） */
    List<BiAnswerVo> selectBySessionId(@Param("sessionId") Long sessionId);

    /** 级联删除会话下回答 */
    int deleteBySessionId(@Param("sessionId") Long sessionId);
}
