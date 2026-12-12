package com.itxinfei.eldercare.service;

import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.dto.LeadFollowUpDto;
import com.itxinfei.eldercare.dto.LeadSaveDto;
import com.itxinfei.eldercare.dto.LeadStageDto;
import com.itxinfei.eldercare.dto.LeadTagsDto;
import com.itxinfei.eldercare.entity.LeadSuggested;
import com.itxinfei.eldercare.vo.LeadDetailVo;
import com.itxinfei.eldercare.vo.LeadFunnelVo;
import com.itxinfei.eldercare.vo.LeadItemVo;
import com.itxinfei.eldercare.vo.LeadOptionsVo;
import com.itxinfei.eldercare.vo.LeadSaveVo;

import java.util.List;

/**
 * 意向客户服务（14.5.96 / FR-3.23.01）。
 * <p>
 * 口径为规划级建议值，待业务确认 Q-187/Q-188/Q-189/Q-190。
 *
 * @author itxinfei-eldercare
 */
public interface LeadService {

    /** 条件分页（手机号脱敏，含标签） */
    PageResponse<LeadItemVo> page(LeadSuggested query, Integer pageNum, Integer pageSize);

    /** 详情（手机号明文，含咨询/跟进记录与标签） */
    LeadDetailVo detail(Long id);

    /** 登记咨询：创建线索 + 首条咨询记录 + 标签（单事务） */
    LeadSaveVo save(LeadSaveDto dto);

    /** 跟进：落记录并更新最近跟进时间；阶段为「新线索」时顺带推进到「已联系」 */
    void followUp(Long id, LeadFollowUpDto dto);

    /** 标签全量覆盖 */
    void updateTags(Long id, LeadTagsDto dto);

    /** 阶段变更（合法性由 LeadStage 迁移表校验） */
    void changeStage(Long id, LeadStageDto dto);

    /** 漏斗统计 */
    LeadFunnelVo funnel();

    /** 字典选项（来源/标签，来自规则配置） */
    LeadOptionsVo options();

    /** 导出数据（手机号脱敏；不分页，调用方负责限量与留痕） */
    List<LeadItemVo> exportList(LeadSuggested query);

    /** 可预定线索（阶段 2 意向 / 3 到访，供床位预定下拉；手机号脱敏） */
    List<LeadItemVo> listBookable();
}
