package com.itxinfei.eldercare.service;

import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.dto.HealthReportGenerateDto;
import com.itxinfei.eldercare.entity.HealthReportSuggested;
import com.itxinfei.eldercare.vo.HealthReportVo;

import java.util.function.Consumer;

/**
 * AI 健康报告服务（14.5 FR-3.26.02）。
 * <p>
 * 报告须由「已完成」的健康评估生成；同一评估+模板幂等（默认复用既有报告，
 * forceRegenerate 才重新生成并版本 +1）；须医生人工复核签署后生效。
 *
 * @author itxinfei-eldercare
 */
public interface HealthReportService {

    /** 条件分页 */
    PageResponse<HealthReportVo> page(HealthReportSuggested query, Integer pageNum, Integer pageSize);

    /** 详情 */
    HealthReportVo detail(Long id);

    /**
     * 非流式生成（幂等：已存在且未强制重生成时直接返回既有报告）。
     *
     * @param dto    生成请求
     * @param userId 当前用户（生成人）
     * @return 报告（含主键）
     */
    HealthReportVo generate(HealthReportGenerateDto dto, Long userId);

    /**
     * 流式生成：先落「生成中」占位记录，再逐片段回调，最终回填内容与状态。
     *
     * @param dto     生成请求
     * @param userId  当前用户
     * @param onChunk 内容片段回调
     * @param onDone  完成回调
     * @param onError 异常回调
     */
    void stream(HealthReportGenerateDto dto, Long userId,
                Consumer<String> onChunk, Runnable onDone, Consumer<String> onError);

    /**
     * 医生复核签署（仅「待复核」可签署，CAS）。
     *
     * @param id     报告ID
     * @param userId 医生用户
     * @return 签署后的报告
     */
    HealthReportVo sign(Long id, Long userId);

    /** 删除 */
    void remove(Long[] ids);
}
