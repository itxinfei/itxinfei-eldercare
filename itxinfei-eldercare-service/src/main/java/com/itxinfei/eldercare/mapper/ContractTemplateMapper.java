package com.itxinfei.eldercare.mapper;

import com.github.pagehelper.Page;
import com.itxinfei.eldercare.entity.ContractTemplate;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 合同模板 Mapper（FR-3.20.01）
 *
 * @author itxinfei-eldercare
 */
@Mapper
public interface ContractTemplateMapper {

    Page<ContractTemplate> selectPage(ContractTemplate query);

    List<ContractTemplate> selectList(ContractTemplate query);

    /**
     * 启用模板列表（供续签扫描 / 签约引用选择）
     */
    List<ContractTemplate> selectEnabledList();

    ContractTemplate selectById(@Param("id") Long id);

    /**
     * 同编码计数（排除自身 id，仅未删除）
     */
    int countByCode(@Param("templateCode") String templateCode, @Param("id") Long id);

    int insert(ContractTemplate entity);

    int updateById(ContractTemplate entity);

    /**
     * 发布/启停：状态 + 版本号（版本在服务层计算）
     */
    int updateStatus(@Param("id") Long id,
                     @Param("status") Integer status,
                     @Param("version") String version,
                     @Param("updateBy") Long updateBy);

    int deleteByIds(@Param("ids") Long[] ids);
}
