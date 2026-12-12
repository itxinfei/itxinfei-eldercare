package com.itxinfei.eldercare.mapper;

import com.github.pagehelper.Page;
import com.itxinfei.eldercare.entity.HazardElement;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 重大事故隐患要素库 Mapper（14.5.124 / FR-3.30.07）。
 *
 * @author itxinfei-eldercare
 */
@Mapper
public interface HazardElementMapper {

    int insert(HazardElement entity);

    /** 修改可配字段（element_code 不允许改，避免与历史核查记录脱节） */
    int updateConfig(HazardElement entity);

    HazardElement selectById(@Param("id") Long id);

    /** 要素编码是否已存在（新增时校验） */
    int countByCode(@Param("elementCode") String elementCode);

    Page<HazardElement> selectPage(HazardElement query);
}
