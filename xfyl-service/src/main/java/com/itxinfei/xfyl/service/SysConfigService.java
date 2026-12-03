package com.itxinfei.xfyl.service;

import com.itxinfei.xfyl.base.PageResponse;
import com.itxinfei.xfyl.dto.SysConfigDto;
import com.itxinfei.xfyl.entity.SysConfig;

/**
 * 系统参数 Service（14.5.91 / FR-3.21.02）
 *
 * @author xfyl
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
