package com.itxinfei.eldercare.service.impl;

import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.entity.LoginLog;
import com.itxinfei.eldercare.mapper.LoginLogMapper;
import com.itxinfei.eldercare.service.LoginLogService;
import com.itxinfei.eldercare.utils.MaskUtil;
import jakarta.annotation.Resource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import jakarta.servlet.http.HttpServletRequest;

/**
 * 登录日志 ServiceImpl（FR-3.22.02）
 *
 * <p>写入失败仅告警、不抛出，避免影响登录/登出主流程（口径拍板 sync_safe）。
 *
 * @author itxinfei-eldercare
 */
@Service
public class LoginLogServiceImpl implements LoginLogService {

    private static final Logger log = LoggerFactory.getLogger(LoginLogServiceImpl.class);

    /** UA 入库长度上限（列 varchar(500)），超出截断 */
    private static final int MAX_UA_LENGTH = 500;

    @Resource
    private LoginLogMapper loginLogMapper;

    @Override
    public PageResponse<LoginLog> page(LoginLog query, Integer pageNum, Integer pageSize) {
        PageHelper.startPage(pageNum, pageSize);
        Page<LoginLog> page = loginLogMapper.selectPage(query);
        return PageResponse.of(page, LoginLog.class);
    }

    @Override
    public LoginLog getById(Long id) {
        return loginLogMapper.selectById(id);
    }

    @Override
    public void record(String username, Integer eventType, String failReason) {
        if (username == null || username.isEmpty() || eventType == null) {
            return;
        }
        try {
            LoginLog entity = new LoginLog();
            entity.setUsername(username);
            entity.setEventType(eventType);
            entity.setFailReason(truncate(MaskUtil.maskPlaintext(failReason), 255));
            HttpServletRequest request = currentRequest();
            if (request != null) {
                entity.setIp(clientIp(request));
                entity.setUserAgent(truncate(request.getHeader("User-Agent"), MAX_UA_LENGTH));
            }
            loginLogMapper.insert(entity);
        } catch (Exception e) {
            // 日志失败不回滚、不阻断主业务（口径拍板 sync_safe）
            log.warn("登录日志写入失败，已忽略: username={}, eventType={}", username, eventType, e);
        }
    }

    private HttpServletRequest currentRequest() {
        try {
            ServletRequestAttributes attributes =
                    (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
            return attributes == null ? null : attributes.getRequest();
        } catch (Exception e) {
            return null;
        }
    }

    /** 来源 IP：优先 x-forwarded-for 首个，其次 remoteAddr（本地开发口径，生产代理规则待确认 Q-179） */
    private String clientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("x-forwarded-for");
        if (forwarded != null && !forwarded.isEmpty()) {
            return truncate(forwarded.split(",")[0].trim(), 64);
        }
        return truncate(request.getRemoteAddr(), 64);
    }

    private String truncate(String value, int max) {
        if (value == null) {
            return null;
        }
        return value.length() <= max ? value : value.substring(0, max);
    }
}
