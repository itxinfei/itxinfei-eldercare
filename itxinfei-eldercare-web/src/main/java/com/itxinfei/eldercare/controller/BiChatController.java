package com.itxinfei.eldercare.controller;

import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.base.ResponseResult;
import com.itxinfei.eldercare.dto.BiAskDto;
import com.itxinfei.eldercare.entity.BiSessionSuggested;
import com.itxinfei.eldercare.service.BiChatService;
import com.itxinfei.eldercare.annotation.OperationLog;
import com.itxinfei.eldercare.utils.UserThreadLocal;
import com.itxinfei.eldercare.vo.BiAnswerVo;
import com.itxinfei.eldercare.vo.BiMetricVo;
import com.itxinfei.eldercare.vo.BiSessionVo;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import java.time.Duration;
import java.util.List;

/**
 * 对话式 BI 控制器（管理端，14.5 FR-3.26.01）。
 * <p>
 * 只读预定义指标域聚合 + LLM 生成回答（无 key 降级本地模板并标注来源）；
 * 支持 SSE 流式输出（stream=1）。
 *
 * @author itxinfei-eldercare
 */
@Slf4j
@Api(tags = "对话式BI")
@RestController
@Validated
@RequestMapping("/ai/bi")
public class BiChatController {

    /** SSE 超时时间（毫秒） */
    private static final long SSE_TIMEOUT_MS = Duration.ofMinutes(3).toMillis();

    @Resource
    private BiChatService biChatService;

    /**
     * 会话分页。
     */
    @ApiOperation(value = "会话分页")
    @GetMapping("/session/page")
    public ResponseResult<PageResponse<BiSessionVo>> sessionPage(
            @RequestParam(value = "pageNum", defaultValue = "1") Integer pageNum,
            @RequestParam(value = "pageSize", defaultValue = "10") Integer pageSize,
            String keyword, String status) {
        BiSessionSuggested query = new BiSessionSuggested();
        query.setKeyword(keyword);
        query.setStatus(status);
        return ResponseResult.success(biChatService.pageSession(query, pageNum, pageSize));
    }

    /**
     * 新建会话。
     */
    @ApiOperation(value = "新建会话")
    @OperationLog(module = "对话式BI", operation = "新建会话")
    @PostMapping("/session")
    public ResponseResult<Long> saveSession(@RequestBody BiSessionSuggested entity) {
        return ResponseResult.success(biChatService.saveSession(entity));
    }

    /**
     * 结束会话。
     */
    @ApiOperation(value = "结束会话")
    @OperationLog(module = "对话式BI", operation = "结束会话")
    @PutMapping("/session/finish/{id}")
    public ResponseResult<Void> finishSession(@PathVariable("id") Long id) {
        biChatService.finishSession(id);
        return ResponseResult.success();
    }

    /**
     * 删除会话。
     */
    @ApiOperation(value = "删除会话")
    @OperationLog(module = "对话式BI", operation = "删除会话")
    @DeleteMapping("/session/{ids}")
    public ResponseResult<Void> removeSession(@PathVariable("ids") Long[] ids) {
        biChatService.removeSession(ids);
        return ResponseResult.success();
    }

    /**
     * 会话内回答列表。
     */
    @ApiOperation(value = "回答列表")
    @GetMapping("/answer/list")
    public ResponseResult<List<BiAnswerVo>> answerList(@RequestParam("sessionId") Long sessionId) {
        return ResponseResult.success(biChatService.answerList(sessionId));
    }

    /**
     * 白名单指标域列表（前端展示支持范围与示例问法）。
     */
    @ApiOperation(value = "指标域列表")
    @GetMapping("/metrics")
    public ResponseResult<List<BiMetricVo>> metrics() {
        return ResponseResult.success(biChatService.metrics());
    }

    /**
     * 非流式提问（stream=0）。
     */
    @ApiOperation(value = "提问（非流式）")
    @OperationLog(module = "对话式BI", operation = "提问")
    @PostMapping("/ask")
    public ResponseResult<BiAnswerVo> ask(@Valid @RequestBody BiAskDto dto) {
        if (isStream(dto)) {
            return ResponseResult.error("流式提问请使用 /ai/bi/stream（SSE）");
        }
        return ResponseResult.success(biChatService.ask(dto, UserThreadLocal.getMgtUserId()));
    }

    /**
     * 流式提问（SSE，stream=1）。
     */
    @ApiOperation(value = "提问（流式SSE）")
    @OperationLog(module = "对话式BI", operation = "流式提问")
    @PostMapping(value = "/stream", produces = "text/event-stream;charset=UTF-8")
    public SseEmitter stream(@Valid @RequestBody BiAskDto dto) {
        SseEmitter emitter = new SseEmitter(SSE_TIMEOUT_MS);
        Long userId = UserThreadLocal.getMgtUserId();
        try {
            biChatService.stream(dto, userId,
                    chunk -> safeSend(emitter, chunk),
                    () -> safeComplete(emitter),
                    err -> safeError(emitter, err));
        } catch (Exception e) {
            log.error("BI 流式接口异常", e);
            emitter.completeWithError(e);
        }
        return emitter;
    }

    private boolean isStream(BiAskDto dto) {
        return dto.getStream() != null && dto.getStream() == 1;
    }

    private void safeSend(SseEmitter emitter, String chunk) {
        try {
            emitter.send(SseEmitter.event().data(chunk));
        } catch (Exception e) {
            log.debug("SSE 发送失败，客户端可能已断开: {}", e.getMessage());
        }
    }

    private void safeComplete(SseEmitter emitter) {
        try {
            emitter.complete();
        } catch (Exception e) {
            log.debug("SSE 完成回调失败: {}", e.getMessage());
        }
    }

    private void safeError(SseEmitter emitter, String message) {
        try {
            emitter.completeWithError(new RuntimeException(message));
        } catch (Exception e) {
            log.debug("SSE 错误回调失败: {}", e.getMessage());
        }
    }
}
