package com.itxinfei.eldercare.mapper;

import com.github.pagehelper.Page;
import com.itxinfei.eldercare.entity.DictData;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 字典数据 Mapper
 *
 * @author itxinfei-eldercare
 */
@Mapper
public interface DictDataMapper {

    List<DictData> selectList(DictData query);

    Page<DictData> selectPage(DictData query);

    DictData selectById(@Param("id") Long id);

    int insert(DictData entity);

    int updateById(DictData entity);

    int deleteByIds(@Param("ids") Long[] ids);
}
