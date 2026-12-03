package com.itxinfei.xfyl.service;

import com.itxinfei.xfyl.base.PageResponse;
import com.itxinfei.xfyl.dto.BiAskDto;
import com.itxinfei.xfyl.entity.BiSessionSuggested;
import com.itxinfei.xfyl.vo.BiAnswerVo;
import com.itxinfei.xfyl.vo.BiMetricVo;
import com.itxinfei.xfyl.vo.BiSessionVo;

import java.util.List;
import java.util.function.Consumer;

/**
 * 对话式 BI 服务（14.5 FR-3.26.01）。
 *
 * @author xfyl
 */
public interface BiChatService {

    /** 会话分页（按创建时间倒序） */
    PageResponse<BiSessionVo> pageSession(BiSessionSuggested query, Integer pageNum, Integer pageSize);

    /** 新建会话 */
    Long saveSession(BiSessionSuggested entity);

    /** 结束会话 */
    void finishSession(Long id);

    /**
     * 非流式提问：路由指标域 → 聚合 → 生成回答（LLM 优先，失败降级模板）。
     *
     * @param dto    提问请求
     * @param userId 当前用户
     * @return 回答记录（含主键与耗时）
     */
    BiAnswerVo ask(BiAskDto dto, Long userId);

    /**
     * 流式提问：增量回调回答片段。
     *
     * @param dto      提问请求
     * @param userId   当前用户
     * @param onChunk  回答片段回调
     * @param onDone   完成回调
     * @param onError  异常回调（错误信息）
     */
    void stream(BiAskDto dto, Long userId, Consumer<String> onChunk, Runnable onDone, Consumer<String> onError);

    /** 会话内回答列表 */
    List<BiAnswerVo> answerList(Long sessionId);

    /** 删除会话（级联回答） */
    void removeSession(Long[] ids);

    /** 白名单内指标域列表 */
    List<BiMetricVo> metrics();
}
