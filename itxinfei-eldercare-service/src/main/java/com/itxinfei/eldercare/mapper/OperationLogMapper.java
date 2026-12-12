package com.itxinfei.eldercare.mapper;

import com.github.pagehelper.Page;
import com.itxinfei.eldercare.entity.OperationLog;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 操作日志 Mapper（FR-3.22.01，追加只读）
 *
 * @author itxinfei-eldercare
 */
@Mapper
public interface OperationLogMapper {

    /**
     * 追加一条操作日志
     */
    int insert(OperationLog operationLog);

    /**
     * 分页查询（module / operatorName / 时间范围）
     */
    Page<OperationLog> selectPage(OperationLog query);

    /**
     * 主键查询
     */
    OperationLog selectById(@Param("id") Long id);
}
