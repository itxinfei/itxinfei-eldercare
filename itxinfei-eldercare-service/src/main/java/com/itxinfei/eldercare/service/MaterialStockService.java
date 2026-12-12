package com.itxinfei.eldercare.service;

import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.entity.Inbound;
import com.itxinfei.eldercare.entity.MaterialStock;
import com.itxinfei.eldercare.entity.Outbound;

import java.util.List;
import java.util.Map;

/**
 * 入库 / 出库 / 库存查询服务（FR-3.19.02 / FR-3.19.03，建议值待 Q-168 / Q-171）
 *
 * @author itxinfei-eldercare
 */
public interface MaterialStockService {

    // ---------- 入库 ----------
    PageResponse<Inbound> inboundPage(Inbound query, Integer pageNum, Integer pageSize);

    Inbound inboundDetail(Long id);

    void addInbound(Inbound entity);

    /**
     * 质检：qualityResult=1 通过（库存增加 + 成本快照落库）/ 2 驳回（不入库存）
     */
    void qualityCheck(Long id, Integer qualityResult, String remark);

    void deleteInbounds(Long[] ids);

    // ---------- 出库 ----------
    PageResponse<Outbound> outboundPage(Outbound query, Integer pageNum, Integer pageSize);

    Outbound outboundDetail(Long id);

    void addOutbound(Outbound entity);

    /**
     * 审批：pass=true 库存充足则扣减并置为已出库；pass=false 置为已驳回
     */
    void approveOutbound(Long id, boolean pass, String rejectReason);

    void deleteOutbounds(Long[] ids);

    // ---------- 库存查询（FR-3.19.03） ----------
    PageResponse<MaterialStock> stockPage(MaterialStock query, Integer pageNum, Integer pageSize);

    PageResponse<MaterialStock> warningPage(MaterialStock query, Integer pageNum, Integer pageSize);

    /**
     * 统计：总数量 / 预警条数 / 按仓库汇总 / 按分类汇总
     */
    Map<String, Object> statistics();
}
