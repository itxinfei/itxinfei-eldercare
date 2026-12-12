package com.itxinfei.eldercare.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.github.pagehelper.Page;
import com.itxinfei.eldercare.entity.Dish;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 菜品 Mapper。
 */
@Mapper
public interface DishMapper extends BaseMapper<Dish> {

    /**
     * 分页查询
     *
     * @param dishName 菜品名称（模糊）
     * @param category 分类
     * @return 分页结果
     */
    Page<Dish> page(@Param("dishName") String dishName, @Param("category") String category);

    /**
     * 查询全部启用的菜品
     *
     * @return 菜品列表
     */
    List<Dish> selectAllEnabled();

    /**
     * 按ID集合查询
     *
     * @param ids ID集合
     * @return 菜品列表
     */
    List<Dish> selectByIds(@Param("ids") List<Long> ids);

}
