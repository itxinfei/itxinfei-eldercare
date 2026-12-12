package com.itxinfei.eldercare.controller;

import com.itxinfei.eldercare.annotation.OperationLog;
import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.base.ResponseResult;
import com.itxinfei.eldercare.dto.HealthReportGenerateDto;
import com.itxinfei.eldercare.entity.HealthReportSuggested;
import com.itxinfei.eldercare.service.HealthReportService;
import com.itxinfei.eldercare.utils.UserThreadLocal;
import com.itxinfei.eldercare.vo.HealthReportVo;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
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

/**
 * AI 健康报告控制器（管理端，14.5 FR-3.26.02）。
 * <p>
 * 报告须由已完成评估生成；支持非流式与 SSE 流式；签署走 CAS。
 * 接口资源仅登记 GET/POST/PUT，删除与重新生成统一走 PUT。
 *
 * @author itxinfei-eldercare
 */
@Slf4j
@Api(tags = "AI健康报告")
@RestController
@Validated
@RequestMapping("/health-report")
public class HealthReportController {

    /** SSE 超时时间（毫秒） */
    private static final long SSE_TIMEOUT_MS = Duration.ofMinutes(5).toMillis();

    @Resource
    private HealthReportService healthReportService;

    /**
     * 报告台账分页。
     */
    @ApiOperation(value = "报告分页")
    @GetMapping("/page")
    public ResponseResult<PageResponse<HealthReportVo>> page(
            @RequestParam(value = "pageNum", defaultValue = "1") Integer pageNum,
            @RequestParam(value = "pageSize", defaultValue = "10") Integer pageSize,
            String keyword, String reportStatus) {
        HealthReportSuggested query = new HealthReportSuggested();
        query.setKeyword(keyword);
        query.setReportStatus(reportStatus);
        return ResponseResult.success(healthReportService.page(query, pageNum, pageSize));
    }

    /**
     * 报告详情。
     */
    @ApiOperation(value = "报告详情")
    @GetMapping("/{id}")
    public ResponseResult<HealthReportVo> detail(@PathVariable("id") Long id) {
        return ResponseResult.success(healthReportService.detail(id));
    }

    /**
     * 非流式生成报告（幂等；forceRegenerate=true 时版本 +1）。
     */
    @ApiOperation(value = "生成报告（非流式）")
    @OperationLog(module = "健康报告", operation = "生成报告")
    @PostMapping("/generate")
    public ResponseResult<HealthReportVo> generate(@Valid @RequestBody HealthReportGenerateDto dto) {
        if (isStream(dto)) {
            return ResponseResult.error("流式生成请使用 /health-report/stream（SSE）");
        }
        return ResponseResult.success(healthReportService.generate(dto, UserThreadLocal.getMgtUserId()));
    }

    /**
     * 流式生成报告（SSE）。
     */
    @ApiOperation(value = "生成报告（流式SSE）")
    @OperationLog(module = "健康报告", operation = "流式生成报告")
    @PostMapping(value = "/stream", produces = "text/event-stream;charset=UTF-8")
    public SseEmitter stream(@Valid @RequestBody HealthReportGenerateDto dto) {
        SseEmitter emitter = new SseEmitter(SSE_TIMEOUT_MS);
        Long userId = UserThreadLocal.getMgtUserId();
        try {
            healthReportService.stream(dto, userId,
                    chunk -> safeSend(emitter, chunk),
                    () -> safeComplete(emitter),
                    err -> safeError(emitter, err));
        } catch (Exception e) {
            log.error("健康报告流式接口异常", e);
            emitter.completeWithError(e);
        }
        return emitter;
    }

    /**
     * 医生复核签署。
     */
    @ApiOperation(value = "复核签署")
    @OperationLog(module = "健康报告", operation = "复核签署")
    @PutMapping("/sign/{id}")
    public ResponseResult<HealthReportVo> sign(@PathVariable("id") Long id) {
        return ResponseResult.success(healthReportService.sign(id, UserThreadLocal.getMgtUserId()));
    }

    /**
     * 删除报告（接口资源仅登记 PUT/health-report/**，故用 PUT）。
     */
    @ApiOperation(value = "删除报告")
    @OperationLog(module = "健康报告", operation = "删除报告")
    @PutMapping("/remove")
    public ResponseResult<Void> remove(@RequestParam("ids") Long[] ids) {
        healthReportService.remove(ids);
        return ResponseResult.success();
    }

    private boolean isStream(HealthReportGenerateDto dto) {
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
