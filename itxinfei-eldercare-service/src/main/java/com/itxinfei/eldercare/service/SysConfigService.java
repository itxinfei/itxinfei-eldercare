package com.itxinfei.eldercare.service;

import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.dto.SysConfigDto;
import com.itxinfei.eldercare.entity.SysConfig;

/**
 * 系统参数 Service（14.5.91 / FR-3.21.02）
 *
 * @author itxinfei-eldercare
 */
public interface SysConfigService {

    PageResponse<SysConfig> page(SysConfig query, Integer pageNum, Integer pageSize);

    SysConfig getById(Long id);

    /**
     * 运行时按 key 读取启用参数值（供业务模块「配置优先」使用）
     */
    String getValue(String configKey);

    Long save(SysConfigDto dto);

    void update(SysConfigDto dto);

    void remove(Long[] ids);
}
