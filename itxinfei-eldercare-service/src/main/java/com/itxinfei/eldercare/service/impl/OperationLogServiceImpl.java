package com.itxinfei.eldercare.service.impl;

import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.entity.OperationLog;
import com.itxinfei.eldercare.mapper.OperationLogMapper;
import com.itxinfei.eldercare.service.OperationLogService;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Service;

/**
 * 操作日志 ServiceImpl（FR-3.22.01）
 *
 * @author itxinfei-eldercare
 */
@Service
public class OperationLogServiceImpl implements OperationLogService {

    @Resource
    private OperationLogMapper operationLogMapper;

    @Override
    public PageResponse<OperationLog> page(OperationLog query, Integer pageNum, Integer pageSize) {
        PageHelper.startPage(pageNum, pageSize);
        Page<OperationLog> page = operationLogMapper.selectPage(query);
        return PageResponse.of(page, OperationLog.class);
    }

    @Override
    public OperationLog getById(Long id) {
        return operationLogMapper.selectById(id);
    }

    @Override
    public void save(OperationLog operationLog) {
        operationLogMapper.insert(operationLog);
    }
}
