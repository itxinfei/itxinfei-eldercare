package com.itxinfei.eldercare.mapper;

import com.github.pagehelper.Page;
import com.itxinfei.eldercare.entity.MaterialStock;
import com.itxinfei.eldercare.vo.StockStatVo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 库存台账 Mapper（FR-3.19.02 / FR-3.19.03）
 *
 * @author itxinfei-eldercare
 */
@Mapper
public interface StockMapper {

    /**
     * 入库：按 material_id + location_id 累加库存（不存在则插入）
     */
    int upsertIncrease(@Param("materialId") Long materialId,
                       @Param("locationId") Long locationId,
                       @Param("quantity") Integer quantity);

    /**
     * 出库：条件扣减，quantity >= 需扣数量 才成功（防超卖），返回影响行数
     */
    int deduct(@Param("materialId") Long materialId,
               @Param("locationId") Long locationId,
               @Param("quantity") Integer quantity);

    /**
     * 实时库存分页（联物资/库位/仓库）
     */
    Page<MaterialStock> selectPage(MaterialStock query);

    /**
     * 低库存预警（quantity <= safety_stock；派生 warnLevel：0 正常 / 1 低库存 / 2 缺货）
     */
    Page<MaterialStock> selectWarning(MaterialStock query);

    /**
     * 统计：按仓库汇总（数量/种类）
     */
    List<StockStatVo> sumByWarehouse();

    /**
     * 统计：按分类汇总（数量/种类）
     */
    List<StockStatVo> sumByCategory();
}
