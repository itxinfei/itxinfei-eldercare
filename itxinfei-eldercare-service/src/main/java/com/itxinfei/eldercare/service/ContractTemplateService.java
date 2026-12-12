package com.itxinfei.eldercare.service;

import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.entity.ContractTemplate;

import java.util.List;

/**
 * 合同模板服务（FR-3.20.01 / 14.5.94，建议值待 Q-181/Q-182）
 *
 * @author itxinfei-eldercare
 */
public interface ContractTemplateService {

    PageResponse<ContractTemplate> page(ContractTemplate query, Integer pageNum, Integer pageSize);

    List<ContractTemplate> list(ContractTemplate query);

    /**
     * 启用模板列表（供续签扫描引用）
     */
    List<ContractTemplate> enabledList();

    ContractTemplate getById(Long id);

    void add(ContractTemplate entity);

    void edit(ContractTemplate entity);

    /**
     * 发布：0 草稿 / 2 停用 → 1 启用；版本末位 +1
     */
    void publish(Long id);

    /**
     * 停用：1 → 2
     */
    void disable(Long id);

    /**
     * 重新启用：2 → 1（不递增版本）
     */
    void enable(Long id);

    void delete(Long[] ids);
}
