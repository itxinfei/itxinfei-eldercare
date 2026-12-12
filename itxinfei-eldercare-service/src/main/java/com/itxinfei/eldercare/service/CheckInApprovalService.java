package com.itxinfei.eldercare.service;

import com.itxinfei.eldercare.base.ResponseResult;
import com.itxinfei.eldercare.dto.CheckInDto;
import com.itxinfei.eldercare.vo.CheckInVo;

/**
 * 入住审批服务。
 * <p>
 * 修改点：从 CheckInServiceImpl（780+ 行）中拆分入住审批/状态流转域
 * （同意/驳回/撤回/撤销/评估及 CAS 状态推进、自动定级辅助逻辑），独立成 Service，
 * 降低上帝类体积、职责单一化。原 CheckInService 接口签名与调用方保持不变，
 * CheckInServiceImpl 委托本服务实现。
 */
public interface CheckInApprovalService {

    /**
     * 同意入住申请（院长审批 APPROVAL → 入住配置 CONFIG）
     *
     * @param id     入住单ID
     * @param info   审批意见
     * @param taskId 任务ID
     * @return 处理结果
     */
    ResponseResult<CheckInVo> submitCheckIn(Long id, String info, String taskId);

    /**
     * 入住审核拒绝（关闭流程并释放床位/删除老人档案）
     *
     * @param id     入住单ID
     * @param reject 拒绝原因
     * @param taskId 任务ID
     * @return 处理结果
     */
    ResponseResult<CheckInVo> auditReject(Long id, String reject, String taskId);

    /**
     * 撤回入住申请（状态回退一级）
     *
     * @param id         入住单ID
     * @param flowStatus 撤回前状态
     * @param taskId     任务ID
     * @return 处理结果
     */
    ResponseResult<CheckInVo> revocation(Long id, Integer flowStatus, String taskId);

    /**
     * 驳回入住申请（状态回退到申请态）
     *
     * @param id      入住单ID
     * @param message 驳回意见
     * @param taskId  任务ID
     * @return 处理结果
     */
    ResponseResult<CheckInVo> disapprove(Long id, String message, String taskId);

    /**
     * 撤销入住申请（关闭流程并释放床位/删除老人档案）
     *
     * @param id     入住单ID
     * @param taskId 任务ID
     * @return 处理结果
     */
    ResponseResult<CheckInVo> cancel(Long id, String taskId);

    /**
     * 入住评估（REVIEW → APPROVAL，通过后自动定级联动护理等级）
     *
     * @param checkInDto 评估参数
     * @return 处理结果
     */
    ResponseResult<CheckInVo> review(CheckInDto checkInDto);

}
