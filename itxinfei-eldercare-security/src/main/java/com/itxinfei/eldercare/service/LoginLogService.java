package com.itxinfei.eldercare.service;

import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.entity.LoginLog;

/**
 * 登录日志 Service（FR-3.22.02，追加只读）
 *
 * @author itxinfei-eldercare
 */
public interface LoginLogService {

    /**
     * 分页查询（username / eventType / 时间范围）
     */
    PageResponse<LoginLog> page(LoginLog query, Integer pageNum, Integer pageSize);

    /**
     * 主键查询
     */
    LoginLog getById(Long id);

    /**
     * 记录一条登录事件（0 成功 / 1 失败 / 2 登出）。
     * try-catch 隔离：日志失败不阻断认证主流程；失败原因按建议口径不含明文口令。
     *
     * @param username   账号
     * @param eventType  事件类型
     * @param failReason 失败原因（可空）
     */
    void record(String username, Integer eventType, String failReason);
}
