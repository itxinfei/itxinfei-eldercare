package com.itxinfei.eldercare.service;

import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.entity.OperationLog;

/**
 * 操作日志 Service（FR-3.22.01，追加只读）
 *
 * @author itxinfei-eldercare
 */
public interface OperationLogService {

    /**
     * 分页查询（module / operatorName / 时间范围）
     */
    PageResponse<OperationLog> page(OperationLog query, Integer pageNum, Integer pageSize);

    /**
     * 主键查询
     */
    OperationLog getById(Long id);

    /**
     * 追加一条日志（供切面调用；仅追加）
     */
    void save(OperationLog operationLog);
}
