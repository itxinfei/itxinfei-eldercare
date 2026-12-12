package com.itxinfei.eldercare.mapper;

import com.github.pagehelper.Page;
import com.itxinfei.eldercare.entity.LoginLog;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 登录日志 Mapper（FR-3.22.02，追加只读）
 *
 * @author itxinfei-eldercare
 */
@Mapper
public interface LoginLogMapper {

    /**
     * 追加一条登录日志
     */
    int insert(LoginLog loginLog);

    /**
     * 分页查询（username / eventType / 时间范围）
     */
    Page<LoginLog> selectPage(LoginLog query);

    /**
     * 主键查询
     */
    LoginLog selectById(@Param("id") Long id);
}
