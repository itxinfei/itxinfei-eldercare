package com.itxinfei.eldercare.utils;

import com.itxinfei.eldercare.entity.User;
import com.itxinfei.eldercare.vo.RecoreVo;

/**
 * 操作记录 VO 构建工具。
 * <p>
 * 修改点：抽取 5 处重复的私有 getRecoreVo（CheckInConfig/CheckIn/Contract/Leave/Retreat），
 * 统一构建逻辑，避免审批记录字段遗漏或类型常量写错。
 */
public class RecoreVoBuilder {

    private RecoreVoBuilder() {
    }

    /**
     * 构建操作记录 VO。
     *
     * @param id           业务主键（checkIn/leave/retreat id）
     * @param type         业务类型常量（如 AccraditationRecordConstant.RECORD_TYPE_CHECK_IN）
     * @param flowStatus   当前流程状态
     * @param user         操作人
     * @param status       审批状态
     * @param option       操作意见
     * @param step         当前步骤
     * @param nextStep     下一步骤
     * @param nextAssignee 下一处理人
     * @param handleType   处理类型
     * @return 操作记录 VO
     */
    public static RecoreVo buildRecoreVo(Long id, Integer type, Integer flowStatus, User user,
                                         Integer status, String option, String step,
                                         String nextStep, Long nextAssignee, Integer handleType) {
        RecoreVo recoreVo = new RecoreVo();
        recoreVo.setId(id);
        recoreVo.setType(type);
        recoreVo.setFlowStatus(flowStatus);
        recoreVo.setStatus(status);
        recoreVo.setOption(option);
        recoreVo.setNextStep(nextStep);
        recoreVo.setNextAssignee(nextAssignee);
        if (user != null) {
            recoreVo.setUserId(user.getId());
            recoreVo.setRealName(user.getRealName());
        }
        recoreVo.setHandleType(handleType);
        recoreVo.setStep(step);
        return recoreVo;
    }
}
