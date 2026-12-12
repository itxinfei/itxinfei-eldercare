package com.itxinfei.eldercare.service;

import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.dto.ConsentGrantDto;
import com.itxinfei.eldercare.entity.ConsentAudit;
import com.itxinfei.eldercare.entity.ConsentRecord;

import java.util.List;

/**
 * 健康数据单独同意 Service（14.5.106 / FR-3.28.01）。
 *
 * <p>口径：v1.1-48 F15-REC 推荐值（待法务拍板）。叠加在现有归属校验之上，不改动 FR-3.01 鉴权。
 *
 * @author itxinfei-eldercare
 */
public interface ConsentService {

    /**
     * 授权（单独同意）。首次插入；已同意幂等返回；已撤回 / 已过期则重新授权（新版本，须再次独立确认）。
     */
    void grant(ConsentGrantDto dto);

    /**
     * 撤回。无授权记录或已撤回时幂等返回。
     */
    void withdraw(ConsentGrantDto dto);

    /**
     * 某老人授权记录列表（按用途筛选，可选）。
     */
    List<ConsentRecord> listByElder(Long elderId, String purpose);

    /**
     * 家属端可见的授权记录：家属身份先校验老人绑定归属，管理端不限制。
     */
    List<ConsentRecord> listAccessible(Long elderId, String purpose);

    /**
     * 管理端授权记录分页。
     */
    PageResponse<ConsentRecord> page(ConsentRecord query, Integer pageNum, Integer pageSize);

    /**
     * 某条授权记录的留痕。
     */
    List<ConsentAudit> history(Long consentId);

    /**
     * 老人某用途是否存在有效单独同意（含开关与缓存，TTL ≤ 10 分钟）。
     */
    boolean isPurposeGranted(Long elderId, String purpose);

    /**
     * 查询侧拦截：设备数据可见前校验「体征监测」单独同意（与设备归属校验为「与」关系）。
     * 设备未绑定老人时放行。
     */
    void assertDeviceDataViewable(String deviceName);

    /**
     * 采集侧拦截：设备数据写入前校验「体征监测」单独同意。
     * 设备未绑定老人时放行。
     */
    void assertDeviceDataCollectable(String deviceName);
}
