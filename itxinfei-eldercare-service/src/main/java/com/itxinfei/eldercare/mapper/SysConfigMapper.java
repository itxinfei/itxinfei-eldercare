package com.itxinfei.eldercare.mapper;

import com.github.pagehelper.Page;
import com.itxinfei.eldercare.entity.SysConfig;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 系统参数 Mapper
 *
 * @author itxinfei-eldercare
 */
@Mapper
public interface SysConfigMapper {

    List<SysConfig> selectList(SysConfig query);

    Page<SysConfig> selectPage(SysConfig query);

    SysConfig selectById(@Param("id") Long id);

    SysConfig selectByKey(@Param("configKey") String configKey);

    int insert(SysConfig entity);

    int updateById(SysConfig entity);

    int deleteByIds(@Param("ids") Long[] ids);
}
