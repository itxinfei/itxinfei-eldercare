package com.itxinfei.xfyl.service.impl;

import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import com.itxinfei.xfyl.base.PageResponse;
import com.itxinfei.xfyl.entity.OperationLog;
import com.itxinfei.xfyl.mapper.OperationLogMapper;
import com.itxinfei.xfyl.service.OperationLogService;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Service;

/**
 * 操作日志 ServiceImpl（FR-3.22.01）
 *
 * @author xfyl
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
