package com.itxinfei.eldercare.service;

import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.dto.MealPackageDto;
import com.itxinfei.eldercare.vo.MealPackageVo;

import java.util.List;

/**
 * 餐饮套餐服务接口。
 */
public interface MealPackageService {

    /**
     * 分页查询套餐。
     *
     * @param pageNum     页码
     * @param pageSize    每页数量
     * @param packageName 套餐名称（模糊）
     * @return 分页结果
     */
    PageResponse<MealPackageVo> page(Integer pageNum, Integer pageSize, String packageName);

    /**
     * 新增套餐。
     *
     * @param mealPackageDto 套餐
     */
    void insert(MealPackageDto mealPackageDto);

    /**
     * 修改套餐。
     *
     * @param id             主键
     * @param mealPackageDto 套餐
     */
    void update(Long id, MealPackageDto mealPackageDto);

    /**
     * 删除套餐。
     *
     * @param id 主键
     */
    void delete(Long id);

    /**
     * 查询套餐详情。
     *
     * @param id 主键
     * @return 套餐
     */
    MealPackageVo detail(Long id);

    /**
     * 查询全部启用的套餐（供点餐选择）。
     *
     * @return 套餐列表
     */
    List<MealPackageVo> listAllEnabled();

}
