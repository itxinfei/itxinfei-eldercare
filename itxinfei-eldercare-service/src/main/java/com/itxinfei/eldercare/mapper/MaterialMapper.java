package com.itxinfei.eldercare.mapper;

import com.github.pagehelper.Page;
import com.itxinfei.eldercare.entity.Material;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 物资档案 Mapper（FR-3.19.01）
 *
 * @author itxinfei-eldercare
 */
@Mapper
public interface MaterialMapper {

    Page<Material> selectPage(Material query);

    List<Material> selectList(Material query);

    /**
     * 启用状态的物资列表（供入库/出库选择使用）
     */
    List<Material> selectEnabledList();

    Material selectById(@Param("id") Long id);

    Material selectByCode(@Param("materialCode") String materialCode);

    int insert(Material entity);

    /**
     * 乐观锁更新：WHERE id = #{id} AND version = #{version}，set version = version + 1
     *
     * @return 影响行数，0 表示版本冲突
     */
    int updateByIdWithVersion(Material entity);

    int deleteByIds(@Param("ids") Long[] ids);
}
