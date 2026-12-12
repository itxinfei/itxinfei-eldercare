package com.itxinfei.eldercare.service;

import com.itxinfei.eldercare.base.ResponseResult;
import com.itxinfei.eldercare.dto.RetreatDto;

/**
 * 退住审批服务。
 * <p>
 * 修改点：从 RetreatServiceImpl（997 行）中拆分退住审批/状态流转域
 * （提交审批/驳回/撤回/驳回/撤销及 CAS 状态推进辅助逻辑），独立成 Service，
 * 降低上帝类体积、职责单一化。原 RetreatService 接口签名与调用方保持不变，
 * RetreatServiceImpl 委托本服务实现。
 */
public interface RetreatApprovalService {

    /**
     * 提交退住审批（多级状态流转：申请审批→解除合同→调整账单→账单审批→退住审批→费用算清）
     *
     * @param retreatDto 审批参数（含 taskId/驳回意见等）
     * @return 处理结果
     */
    ResponseResult submitRetreat(RetreatDto retreatDto);

    /**
     * 退住审核拒绝（关闭流程并恢复合同/老人状态）
     *
     * @param retreatCode 退住编码
     * @param reject      拒绝原因
     * @param taskId      任务ID
     * @return 处理结果
     */
    ResponseResult auditReject(String retreatCode, String reject, String taskId);

    /**
     * 撤回退住（状态回退一级）
     *
     * @param retreatCode 退住编码
     * @param flowStatus  撤回前状态
     * @param taskId      任务ID
     * @return 处理结果
     */
    ResponseResult revocation(String retreatCode, Integer flowStatus, String taskId);

    /**
     * 驳回退住（状态回退到申请态）
     *
     * @param retreatCode 退住编码
     * @param message     驳回意见
     * @param taskId      任务ID
     * @return 处理结果
     */
    ResponseResult disapprove(String retreatCode, String message, String taskId);

    /**
     * 撤销退住（关闭流程并恢复合同/老人状态）
     *
     * @param retreatCode 退住编码
     * @param taskId      任务ID
     * @return 处理结果
     */
    ResponseResult cancel(String retreatCode, String taskId);

}
