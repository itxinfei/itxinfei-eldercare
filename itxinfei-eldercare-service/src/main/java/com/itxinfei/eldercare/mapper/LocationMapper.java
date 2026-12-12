package com.itxinfei.eldercare.mapper;

import com.github.pagehelper.Page;
import com.itxinfei.eldercare.entity.Location;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 库位 Mapper（FR-3.19.02）
 *
 * @author itxinfei-eldercare
 */
@Mapper
public interface LocationMapper {

    Page<Location> selectPage(Location query);

    List<Location> selectList(Location query);

    List<Location> selectEnabledList();

    Location selectById(@Param("id") Long id);

    /**
     * 同编码库位计数（只看未删除记录，排除自身 id）
     */
    int countByCode(@Param("locationCode") String locationCode, @Param("id") Long id);

    int insert(Location entity);

    int updateById(Location entity);

    int deleteByIds(@Param("ids") Long[] ids);
}
