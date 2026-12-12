package com.itxinfei.eldercare.service.impl;

import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.entity.Inbound;
import com.itxinfei.eldercare.entity.InboundItem;
import com.itxinfei.eldercare.entity.Location;
import com.itxinfei.eldercare.entity.Material;
import com.itxinfei.eldercare.entity.MaterialStock;
import com.itxinfei.eldercare.entity.Outbound;
import com.itxinfei.eldercare.entity.OutboundItem;
import com.itxinfei.eldercare.entity.Warehouse;
import com.itxinfei.eldercare.exception.BaseException;
import com.itxinfei.eldercare.mapper.InboundMapper;
import com.itxinfei.eldercare.mapper.LocationMapper;
import com.itxinfei.eldercare.mapper.MaterialMapper;
import com.itxinfei.eldercare.mapper.OutboundMapper;
import com.itxinfei.eldercare.mapper.StockMapper;
import com.itxinfei.eldercare.mapper.SupplierMapper;
import com.itxinfei.eldercare.mapper.WarehouseMapper;
import com.itxinfei.eldercare.service.MaterialStockService;
import com.itxinfei.eldercare.utils.UserThreadLocal;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jakarta.annotation.Resource;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 入库 / 出库 / 库存查询服务实现（FR-3.19.02 / FR-3.19.03）
 *
 * @author itxinfei-eldercare
 */
@Service
public class MaterialStockServiceImpl implements MaterialStockService {

    private static final int STATUS_ENABLED = 1;
    /** 入库状态：待质检 */
    private static final int INBOUND_PENDING = 0;
    /** 入库状态：质检通过 */
    private static final int INBOUND_PASSED = 1;
    /** 入库状态：质检驳回 */
    private static final int INBOUND_REJECTED = 2;
    /** 出库状态：待审批 */
    private static final int OUTBOUND_PENDING = 0;
    /** 出库状态：已出库 */
    private static final int OUTBOUND_DONE = 1;
    /** 出库状态：已驳回 */
    private static final int OUTBOUND_REJECTED = 2;

    private static final DateTimeFormatter NO_FORMATTER = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    @Resource
    private InboundMapper inboundMapper;
    @Resource
    private OutboundMapper outboundMapper;
    @Resource
    private StockMapper stockMapper;
    @Resource
    private WarehouseMapper warehouseMapper;
    @Resource
    private LocationMapper locationMapper;
    @Resource
    private MaterialMapper materialMapper;
    @Resource
    private SupplierMapper supplierMapper;

    // ==================== 入库 ====================

    @Override
    public PageResponse<Inbound> inboundPage(Inbound query, Integer pageNum, Integer pageSize) {
        PageHelper.startPage(pageNum, pageSize);
        Page<Inbound> page = inboundMapper.selectPage(query);
        return PageResponse.of(page, Inbound.class);
    }

    @Override
    public Inbound inboundDetail(Long id) {
        Inbound entity = inboundMapper.selectById(id);
        if (entity == null) {
            throw new BaseException("入库单不存在");
        }
        entity.setItems(inboundMapper.selectItemsByInboundId(id));
        return entity;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void addInbound(Inbound entity) {
        validateWarehouseAndLocation(entity.getWarehouseId(), entity.getLocationId());
        if (entity.getSupplierId() != null && supplierMapper.selectById(entity.getSupplierId()) == null) {
            throw new BaseException("供应商不存在或已删除");
        }
        List<InboundItem> items = entity.getItems();
        if (items == null || items.isEmpty()) {
            throw new BaseException("入库明细不能为空");
        }
        BigDecimal totalAmount = BigDecimal.ZERO;
        for (InboundItem item : items) {
            Material material = materialMapper.selectById(item.getMaterialId());
            if (material == null) {
                throw new BaseException("物资不存在或已删除：" + item.getMaterialId());
            }
            if (material.getStatus() != null && material.getStatus() != STATUS_ENABLED) {
                throw new BaseException("物资已停用，不能入库：" + material.getMaterialName());
            }
            if (item.getQuantity() == null || item.getQuantity() <= 0) {
                throw new BaseException("入库数量必须为正整数：" + material.getMaterialName());
            }
            BigDecimal price = item.getUnitPrice() == null ? BigDecimal.ZERO : item.getUnitPrice();
            if (price.compareTo(BigDecimal.ZERO) < 0) {
                throw new BaseException("成本单价不能为负数：" + material.getMaterialName());
            }
            item.setUnitPrice(price);
            item.setAmount(price.multiply(BigDecimal.valueOf(item.getQuantity())));
            totalAmount = totalAmount.add(item.getAmount());
        }
        Long userId = UserThreadLocal.getMgtUserId();
        entity.setInboundNo(genNo("IN"));
        entity.setStatus(INBOUND_PENDING);
        entity.setTotalAmount(totalAmount);
        entity.setCreateBy(userId);
        entity.setUpdateBy(userId);
        inboundMapper.insertMaster(entity);
        for (InboundItem item : items) {
            item.setInboundId(entity.getId());
            inboundMapper.insertItem(item);
        }
        inboundMapper.updateTotalAmount(entity.getId(), totalAmount);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void qualityCheck(Long id, Integer qualityResult, String remark) {
        Inbound entity = inboundMapper.selectById(id);
        if (entity == null) {
            throw new BaseException("入库单不存在");
        }
        if (entity.getStatus() == null || entity.getStatus() != INBOUND_PENDING) {
            throw new BaseException("只有待质检的入库单可以质检");
        }
        if (qualityResult == null || (qualityResult != INBOUND_PASSED && qualityResult != INBOUND_REJECTED)) {
            throw new BaseException("质检结果只能为 1 通过 / 2 驳回");
        }
        if (qualityResult == INBOUND_REJECTED && (remark == null || remark.trim().isEmpty())) {
            throw new BaseException("质检驳回请填写原因");
        }
        Long userId = UserThreadLocal.getMgtUserId();
        inboundMapper.updateQuality(id, qualityResult, remark, LocalDateTime.now(), userId);
        if (qualityResult == INBOUND_PASSED) {
            // 质检通过：库存增加 + 成本快照已在新增时按明细落库
            List<InboundItem> items = inboundMapper.selectItemsByInboundId(id);
            for (InboundItem item : items) {
                stockMapper.upsertIncrease(item.getMaterialId(), entity.getLocationId(), item.getQuantity());
            }
        }
    }

    @Override
    public void deleteInbounds(Long[] ids) {
        if (ids == null || ids.length == 0) {
            throw new BaseException("请选择要删除的入库单");
        }
        for (Long id : ids) {
            Inbound entity = inboundMapper.selectById(id);
            if (entity != null && entity.getStatus() != null && entity.getStatus() == INBOUND_PASSED) {
                throw new BaseException("质检通过的入库单不允许删除：" + entity.getInboundNo());
            }
        }
        inboundMapper.deleteByIds(ids);
    }

    // ==================== 出库 ====================

    @Override
    public PageResponse<Outbound> outboundPage(Outbound query, Integer pageNum, Integer pageSize) {
        PageHelper.startPage(pageNum, pageSize);
        Page<Outbound> page = outboundMapper.selectPage(query);
        return PageResponse.of(page, Outbound.class);
    }

    @Override
    public Outbound outboundDetail(Long id) {
        Outbound entity = outboundMapper.selectById(id);
        if (entity == null) {
            throw new BaseException("出库单不存在");
        }
        entity.setItems(outboundMapper.selectItemsByOutboundId(id));
        return entity;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void addOutbound(Outbound entity) {
        validateWarehouseAndLocation(entity.getWarehouseId(), entity.getLocationId());
        if (entity.getUsagePurpose() == null || entity.getUsagePurpose().trim().isEmpty()) {
            throw new BaseException("请填写领用用途");
        }
        List<OutboundItem> items = entity.getItems();
        if (items == null || items.isEmpty()) {
            throw new BaseException("出库明细不能为空");
        }
        for (OutboundItem item : items) {
            Material material = materialMapper.selectById(item.getMaterialId());
            if (material == null) {
                throw new BaseException("物资不存在或已删除：" + item.getMaterialId());
            }
            if (material.getStatus() != null && material.getStatus() != STATUS_ENABLED) {
                throw new BaseException("物资已停用，不能出库：" + material.getMaterialName());
            }
            if (item.getQuantity() == null || item.getQuantity() <= 0) {
                throw new BaseException("出库数量必须为正整数：" + material.getMaterialName());
            }
        }
        Long userId = UserThreadLocal.getMgtUserId();
        entity.setOutboundNo(genNo("OUT"));
        entity.setStatus(OUTBOUND_PENDING);
        entity.setCreateBy(userId);
        entity.setUpdateBy(userId);
        outboundMapper.insertMaster(entity);
        for (OutboundItem item : items) {
            item.setOutboundId(entity.getId());
            outboundMapper.insertItem(item);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void approveOutbound(Long id, boolean pass, String rejectReason) {
        Outbound entity = outboundMapper.selectById(id);
        if (entity == null) {
            throw new BaseException("出库单不存在");
        }
        if (entity.getStatus() == null || entity.getStatus() != OUTBOUND_PENDING) {
            throw new BaseException("只有待审批的出库单可以审批");
        }
        Long userId = UserThreadLocal.getMgtUserId();
        String approver = String.valueOf(userId);
        LocalDateTime now = LocalDateTime.now();
        if (!pass) {
            if (rejectReason == null || rejectReason.trim().isEmpty()) {
                throw new BaseException("请填写驳回原因");
            }
            outboundMapper.updateApprove(id, OUTBOUND_REJECTED, approver, now, rejectReason, userId);
            return;
        }
        // 审批通过：条件扣减防超卖；任一明细不足则整体回滚
        List<OutboundItem> items = outboundMapper.selectItemsByOutboundId(id);
        for (OutboundItem item : items) {
            int rows = stockMapper.deduct(item.getMaterialId(), entity.getLocationId(), item.getQuantity());
            if (rows == 0) {
                Material material = materialMapper.selectById(item.getMaterialId());
                throw new BaseException("库存不足，无法出库：" + (material == null ? item.getMaterialId() : material.getMaterialName()));
            }
        }
        outboundMapper.updateApprove(id, OUTBOUND_DONE, approver, now, null, userId);
    }

    @Override
    public void deleteOutbounds(Long[] ids) {
        if (ids == null || ids.length == 0) {
            throw new BaseException("请选择要删除的出库单");
        }
        for (Long id : ids) {
            Outbound entity = outboundMapper.selectById(id);
            if (entity != null && entity.getStatus() != null && entity.getStatus() == OUTBOUND_DONE) {
                throw new BaseException("已出库的单据不允许删除：" + entity.getOutboundNo());
            }
        }
        outboundMapper.deleteByIds(ids);
    }

    // ==================== 库存查询（FR-3.19.03） ====================

    @Override
    public PageResponse<MaterialStock> stockPage(MaterialStock query, Integer pageNum, Integer pageSize) {
        PageHelper.startPage(pageNum, pageSize);
        Page<MaterialStock> page = stockMapper.selectPage(query);
        return PageResponse.of(page, MaterialStock.class);
    }

    @Override
    public PageResponse<MaterialStock> warningPage(MaterialStock query, Integer pageNum, Integer pageSize) {
        PageHelper.startPage(pageNum, pageSize);
        Page<MaterialStock> page = stockMapper.selectWarning(query);
        return PageResponse.of(page, MaterialStock.class);
    }

    @Override
    public Map<String, Object> statistics() {
        // 预警条数（不分页取全量）
        PageHelper.startPage(1, Integer.MAX_VALUE);
        List<MaterialStock> warnings = stockMapper.selectWarning(new MaterialStock());
        Map<String, Object> result = new HashMap<>();
        result.put("warningCount", warnings.size());
        result.put("byWarehouse", stockMapper.sumByWarehouse());
        result.put("byCategory", stockMapper.sumByCategory());
        return result;
    }

    // ==================== 内部方法 ====================

    private void validateWarehouseAndLocation(Long warehouseId, Long locationId) {
        if (warehouseId == null) {
            throw new BaseException("请选择入库仓库");
        }
        Warehouse warehouse = warehouseMapper.selectById(warehouseId);
        if (warehouse == null) {
            throw new BaseException("仓库不存在或已删除");
        }
        if (warehouse.getStatus() != null && warehouse.getStatus() != STATUS_ENABLED) {
            throw new BaseException("仓库已停用，请重新选择");
        }
        if (locationId == null) {
            throw new BaseException("请选择库位");
        }
        Location location = locationMapper.selectById(locationId);
        if (location == null) {
            throw new BaseException("库位不存在或已删除");
        }
        if (!warehouseId.equals(location.getWarehouseId())) {
            throw new BaseException("库位不属于所选仓库");
        }
        if (location.getStatus() != null && location.getStatus() != STATUS_ENABLED) {
            throw new BaseException("库位已停用，请重新选择");
        }
    }

    /**
     * 单号：前缀 + yyyyMMddHHmmss + 4 位随机数；唯一索引兜底幂等（建议值待 Q-168）
     */
    private String genNo(String prefix) {
        int random = ThreadLocalRandom.current().nextInt(1000, 10000);
        return prefix + LocalDateTime.now().format(NO_FORMATTER) + random;
    }
}
