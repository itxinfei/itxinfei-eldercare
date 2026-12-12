package com.itxinfei.eldercare.service;

import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.dto.MealExecuteDto;
import com.itxinfei.eldercare.dto.MealItemSaveDto;
import com.itxinfei.eldercare.dto.MealPlanGenerateDto;
import com.itxinfei.eldercare.entity.MealExecuteRecord;
import com.itxinfei.eldercare.entity.MealPlan;
import com.itxinfei.eldercare.vo.MealExecuteRecordVo;
import com.itxinfei.eldercare.vo.MealGenerateResultVo;
import com.itxinfei.eldercare.vo.MealPlanVo;

import java.util.List;

/**
 * 机构膳食营养配餐 Service（14.5.125 / FR-3.30.10）。
 * <p>
 * 边界：本卡只做后厨配餐计划与执行留痕；FR-3.10 家属点餐下单不在本卡。
 * 红线：不写死营养数值，类别映射/营养目标/餐次/建议菜品全部走运营配置（FR-3.21）。
 *
 * @author itxinfei-eldercare
 */
public interface MealService {

    /** 计划分页 */
    PageResponse<MealPlanVo> planPage(MealPlan query, Integer pageNum, Integer pageSize);

    /** 计划详情（含明细） */
    MealPlanVo planDetail(Long id);

    /**
     * 生成周配餐计划（q1_a 粒度：周 + 等级 + 类别；幂等跳过已存在）。
     * q2_a：只要有任一等级未配置膳食类别，本次整体拒绝并返回告警清单，绝不静默按默认。
     */
    MealGenerateResultVo generate(MealPlanGenerateDto dto, Long operatorId, String operatorName);

    /** 发布计划（0→1，仅草稿可发布） */
    void publish(Long planId, Long operatorId, String operatorName);

    /** 保存计划明细（按餐次全量覆盖） */
    void saveItems(MealItemSaveDto dto, Long operatorId);

    /** 执行登记（需计划已发布；追加写） */
    Long execute(MealExecuteDto dto, Long operatorId, String operatorName);

    /** 执行记录分页 */
    PageResponse<MealExecuteRecordVo> recordPage(MealExecuteRecord query, Integer pageNum, Integer pageSize);

    /** 执行记录详情 */
    MealExecuteRecordVo recordDetail(Long id);

    /** 在住老人当前有效等级（下拉用） */
    List<String> levelOptions();
}
