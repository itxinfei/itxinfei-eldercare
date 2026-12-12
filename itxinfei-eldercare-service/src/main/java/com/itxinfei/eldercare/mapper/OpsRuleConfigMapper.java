package com.itxinfei.eldercare.mapper;

import com.github.pagehelper.Page;
import com.itxinfei.eldercare.entity.OpsRuleConfig;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 运营规则配置 Mapper
 *
 * @author itxinfei-eldercare
 */
@Mapper
public interface OpsRuleConfigMapper {

    /**
     * 条件查询（分页由 PageHelper 控制）
     */
    List<OpsRuleConfig> selectList(OpsRuleConfig query);

    OpsRuleConfig selectById(@Param("id") Long id);

    OpsRuleConfig selectByCode(@Param("ruleCode") String ruleCode);

    int insert(OpsRuleConfig entity);

    int updateById(OpsRuleConfig entity);

    int deleteByIds(@Param("ids") Long[] ids);

    /**
     * 分页查询（返回 Page，供 PageResponse.of 使用）
     */
    Page<OpsRuleConfig> selectPage(OpsRuleConfig query);
}
