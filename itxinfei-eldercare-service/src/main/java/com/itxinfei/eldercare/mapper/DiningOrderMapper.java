package com.itxinfei.eldercare.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.github.pagehelper.Page;
import com.itxinfei.eldercare.entity.DiningOrder;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 点餐记录 Mapper。
 */
@Mapper
public interface DiningOrderMapper extends BaseMapper<DiningOrder> {

    /**
     * 分页查询
     *
     * @param elderName 老人姓名（模糊）
     * @param mealTime  餐次
     * @param status    状态
     * @return 分页结果
     */
    Page<DiningOrder> page(@Param("elderName") String elderName, @Param("mealTime") String mealTime,
                           @Param("status") Integer status);

}
