package com.itxinfei.eldercare.service;

import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.dto.DiningOrderDto;
import com.itxinfei.eldercare.vo.DiningOrderVo;

/**
 * 点餐记录服务接口。
 */
public interface DiningOrderService {

    /**
     * 分页查询点餐记录。
     *
     * @param pageNum   页码
     * @param pageSize  每页数量
     * @param elderName 老人姓名（模糊）
     * @param mealTime  餐次
     * @param status    状态
     * @return 分页结果
     */
    PageResponse<DiningOrderVo> page(Integer pageNum, Integer pageSize, String elderName, String mealTime, Integer status);

    /**
     * 新增点餐记录（单价按菜品/套餐价格自动回填并计算金额）。
     *
     * @param diningOrderDto 点餐记录
     */
    void insert(DiningOrderDto diningOrderDto);

    /**
     * 更新点餐记录状态。
     *
     * @param id     主键
     * @param status 目标状态：1 已确认，2 已完成，3 已取消
     */
    void updateStatus(Long id, Integer status);

    /**
     * 删除点餐记录。
     *
     * @param id 主键
     */
    void delete(Long id);

    /**
     * 查询点餐记录详情。
     *
     * @param id 主键
     * @return 点餐记录
     */
    DiningOrderVo detail(Long id);

}
