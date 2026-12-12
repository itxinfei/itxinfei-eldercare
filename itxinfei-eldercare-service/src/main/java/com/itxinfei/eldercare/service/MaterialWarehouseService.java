package com.itxinfei.eldercare.service;

import com.github.pagehelper.Page;
import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.entity.Location;
import com.itxinfei.eldercare.entity.Warehouse;

import java.util.List;

/**
 * 仓库 / 库位服务（FR-3.19.02 / 14.5.88，建议值待 Q-168 / Q-169）
 *
 * @author itxinfei-eldercare
 */
public interface MaterialWarehouseService {

    // ---------- 仓库 ----------
    PageResponse<Warehouse> warehousePage(Warehouse query, Integer pageNum, Integer pageSize);

    List<Warehouse> warehouseList(Warehouse query);

    List<Warehouse> warehouseEnabledList();

    Warehouse getWarehouse(Long id);

    void addWarehouse(Warehouse entity);

    void updateWarehouse(Warehouse entity);

    void deleteWarehouses(Long[] ids);

    // ---------- 库位 ----------
    PageResponse<Location> locationPage(Location query, Integer pageNum, Integer pageSize);

    List<Location> locationList(Location query);

    List<Location> locationEnabledList();

    Location getLocation(Long id);

    void addLocation(Location entity);

    void updateLocation(Location entity);

    void deleteLocations(Long[] ids);
}
