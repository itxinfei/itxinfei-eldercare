package com.itxinfei.eldercare.mapper;

import com.github.pagehelper.Page;
import com.itxinfei.eldercare.entity.MaterialCategory;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 物资分类 Mapper（FR-3.19.01）
 *
 * @author itxinfei-eldercare
 */
@Mapper
public interface MaterialCategoryMapper {

    Page<MaterialCategory> selectPage(MaterialCategory query);

    List<MaterialCategory> selectList(MaterialCategory query);

    MaterialCategory selectById(@Param("id") Long id);

    /**
     * 同名分类计数（排除自身 id），用于新增/改名前的重复校验
     */
    int countByName(@Param("categoryName") String categoryName, @Param("id") Long id);

    int insert(MaterialCategory entity);

    int updateById(MaterialCategory entity);

    int deleteByIds(@Param("ids") Long[] ids);
}
