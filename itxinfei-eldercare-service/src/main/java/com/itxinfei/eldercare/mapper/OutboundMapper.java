package com.itxinfei.eldercare.mapper;

import com.github.pagehelper.Page;
import com.itxinfei.eldercare.entity.Outbound;
import com.itxinfei.eldercare.entity.OutboundItem;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 出库单 Mapper（FR-3.19.02）
 *
 * @author itxinfei-eldercare
 */
@Mapper
public interface OutboundMapper {

    Page<Outbound> selectPage(Outbound query);

    List<Outbound> selectList(Outbound query);

    Outbound selectById(@Param("id") Long id);

    List<OutboundItem> selectItemsByOutboundId(@Param("outboundId") Long outboundId);

    int insertMaster(Outbound entity);

    int insertItem(OutboundItem item);

    /**
     * 审批：更新状态 / 审批人 / 审批时间 / 驳回原因（status=1 已出库 / 2 已驳回）
     */
    int updateApprove(@Param("id") Long id,
                      @Param("status") Integer status,
                      @Param("approver") String approver,
                      @Param("approveTime") LocalDateTime approveTime,
                      @Param("rejectReason") String rejectReason,
                      @Param("updateBy") Long updateBy);

    int deleteByIds(@Param("ids") Long[] ids);
}
