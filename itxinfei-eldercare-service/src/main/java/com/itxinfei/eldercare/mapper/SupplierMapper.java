package com.itxinfei.eldercare.mapper;

import com.github.pagehelper.Page;
import com.itxinfei.eldercare.entity.Supplier;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 供应商 Mapper（FR-3.19.01）
 *
 * @author itxinfei-eldercare
 */
@Mapper
public interface SupplierMapper {

    Page<Supplier> selectPage(Supplier query);

    List<Supplier> selectList(Supplier query);

    /**
     * 启用状态的供应商列表（供物资档案绑定下拉使用）
     */
    List<Supplier> selectEnabledList();

    Supplier selectById(@Param("id") Long id);

    /**
     * 同名供应商计数（排除自身 id）
     */
    int countByName(@Param("supplierName") String supplierName, @Param("id") Long id);

    int insert(Supplier entity);

    int updateById(Supplier entity);

    int deleteByIds(@Param("ids") Long[] ids);
}
