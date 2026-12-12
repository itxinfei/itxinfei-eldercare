package com.itxinfei.eldercare.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.json.JSONUtil;
import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import com.itxinfei.eldercare.base.ResponseResult;
import com.itxinfei.eldercare.constant.AccraditationRecordConstant;
import com.itxinfei.eldercare.constant.PendingTasksConstant;
import com.itxinfei.eldercare.dto.CheckInDto;
import com.itxinfei.eldercare.entity.*;
import com.itxinfei.eldercare.enums.CareGrade;
import com.itxinfei.eldercare.exception.BaseException;
import com.itxinfei.eldercare.mapper.BedMapper;
import com.itxinfei.eldercare.mapper.CheckInMapper;
import com.itxinfei.eldercare.service.*;
import com.itxinfei.eldercare.utils.ObjectUtil;
import com.itxinfei.eldercare.utils.RecoreVoBuilder;
import com.itxinfei.eldercare.utils.UserThreadLocal;
import com.itxinfei.eldercare.vo.CheckInVo;
import com.itxinfei.eldercare.vo.RecoreVo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 入住审批服务实现。
 * <p>
 * 修改点：从 CheckInServiceImpl 拆分入住审批/状态流转域（同意/驳回/撤回/撤销/评估
 * 及 CAS 状态推进、自动定级联动辅助逻辑），保持原业务行为不变；CheckInServiceImpl 委托本类实现。
 */
@Service
public class CheckInApprovalServiceImpl implements CheckInApprovalService {

    private static final Logger log = LoggerFactory.getLogger(CheckInApprovalServiceImpl.class);

    @Autowired
    private CheckInMapper checkInMapper;

    @Autowired
    private ElderService elderService;

    @Autowired
    private AccraditationRecordService accraditationRecordService;

    @Autowired
    private ActFlowCommService actFlowCommService;

    @Autowired
    private CheckInConfigService checkInConfigService;

    @Autowired
    private NursingLevelService nursingLevelService;

    @Autowired
    private BedMapper bedMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ResponseResult<CheckInVo> submitCheckIn(Long id, String info, String taskId) {
        // 流程状态 操作记录
        CheckIn checkIn = checkInMapper.selectByPrimaryKey(id);
        // 修改点：入住单不存在时直接拦截，避免 NPE
        if (checkIn == null) {
            throw new BaseException("入住单不存在");
        }
        // 修改点：CAS 抢占推进（院长审批 APPROVAL → 入住配置 CONFIG），阻断并发/重复提交导致的状态回退
        casFlowStatusOrThrow(checkIn, CheckIn.FlowStatus.CONFIG.getCode());
        //设置流程状态
        checkIn.setFlowStatus(CheckIn.FlowStatus.CONFIG.getCode());
        checkInMapper.updateByPrimaryKeySelective(checkIn);
        //  操作记录
        //从当前线程中获取用户数据
        String subject = UserThreadLocal.getSubject();
        User user = JSON.parseObject(subject, User.class);
        //完成任务
        actFlowCommService.completeProcess("", taskId, user.getId().toString(), 1, null);

        // 养老顾问
        CheckIn checkIn1 = checkInMapper.selectByPrimaryKey(checkIn.getId());
        Long userId = checkIn1.getApplicatId();
        RecoreVo recoreVo = getRecoreVo(checkIn,
                user,
                AccraditationRecordConstant.AUDIT_STATUS_PASS,
                info,
                "院长处理-入住审批",
                "养老顾问处理-入住配置",
                userId,
                AccraditationRecordConstant.RECORD_HANDLE_TYPE_AUDIT);
        accraditationRecordService.insert(recoreVo);
        return ResponseResult.success(BeanUtil.toBean(checkIn, CheckInVo.class));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ResponseResult<CheckInVo> auditReject(Long id, String reject, String taskId) {
        // 流程状态 操作记录
        CheckIn checkIn = checkInMapper.selectByPrimaryKey(id);
        // 修改点：入住单不存在时直接拦截，避免 NPE
        if (checkIn == null) {
            throw new BaseException("入住单不存在");
        }
        // 修改点：驳回前终态校验——已完成（FINISHED）/已关闭（CLOSED）入住单禁止驳回，
        // 否则 close() 会删除已入住老人，导致余额/合同/护理任务全部孤儿（资损）。
        if (CheckIn.Status.FINISHED.getCode().equals(checkIn.getStatus())
                || CheckIn.Status.CLOSED.getCode().equals(checkIn.getStatus())) {
            throw new BaseException("当前状态不可驳回");
        }
        // 越权校验：驳回仅允许当前任务办理人或流程发起人
        actFlowCommService.assertTaskOperatable(taskId, "驳回");
        //设置流程状态
        checkIn.setStatus(CheckIn.Status.CLOSED.getCode());
        checkInMapper.updateByPrimaryKeySelective(checkIn);
        close(checkIn);
        //  操作记录
        //从当前线程中获取用户数据
        String subject = UserThreadLocal.getSubject();
        User user = JSON.parseObject(subject, User.class);
        actFlowCommService.completeProcess("", taskId, user.getId().toString(), 2, CheckIn.Status.CLOSED.getCode());
        //记录操作记录
        RecoreVo recoreVo = getRecoreVo(checkIn,
                user,
                AccraditationRecordConstant.AUDIT_STATUS_REJECT,
                reject,
                "院长处理-入住审批",
                "",
                null,
                AccraditationRecordConstant.RECORD_HANDLE_TYPE_PROCESSED);
        accraditationRecordService.insert(recoreVo);

        return ResponseResult.success(BeanUtil.toBean(checkIn, CheckInVo.class));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ResponseResult<CheckInVo> revocation(Long id, Integer flowStatus, String taskId) {
        // 流程状态 操作记录
        CheckIn checkIn = checkInMapper.selectByPrimaryKey(id);
        // 修改点：入住单不存在时直接拦截，避免 NPE
        if (checkIn == null) {
            throw new BaseException("入住单不存在");
        }
        // 修改点：撤回前守卫——① 已完成（FINISHED）入住单禁止撤回，避免已签约/已入住状态被回退；
        // ② 已是最初状态（APPLY=0）时 flowStatus-1 会越界为 -1 污染状态码，直接拦截。
        if (CheckIn.Status.FINISHED.getCode().equals(checkIn.getStatus())) {
            throw new BaseException("已完成入住流程，不可撤回");
        }
        if (CheckIn.FlowStatus.APPLY.getCode().equals(checkIn.getFlowStatus())) {
            throw new BaseException("已是入住申请状态，不可撤回");
        }
        // 越权校验：撤回仅允许流程发起人或该任务办理人
        actFlowCommService.assertTaskOperatable(taskId, "撤回");
        //设置流程状态
        checkIn.setFlowStatus(checkIn.getFlowStatus() - 1);

        if (checkIn.getFlowStatus() <= (CheckIn.FlowStatus.CONFIG.getCode())) {
            // 删除床位配置
            CheckInConfig checkInConfig = checkInConfigService.findCurrentConfigByElderId(checkIn.getElderId());
            if (ObjectUtil.isNotEmpty(checkInConfig)) {
                // 床位状态
                Bed bedByNum = bedMapper.getBedByNum(checkInConfig.getBedNo());
                bedByNum.setBedStatus(0);
                bedMapper.updateBed(bedByNum);
                //bedElderMapper.deleteByElderId(checkIn.getElderId());
                //清除老人床位编号和id
                elderService.clearBedNum(checkIn.getElderId());
            }
        }

        if (checkIn.getFlowStatus().equals(CheckIn.FlowStatus.APPLY.getCode())) {
            // 删除数据
            checkIn.setReviewInfo("");
        }
        checkInMapper.updateByPrimaryKeySelective(checkIn);

        //  操作记录
        //从当前线程中获取用户数据
        String subject = UserThreadLocal.getSubject();
        User user = JSON.parseObject(subject, User.class);
        //记录操作记录
        String name = cn.hutool.core.util.EnumUtil.getBy(CheckIn.FlowStatus::getCode, checkIn.getFlowStatus()).getName();

        RecoreVo recoreVo = getRecoreVo(checkIn,
                user,
                AccraditationRecordConstant.AUDIT_STATUS_WITHDRAWS,
                "撤回",
                "撤回申请-" + name, "",
                user.getId(),
                AccraditationRecordConstant.RECORD_HANDLE_TYPE_PROCESSED);
        accraditationRecordService.insert(recoreVo);

        actFlowCommService.withdrawTask(taskId, false);
        return ResponseResult.success(BeanUtil.toBean(checkIn, CheckInVo.class));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ResponseResult<CheckInVo> disapprove(Long id, String message, String taskId) {
        // 流程状态 操作记录
        CheckIn checkIn = checkInMapper.selectByPrimaryKey(id);
        // 修改点：入住单不存在时直接拦截，避免 NPE
        if (checkIn == null) {
            throw new BaseException("入住单不存在");
        }
        // 修改点：驳回前终态校验——已完成（FINISHED）入住单禁止驳回回退；
        // 已进入签约办理（SIGN=4，法务节点）后状态已接近落定，同样禁止驳回回退到申请态。
        if (CheckIn.Status.FINISHED.getCode().equals(checkIn.getStatus())) {
            throw new BaseException("已完成入住流程，不可驳回");
        }
        if (CheckIn.FlowStatus.SIGN.getCode().equals(checkIn.getFlowStatus())) {
            throw new BaseException("已进入签约办理，不可驳回");
        }
        // 越权校验：驳回仅允许当前任务办理人或流程发起人
        actFlowCommService.assertTaskOperatable(taskId, "驳回");
        //设置流程状态
        checkIn.setFlowStatus(CheckIn.FlowStatus.APPLY.getCode());
        checkIn.setReviewInfo(null);
        //
        checkInMapper.updateByPrimaryKeySelective(checkIn);
        //  操作记录
        //从当前线程中获取用户数据
        String subject = UserThreadLocal.getSubject();
        User user = JSON.parseObject(subject, User.class);

        //完成任务
        actFlowCommService.completeProcess("", taskId, user.getId().toString(), 3, null);

        //保存审核记录
        RecoreVo recoreVo = getRecoreVo(checkIn,
                user,
                AccraditationRecordConstant.AUDIT_STATUS_DISAPPROVE,
                message, "驳回申请-入住审批", "养老顾问处理-入住申请",
                checkIn.getApplicatId(),
                AccraditationRecordConstant.RECORD_HANDLE_TYPE_PROCESSED);
        accraditationRecordService.insert(recoreVo);

        return ResponseResult.success(BeanUtil.toBean(checkIn, CheckInVo.class));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ResponseResult<CheckInVo> cancel(Long id, String taskId) {
        // 流程状态 操作记录
        CheckIn checkIn = checkInMapper.selectByPrimaryKey(id);
        // 修改点：入住单不存在时直接拦截，避免 NPE
        if (checkIn == null) {
            throw new BaseException("入住单不存在");
        }
        // 修改点：撤销前终态校验——已完成（FINISHED）/已关闭（CLOSED）入住单禁止撤销，
        // 否则 close() 会删除已入住老人，导致余额/合同/护理任务全部孤儿（资损）。
        if (CheckIn.Status.FINISHED.getCode().equals(checkIn.getStatus())
                || CheckIn.Status.CLOSED.getCode().equals(checkIn.getStatus())) {
            throw new BaseException("当前状态不可撤销");
        }
        // 越权校验：撤销仅允许当前任务办理人或流程发起人
        actFlowCommService.assertTaskOperatable(taskId, "撤销");
        //设置流程状态
        checkIn.setFlowStatus(checkIn.getFlowStatus() - 1);
        checkIn.setStatus(CheckIn.Status.CLOSED.getCode());
        checkInMapper.updateByPrimaryKeySelective(checkIn);

        //删除老人数据
        close(checkIn);
        //  操作记录
        //从当前线程中获取用户数据
        String subject = UserThreadLocal.getSubject();
        User user = JSON.parseObject(subject, User.class);

        //记录操作记录
        RecoreVo recoreVo = getRecoreVo(checkIn, user,
                AccraditationRecordConstant.AUDIT_STATUS_CANCEL, "撤销",
                "撤销申请-入住申请", "",
                null, AccraditationRecordConstant.RECORD_HANDLE_TYPE_PROCESSED);
        accraditationRecordService.insert(recoreVo);

        actFlowCommService.closeProcess(taskId, CheckIn.Status.CLOSED.getCode());
        return ResponseResult.success(BeanUtil.toBean(checkIn, CheckInVo.class));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ResponseResult<CheckInVo> review(CheckInDto checkInDto) {
        CheckIn checkIn = checkInMapper.selectByPrimaryKey(checkInDto.getId());
        // 修改点：入住单不存在时直接拦截，避免 NPE
        if (checkIn == null) {
            throw new BaseException("入住单不存在");
        }
        JSONObject jsonObject = JSON.parseObject(checkInDto.getReviewInfo(), JSONObject.class);
        jsonObject.put("r1", checkInDto.getReviewInfo1());
        jsonObject.put("r2", checkInDto.getReviewInfo2());
        checkIn.setReviewInfo(JSONUtil.toJsonStr(jsonObject));

        // 修改点：暂存（save=1）仅保存评估信息，不推进流程状态、不 completeProcess——
        // 原实现先 CAS 推进 flowStatus 再判断暂存，导致暂存后业务状态已到下一步但
        // 工作流任务仍停留在当前节点，下次提交时流程卡死。
        if (ObjectUtil.isNotEmpty(checkInDto.getSave()) && checkInDto.getSave().equals(1)) {
            checkInMapper.updateByPrimaryKeySelective(checkIn);
            return ResponseResult.success(BeanUtil.toBean(checkIn, CheckInVo.class));
        }

        // 正式提交：CAS 抢占推进（入住评估 REVIEW → 入住审核 APPROVAL），阻断并发/重复提交导致的状态回退
        casFlowStatusOrThrow(checkIn, CheckIn.FlowStatus.APPROVAL.getCode());
        //设置流程状态
        checkIn.setFlowStatus(CheckIn.FlowStatus.APPROVAL.getCode());
        checkInMapper.updateByPrimaryKeySelective(checkIn);

        //  操作记录
        //从当前线程中获取用户数据
        String subject = UserThreadLocal.getSubject();
        User user = JSON.parseObject(subject, User.class);

        //完成流程
        actFlowCommService.completeProcess("", checkInDto.getTaskId(), user.getId().toString(), 1, null);

        //记录操作记录
        Long nextAssignee = actFlowCommService.getNextAssignee("checkIn", "checkIn:" + checkIn.getId());

        RecoreVo recoreVo = getRecoreVo(checkIn, user, AccraditationRecordConstant.AUDIT_STATUS_PASS,
                "同意", "护理部组长处理-入住评估",
                "院长处理-入住审批", nextAssignee
                , AccraditationRecordConstant.RECORD_HANDLE_TYPE_PROCESSED);
        accraditationRecordService.insert(recoreVo);

        // 修改点：评估通过后自动定级联动（评估分→护理等级→入住配置）。
        applyAssessmentGrade(checkIn);

        return ResponseResult.success(BeanUtil.toBean(checkIn, CheckInVo.class));
    }

    /**
     * 关闭入住申请：释放床位并删除老人档案
     */
    private void close(CheckIn checkIn) {
        // 修改点：必须先按老人ID查出入住配置并释放床位，再删除老人数据。
        CheckInConfig checkInConfig = checkInConfigService.findCurrentConfigByElderId(checkIn.getElderId());
        if (ObjectUtil.isNotEmpty(checkInConfig)) {
            // 床位状态置为空闲
            Bed bedByNum = bedMapper.getBedByNum(checkInConfig.getBedNo());
            if (ObjectUtil.isNotEmpty(bedByNum)) {
                bedByNum.setBedStatus(0);
                bedMapper.updateBed(bedByNum);
            } else {
                log.warn("关闭入住申请时未找到床位, elderId={}, bedNo={}", checkIn.getElderId(), checkInConfig.getBedNo());
            }
        }
        //删除老人数据
        elderService.deleteByPrimaryKey(checkIn.getElderId());
    }

    /**
     * 评估结论自动定级联动（解析 lastGrade/assessmentTotal 匹配护理等级并写入入住配置）
     */
    private void applyAssessmentGrade(CheckIn checkIn) {
        try {
            String reviewInfo2 = checkInDtoReviewInfo2(checkIn);
            if (reviewInfo2 == null) {
                return;
            }
            JSONObject review = JSON.parseObject(reviewInfo2, JSONObject.class);
            String lastGrade = review.getString("lastGrade");
            if (lastGrade == null || lastGrade.trim().isEmpty()) {
                log.warn("评估自动定级跳过：评估报告缺少 lastGrade, checkInId={}", checkIn.getId());
                return;
            }
            String targetGradeName = lastGrade.trim();
            if (review.containsKey("assessmentTotal")) {
                try {
                    int total = review.getInteger("assessmentTotal");
                    CareGrade computed = CareGrade.ofTotal(total);
                    if (computed != null && !computed.getName().equals(lastGrade.trim())) {
                        log.info("评估定级交叉校验不一致：前端等级[{}]与总分反算[{}](total={})不符，以总分反算为准, checkInId={}",
                                lastGrade, computed.getName(), total, checkIn.getId());
                        targetGradeName = computed.getName();
                    }
                } catch (Exception e) {
                    log.warn("评估总分反算失败，沿用前端等级名, checkInId={}", checkIn.getId(), e);
                }
            }
            NursingLevel nursingLevel = nursingLevelService.findByName(targetGradeName);
            if (nursingLevel == null) {
                log.warn("评估自动定级跳过：未匹配到护理等级, lastGrade={}, checkInId={}", lastGrade, checkIn.getId());
                return;
            }
            if (nursingLevel.getPlanId() == null) {
                log.warn("评估自动定级告警：护理等级[{}]未配置关联护理计划(planId为空)，将导致后续无法生成护理任务, checkInId={}",
                        lastGrade, checkIn.getId());
            }
            checkInConfigService.applyNursingLevel(checkIn.getElderId(), nursingLevel.getId());
        } catch (Exception e) {
            log.error("评估自动定级联动异常, checkInId={}, elderId={}", checkIn.getId(), checkIn.getElderId(), e);
        }
    }

    /**
     * 从入住申请取出评估报告（reviewInfo2）字符串
     */
    private String checkInDtoReviewInfo2(CheckIn checkIn) {
        String reviewInfo = checkIn.getReviewInfo();
        if (reviewInfo == null || reviewInfo.trim().isEmpty()) {
            return null;
        }
        JSONObject jsonObject = JSON.parseObject(reviewInfo, JSONObject.class);
        return jsonObject.getString("r2");
    }

    /**
     * 获取操作记录数据（复用 RecoreVoBuilder）
     */
    private RecoreVo getRecoreVo(CheckIn checkIn, User user, Integer status, String option, String step, String nextStep, Long nextAssignee, Integer handleType) {
        return RecoreVoBuilder.buildRecoreVo(checkIn.getId(), AccraditationRecordConstant.RECORD_TYPE_CHECK_IN,
                checkIn.getFlowStatus(), user, status, option, step, nextStep, nextAssignee, handleType);
    }

    /**
     * CAS 状态推进守卫——仅当 flow_status 仍为期望值时更新为目标值
     */
    private void casFlowStatusOrThrow(CheckIn checkIn, Integer targetStatus) {
        int rows = checkInMapper.casFlowStatus(checkIn.getId(), checkIn.getFlowStatus(), targetStatus);
        if (rows == 0) {
            log.warn("入住审批并发拦截：流程状态已变更。checkInId={}, expectFlowStatus={}, targetFlowStatus={}",
                    checkIn.getId(), checkIn.getFlowStatus(), targetStatus);
            throw new BaseException("该入住单已被其他人处理，请刷新后重试");
        }
    }

}
