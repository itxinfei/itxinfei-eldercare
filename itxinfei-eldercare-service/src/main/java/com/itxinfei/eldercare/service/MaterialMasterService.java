package com.itxinfei.eldercare.service;

import com.github.pagehelper.Page;
import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.entity.Material;
import com.itxinfei.eldercare.entity.MaterialCategory;
import com.itxinfei.eldercare.entity.Supplier;

import java.util.List;

/**
 * 物资主数据服务（FR-3.19.01 / 14.5.87）：物资分类 / 供应商 / 物资档案。
 *
 * <p>口径：v1.1-20 建议值（待业务确认 Q-166）；物资编码与供应商名称唯一（DB 唯一索引兜底 +
 * 新增前显式校验）；状态 0 停用 / 1 启用。
 *
 * @author itxinfei-eldercare
 */
public interface MaterialMasterService {

    // ---------- 分类 ----------

    PageResponse<MaterialCategory> categoryPage(MaterialCategory query, Integer pageNum, Integer pageSize);

    List<MaterialCategory> categoryList(MaterialCategory query);

    MaterialCategory getCategory(Long id);

    void addCategory(MaterialCategory entity);

    void updateCategory(MaterialCategory entity);

    void deleteCategories(Long[] ids);

    // ---------- 供应商 ----------

    PageResponse<Supplier> supplierPage(Supplier query, Integer pageNum, Integer pageSize);

    List<Supplier> supplierList(Supplier query);

    List<Supplier> supplierEnabledList();

    Supplier getSupplier(Long id);

    void addSupplier(Supplier entity);

    void updateSupplier(Supplier entity);

    void deleteSuppliers(Long[] ids);

    // ---------- 物资 ----------

    PageResponse<Material> materialPage(Material query, Integer pageNum, Integer pageSize);

    List<Material> materialList(Material query);

    List<Material> materialEnabledList();

    Material getMaterial(Long id);

    void addMaterial(Material entity);

    void updateMaterial(Material entity);

    void deleteMaterials(Long[] ids);
}
