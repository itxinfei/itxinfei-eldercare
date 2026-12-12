package com.itxinfei.eldercare.mapper;

import com.github.pagehelper.Page;
import com.itxinfei.eldercare.entity.OpsRuleConfigLog;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 配置变更审计 Mapper
 *
 * @author itxinfei-eldercare
 */
@Mapper
public interface OpsRuleConfigLogMapper {

    int insert(OpsRuleConfigLog log);

    List<OpsRuleConfigLog> selectList(OpsRuleConfigLog query);

    List<OpsRuleConfigLog> selectByRuleCode(@Param("ruleCode") String ruleCode);

    Page<OpsRuleConfigLog> selectPage(OpsRuleConfigLog query);
}
