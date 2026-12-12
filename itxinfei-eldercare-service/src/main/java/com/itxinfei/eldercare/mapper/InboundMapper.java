package com.itxinfei.eldercare.mapper;

import com.github.pagehelper.Page;
import com.itxinfei.eldercare.entity.Inbound;
import com.itxinfei.eldercare.entity.InboundItem;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 入库单 Mapper（FR-3.19.02）
 *
 * @author itxinfei-eldercare
 */
@Mapper
public interface InboundMapper {

    Page<Inbound> selectPage(Inbound query);

    List<Inbound> selectList(Inbound query);

    Inbound selectById(@Param("id") Long id);

    List<InboundItem> selectItemsByInboundId(@Param("inboundId") Long inboundId);

    int insertMaster(Inbound entity);

    int insertItem(InboundItem item);

    /**
     * 质检：更新状态 / 质检备注 / 质检时间（status=1 通过 / 2 驳回）
     */
    int updateQuality(@Param("id") Long id,
                      @Param("status") Integer status,
                      @Param("qualityRemark") String qualityRemark,
                      @Param("qualityTime") LocalDateTime qualityTime,
                      @Param("updateBy") Long updateBy);

    /**
     * 落成本合计快照
     */
    int updateTotalAmount(@Param("id") Long id, @Param("totalAmount") BigDecimal totalAmount);

    int deleteByIds(@Param("ids") Long[] ids);
}
