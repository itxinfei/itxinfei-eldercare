package com.itxinfei.eldercare.service.impl;

import cn.hutool.core.util.ObjectUtil;
import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.entity.Material;
import com.itxinfei.eldercare.entity.MaterialCategory;
import com.itxinfei.eldercare.entity.Supplier;
import com.itxinfei.eldercare.exception.BaseException;
import com.itxinfei.eldercare.mapper.MaterialCategoryMapper;
import com.itxinfei.eldercare.mapper.MaterialMapper;
import com.itxinfei.eldercare.mapper.SupplierMapper;
import com.itxinfei.eldercare.service.MaterialMasterService;
import com.itxinfei.eldercare.utils.UserThreadLocal;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jakarta.annotation.Resource;
import java.util.List;

/**
 * 物资主数据服务实现（FR-3.19.01）
 *
 * @author itxinfei-eldercare
 */
@Slf4j
@Service
public class MaterialMasterServiceImpl implements MaterialMasterService {

    /** 状态：启用 */
    private static final int STATUS_ENABLED = 1;

    @Resource
    private MaterialCategoryMapper categoryMapper;
    @Resource
    private SupplierMapper supplierMapper;
    @Resource
    private MaterialMapper materialMapper;

    // ==================== 分类 ====================

    @Override
    public PageResponse<MaterialCategory> categoryPage(MaterialCategory query, Integer pageNum, Integer pageSize) {
        PageHelper.startPage(pageNum, pageSize);
        Page<MaterialCategory> page = categoryMapper.selectPage(query);
        return PageResponse.of(page, MaterialCategory.class);
    }

    @Override
    public List<MaterialCategory> categoryList(MaterialCategory query) {
        return categoryMapper.selectList(query);
    }

    @Override
    public MaterialCategory getCategory(Long id) {
        MaterialCategory entity = categoryMapper.selectById(id);
        if (entity == null) {
            throw new BaseException("物资分类不存在");
        }
        return entity;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void addCategory(MaterialCategory entity) {
        if (ObjectUtil.isEmpty(entity.getCategoryName())) {
            throw new BaseException("分类名称不能为空");
        }
        if (categoryMapper.countByName(entity.getCategoryName(), null) > 0) {
            throw new BaseException("分类名称已存在：" + entity.getCategoryName());
        }
        Long parentId = entity.getParentId() == null ? 0L : entity.getParentId();
        if (parentId != 0L) {
            // 仅支持两级：父分类必须是一级分类，避免出现三级
            MaterialCategory parent = categoryMapper.selectById(parentId);
            if (parent == null) {
                throw new BaseException("上级分类不存在");
            }
            if (parent.getParentId() != null && parent.getParentId() != 0L) {
                throw new BaseException("分类仅支持两级，不能选择三级分类作为上级");
            }
        }
        Long userId = UserThreadLocal.getMgtUserId();
        entity.setParentId(parentId);
        entity.setStatus(entity.getStatus() == null ? STATUS_ENABLED : entity.getStatus());
        entity.setSortNo(entity.getSortNo() == null ? 0 : entity.getSortNo());
        entity.setCreateBy(userId);
        entity.setUpdateBy(userId);
        categoryMapper.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateCategory(MaterialCategory entity) {
        if (entity.getId() == null) {
            throw new BaseException("分类id不能为空");
        }
        MaterialCategory old = categoryMapper.selectById(entity.getId());
        if (old == null) {
            throw new BaseException("物资分类不存在");
        }
        if (ObjectUtil.isNotEmpty(entity.getCategoryName())
                && categoryMapper.countByName(entity.getCategoryName(), entity.getId()) > 0) {
            throw new BaseException("分类名称已存在：" + entity.getCategoryName());
        }
        if (entity.getId().equals(entity.getParentId())) {
            throw new BaseException("上级分类不能是自己");
        }
        entity.setUpdateBy(UserThreadLocal.getMgtUserId());
        categoryMapper.updateById(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteCategories(Long[] ids) {
        if (ids == null || ids.length == 0) {
            throw new BaseException("请选择要删除的分类");
        }
        // 有子分类时不允许删除，避免孤儿数据
        for (Long id : ids) {
            MaterialCategory probe = new MaterialCategory();
            probe.setParentId(id);
            if (!categoryMapper.selectList(probe).isEmpty()) {
                throw new BaseException("该分类下存在子分类，请先删除子分类");
            }
        }
        categoryMapper.deleteByIds(ids);
    }

    // ==================== 供应商 ====================

    @Override
    public PageResponse<Supplier> supplierPage(Supplier query, Integer pageNum, Integer pageSize) {
        PageHelper.startPage(pageNum, pageSize);
        Page<Supplier> page = supplierMapper.selectPage(query);
        return PageResponse.of(page, Supplier.class);
    }

    @Override
    public List<Supplier> supplierList(Supplier query) {
        return supplierMapper.selectList(query);
    }

    @Override
    public List<Supplier> supplierEnabledList() {
        return supplierMapper.selectEnabledList();
    }

    @Override
    public Supplier getSupplier(Long id) {
        Supplier entity = supplierMapper.selectById(id);
        if (entity == null) {
            throw new BaseException("供应商不存在");
        }
        return entity;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void addSupplier(Supplier entity) {
        if (ObjectUtil.isEmpty(entity.getSupplierName())) {
            throw new BaseException("供应商名称不能为空");
        }
        if (supplierMapper.countByName(entity.getSupplierName(), null) > 0) {
            throw new BaseException("供应商名称已存在：" + entity.getSupplierName());
        }
        Long userId = UserThreadLocal.getMgtUserId();
        entity.setStatus(entity.getStatus() == null ? STATUS_ENABLED : entity.getStatus());
        entity.setCreateBy(userId);
        entity.setUpdateBy(userId);
        supplierMapper.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateSupplier(Supplier entity) {
        if (entity.getId() == null) {
            throw new BaseException("供应商id不能为空");
        }
        Supplier old = supplierMapper.selectById(entity.getId());
        if (old == null) {
            throw new BaseException("供应商不存在");
        }
        if (ObjectUtil.isNotEmpty(entity.getSupplierName())
                && supplierMapper.countByName(entity.getSupplierName(), entity.getId()) > 0) {
            throw new BaseException("供应商名称已存在：" + entity.getSupplierName());
        }
        entity.setUpdateBy(UserThreadLocal.getMgtUserId());
        supplierMapper.updateById(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteSuppliers(Long[] ids) {
        if (ids == null || ids.length == 0) {
            throw new BaseException("请选择要删除的供应商");
        }
        supplierMapper.deleteByIds(ids);
    }

    // ==================== 物资 ====================

    @Override
    public PageResponse<Material> materialPage(Material query, Integer pageNum, Integer pageSize) {
        PageHelper.startPage(pageNum, pageSize);
        Page<Material> page = materialMapper.selectPage(query);
        return PageResponse.of(page, Material.class);
    }

    @Override
    public List<Material> materialList(Material query) {
        return materialMapper.selectList(query);
    }

    @Override
    public List<Material> materialEnabledList() {
        return materialMapper.selectEnabledList();
    }

    @Override
    public Material getMaterial(Long id) {
        Material entity = materialMapper.selectById(id);
        if (entity == null) {
            throw new BaseException("物资不存在");
        }
        return entity;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void addMaterial(Material entity) {
        validateMaterial(entity, null);
        if (materialMapper.selectByCode(entity.getMaterialCode()) != null) {
            throw new BaseException("物资编码已存在：" + entity.getMaterialCode());
        }
        Long userId = UserThreadLocal.getMgtUserId();
        entity.setStatus(entity.getStatus() == null ? STATUS_ENABLED : entity.getStatus());
        entity.setSafetyStock(entity.getSafetyStock() == null ? 0 : entity.getSafetyStock());
        entity.setCreateBy(userId);
        entity.setUpdateBy(userId);
        materialMapper.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateMaterial(Material entity) {
        if (entity.getId() == null) {
            throw new BaseException("物资id不能为空");
        }
        Material old = materialMapper.selectById(entity.getId());
        if (old == null) {
            throw new BaseException("物资不存在");
        }
        validateMaterial(entity, old);
        // 乐观锁：前端须带回 version，冲突时提示刷新
        if (entity.getVersion() == null) {
            throw new BaseException("缺少版本号，请刷新后重试");
        }
        int rows = materialMapper.updateByIdWithVersion(entity);
        if (rows == 0) {
            throw new BaseException("物资信息已变更，请刷新后重试");
        }
    }

    /**
     * 物资字段与关联存在性校验（新增/更新共用）
     */
    private void validateMaterial(Material entity, Material old) {
        if (ObjectUtil.isEmpty(entity.getMaterialCode())) {
            throw new BaseException("物资编码不能为空");
        }
        if (ObjectUtil.isEmpty(entity.getMaterialName())) {
            throw new BaseException("物资名称不能为空");
        }
        if (ObjectUtil.isNotEmpty(entity.getCategoryId())) {
            MaterialCategory category = categoryMapper.selectById(entity.getCategoryId());
            if (category == null) {
                throw new BaseException("所选分类不存在");
            }
            if (category.getStatus() != null && category.getStatus() == 0) {
                throw new BaseException("所选分类已停用，请重新选择");
            }
        }
        if (ObjectUtil.isNotEmpty(entity.getSupplierId())) {
            Supplier supplier = supplierMapper.selectById(entity.getSupplierId());
            if (supplier == null) {
                throw new BaseException("所选供应商不存在");
            }
            if (supplier.getStatus() != null && supplier.getStatus() == 0) {
                throw new BaseException("所选供应商已停用，请重新选择");
            }
        }
        if (entity.getSafetyStock() != null && entity.getSafetyStock() < 0) {
            throw new BaseException("安全库存不能为负数");
        }
        // 编码改动时校验唯一（未改则跳过）
        if (old == null || !entity.getMaterialCode().equals(old.getMaterialCode())) {
            Material exists = materialMapper.selectByCode(entity.getMaterialCode());
            if (exists != null && (old == null || !exists.getId().equals(old.getId()))) {
                throw new BaseException("物资编码已存在：" + entity.getMaterialCode());
            }
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteMaterials(Long[] ids) {
        if (ids == null || ids.length == 0) {
            throw new BaseException("请选择要删除的物资");
        }
        // FR-3.19.01 F08：被入库/出库引用前应先处理单据；当前阶段（FR-3.19.01）无单据表数据，
        // 引用守卫在 FR-3.19.02 建表后按 inbound_item/outbound_item.material_id 补充。
        materialMapper.deleteByIds(ids);
    }
}
