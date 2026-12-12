package com.itxinfei.eldercare.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.github.pagehelper.Page;
import com.itxinfei.eldercare.entity.MealPackage;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 餐饮套餐 Mapper。
 */
@Mapper
public interface MealPackageMapper extends BaseMapper<MealPackage> {

    /**
     * 分页查询
     *
     * @param packageName 套餐名称（模糊）
     * @return 分页结果
     */
    Page<MealPackage> page(@Param("packageName") String packageName);

    /**
     * 查询全部启用的套餐
     *
     * @return 套餐列表
     */
    List<MealPackage> selectAllEnabled();

}
