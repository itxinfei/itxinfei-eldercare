package com.itxinfei.eldercare.mapper;

import com.itxinfei.eldercare.entity.ConsentAudit;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 健康数据单独同意授权留痕 Mapper（14.5.106 / FR-3.28.01）。
 *
 * @author itxinfei-eldercare
 */
@Mapper
public interface ConsentAuditMapper {

    int insert(ConsentAudit record);

    /**
     * 按授权记录查留痕（时间正序）。
     */
    List<ConsentAudit> selectByConsentId(@Param("consentId") Long consentId);
}
