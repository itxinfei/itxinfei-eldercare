package com.xfyl.service;

import com.xfyl.base.PageResponse;
import com.xfyl.dto.TrainingPlanSaveDto;
import com.xfyl.dto.TrainingRecordSaveDto;
import com.xfyl.entity.TrainingPlanSuggested;
import com.xfyl.entity.TrainingRecordSuggested;
import com.xfyl.vo.TrainingPlanVo;
import com.xfyl.vo.TrainingRecordVo;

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
