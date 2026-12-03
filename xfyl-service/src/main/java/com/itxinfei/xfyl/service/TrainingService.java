package com.itxinfei.xfyl.service;

import com.itxinfei.xfyl.base.PageResponse;
import com.itxinfei.xfyl.dto.TrainingPlanSaveDto;
import com.itxinfei.xfyl.dto.TrainingRecordSaveDto;
import com.itxinfei.xfyl.entity.TrainingPlanSuggested;
import com.itxinfei.xfyl.entity.TrainingRecordSuggested;
import com.itxinfei.xfyl.vo.TrainingPlanVo;
import com.itxinfei.xfyl.vo.TrainingRecordVo;

/**
 * 培训 Service（14.5.101 / FR-3.24.02）：培训计划 + 参训记录。
 *
 * @author xfyl
 */
public interface TrainingService {

    // ---------- 培训计划 ----------

    PageResponse<TrainingPlanVo> planPage(TrainingPlanSuggested query, Integer pageNum, Integer pageSize);

    TrainingPlanVo planDetail(Long id);

    Long planSave(TrainingPlanSaveDto dto);

    void planUpdate(TrainingPlanSaveDto dto);

    /** 结束培训：PLAN → FINISHED */
    void planFinish(Long id);

    void planRemove(Long[] ids);

    // ---------- 参训记录 ----------

    PageResponse<TrainingRecordVo> recordPage(TrainingRecordSuggested query, Integer pageNum, Integer pageSize);

    TrainingRecordVo recordDetail(Long id);

    Long recordSave(TrainingRecordSaveDto dto);

    void recordUpdate(TrainingRecordSaveDto dto);

    void recordRemove(Long[] ids);
}
