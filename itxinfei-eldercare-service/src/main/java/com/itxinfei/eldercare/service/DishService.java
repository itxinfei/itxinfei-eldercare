package com.itxinfei.eldercare.service;

import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.dto.DishDto;
import com.itxinfei.eldercare.vo.DishVo;

import java.util.List;

/**
 * 菜品服务接口。
 */
public interface DishService {

    /**
     * 分页查询菜品。
     *
     * @param pageNum  页码
     * @param pageSize 每页数量
     * @param dishName 菜品名称（模糊）
     * @param category 分类
     * @return 分页结果
     */
    PageResponse<DishVo> page(Integer pageNum, Integer pageSize, String dishName, String category);

    /**
     * 新增菜品。
     *
     * @param dishDto 菜品
     */
    void insert(DishDto dishDto);

    /**
     * 修改菜品。
     *
     * @param id      主键
     * @param dishDto 菜品
     */
    void update(Long id, DishDto dishDto);

    /**
     * 删除菜品。
     *
     * @param id 主键
     */
    void delete(Long id);

    /**
     * 查询菜品详情。
     *
     * @param id 主键
     * @return 菜品
     */
    DishVo detail(Long id);

    /**
     * 查询全部启用的菜品（供套餐/点餐选择）。
     *
     * @return 菜品列表
     */
    List<DishVo> listAllEnabled();

}
