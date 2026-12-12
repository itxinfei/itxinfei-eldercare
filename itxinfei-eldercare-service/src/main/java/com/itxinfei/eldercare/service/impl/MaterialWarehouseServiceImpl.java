package com.itxinfei.eldercare.service.impl;

import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.entity.Location;
import com.itxinfei.eldercare.entity.Warehouse;
import com.itxinfei.eldercare.exception.BaseException;
import com.itxinfei.eldercare.mapper.LocationMapper;
import com.itxinfei.eldercare.mapper.WarehouseMapper;
import com.itxinfei.eldercare.service.MaterialWarehouseService;
import com.itxinfei.eldercare.utils.UserThreadLocal;
import org.springframework.stereotype.Service;

import jakarta.annotation.Resource;
import java.util.List;

/**
 * 仓库 / 库位服务实现（FR-3.19.02）
 *
 * @author itxinfei-eldercare
 */
@Service
public class MaterialWarehouseServiceImpl implements MaterialWarehouseService {

    private static final int STATUS_ENABLED = 1;

    @Resource
    private WarehouseMapper warehouseMapper;

    @Resource
    private LocationMapper locationMapper;

    // ==================== 仓库 ====================

    @Override
    public PageResponse<Warehouse> warehousePage(Warehouse query, Integer pageNum, Integer pageSize) {
        PageHelper.startPage(pageNum, pageSize);
        Page<Warehouse> page = warehouseMapper.selectPage(query);
        return PageResponse.of(page, Warehouse.class);
    }

    @Override
    public List<Warehouse> warehouseList(Warehouse query) {
        return warehouseMapper.selectList(query);
    }

    @Override
    public List<Warehouse> warehouseEnabledList() {
        return warehouseMapper.selectEnabledList();
    }

    @Override
    public Warehouse getWarehouse(Long id) {
        Warehouse entity = warehouseMapper.selectById(id);
        if (entity == null) {
            throw new BaseException("仓库不存在");
        }
        return entity;
    }

    @Override
    public void addWarehouse(Warehouse entity) {
        validateWarehouse(entity, null);
        Long userId = UserThreadLocal.getMgtUserId();
        entity.setStatus(entity.getStatus() == null ? STATUS_ENABLED : entity.getStatus());
        entity.setCreateBy(userId);
        entity.setUpdateBy(userId);
        warehouseMapper.insert(entity);
    }

    @Override
    public void updateWarehouse(Warehouse entity) {
        if (entity.getId() == null) {
            throw new BaseException("仓库id不能为空");
        }
        Warehouse old = getWarehouse(entity.getId());
        validateWarehouse(entity, old);
        entity.setUpdateBy(UserThreadLocal.getMgtUserId());
        warehouseMapper.updateById(entity);
    }

    private void validateWarehouse(Warehouse entity, Warehouse old) {
        if (entity.getWarehouseName() == null || entity.getWarehouseName().trim().isEmpty()) {
            throw new BaseException("仓库名称不能为空");
        }
        int count = warehouseMapper.countByName(entity.getWarehouseName().trim(), entity.getId());
        if (count > 0) {
            throw new BaseException("仓库名称已存在：" + entity.getWarehouseName().trim());
        }
        if (entity.getStatus() != null && entity.getStatus() != 0 && entity.getStatus() != 1) {
            throw new BaseException("仓库状态只能为 0 停用 / 1 启用");
        }
    }

    @Override
    public void deleteWarehouses(Long[] ids) {
        if (ids == null || ids.length == 0) {
            throw new BaseException("请选择要删除的仓库");
        }
        for (Long id : ids) {
            // 引用守卫：仓库下仍有库位时不允许删除
            Location probe = new Location();
            probe.setWarehouseId(id);
            if (!locationMapper.selectList(probe).isEmpty()) {
                throw new BaseException("该仓库下存在库位，请先删除库位");
            }
        }
        warehouseMapper.deleteByIds(ids);
    }

    // ==================== 库位 ====================

    @Override
    public PageResponse<Location> locationPage(Location query, Integer pageNum, Integer pageSize) {
        PageHelper.startPage(pageNum, pageSize);
        Page<Location> page = locationMapper.selectPage(query);
        return PageResponse.of(page, Location.class);
    }

    @Override
    public List<Location> locationList(Location query) {
        return locationMapper.selectList(query);
    }

    @Override
    public List<Location> locationEnabledList() {
        return locationMapper.selectEnabledList();
    }

    @Override
    public Location getLocation(Long id) {
        Location entity = locationMapper.selectById(id);
        if (entity == null) {
            throw new BaseException("库位不存在");
        }
        return entity;
    }

    @Override
    public void addLocation(Location entity) {
        validateLocation(entity, null);
        Long userId = UserThreadLocal.getMgtUserId();
        entity.setStatus(entity.getStatus() == null ? STATUS_ENABLED : entity.getStatus());
        entity.setCreateBy(userId);
        entity.setUpdateBy(userId);
        locationMapper.insert(entity);
    }

    @Override
    public void updateLocation(Location entity) {
        if (entity.getId() == null) {
            throw new BaseException("库位id不能为空");
        }
        Location old = getLocation(entity.getId());
        validateLocation(entity, old);
        entity.setUpdateBy(UserThreadLocal.getMgtUserId());
        locationMapper.updateById(entity);
    }

    private void validateLocation(Location entity, Location old) {
        if (entity.getLocationCode() == null || entity.getLocationCode().trim().isEmpty()) {
            throw new BaseException("库位编码不能为空");
        }
        if (entity.getWarehouseId() == null) {
            throw new BaseException("请选择所属仓库");
        }
        // 所属仓库必须存在且未停用
        Warehouse warehouse = warehouseMapper.selectById(entity.getWarehouseId());
        if (warehouse == null) {
            throw new BaseException("所属仓库不存在");
        }
        if (warehouse.getStatus() != null && warehouse.getStatus() != STATUS_ENABLED) {
            throw new BaseException("所属仓库已停用，请重新选择");
        }
        int count = locationMapper.countByCode(entity.getLocationCode().trim(), entity.getId());
        if (count > 0) {
            throw new BaseException("库位编码已存在：" + entity.getLocationCode().trim());
        }
        if (entity.getStatus() != null && entity.getStatus() != 0 && entity.getStatus() != 1) {
            throw new BaseException("库位状态只能为 0 停用 / 1 启用");
        }
    }

    @Override
    public void deleteLocations(Long[] ids) {
        if (ids == null || ids.length == 0) {
            throw new BaseException("请选择要删除的库位");
        }
        locationMapper.deleteByIds(ids);
    }
}
