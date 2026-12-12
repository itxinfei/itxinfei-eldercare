package com.itxinfei.eldercare.mapper;

import com.github.pagehelper.Page;
import com.itxinfei.eldercare.entity.Warehouse;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 仓库 Mapper（FR-3.19.02）
 *
 * @author itxinfei-eldercare
 */
@Mapper
public interface WarehouseMapper {

    Page<Warehouse> selectPage(Warehouse query);

    List<Warehouse> selectList(Warehouse query);

    List<Warehouse> selectEnabledList();

    Warehouse selectById(@Param("id") Long id);

    /**
     * 同名仓库计数（只看未删除记录，排除自身 id）
     */
    int countByName(@Param("warehouseName") String warehouseName, @Param("id") Long id);

    int insert(Warehouse entity);

    int updateById(Warehouse entity);

    int deleteByIds(@Param("ids") Long[] ids);
}
