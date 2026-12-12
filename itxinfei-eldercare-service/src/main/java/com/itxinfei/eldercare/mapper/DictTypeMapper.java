package com.itxinfei.eldercare.mapper;

import com.github.pagehelper.Page;
import com.itxinfei.eldercare.entity.DictType;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 字典类型 Mapper
 *
 * @author itxinfei-eldercare
 */
@Mapper
public interface DictTypeMapper {

    List<DictType> selectList(DictType query);

    Page<DictType> selectPage(DictType query);

    DictType selectById(@Param("id") Long id);

    DictType selectByType(@Param("dictType") String dictType);

    int insert(DictType entity);

    int updateById(DictType entity);

    int deleteByIds(@Param("ids") Long[] ids);
}
