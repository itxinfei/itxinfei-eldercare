package com.itxinfei.xfyl.mapper;

import com.github.pagehelper.Page;
import com.itxinfei.xfyl.entity.OpsRuleConfigLog;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 配置变更审计 Mapper
 *
 * @author xfyl
 */
@Mapper
public interface OpsRuleConfigLogMapper {

    int insert(OpsRuleConfigLog log);

    List<OpsRuleConfigLog> selectList(OpsRuleConfigLog query);

    List<OpsRuleConfigLog> selectByRuleCode(@Param("ruleCode") String ruleCode);

    Page<OpsRuleConfigLog> selectPage(OpsRuleConfigLog query);
}
