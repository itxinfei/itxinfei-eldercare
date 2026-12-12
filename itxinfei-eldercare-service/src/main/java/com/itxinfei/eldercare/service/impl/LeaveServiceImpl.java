package com.itxinfei.eldercare.service.impl;

import com.alibaba.fastjson.JSON;
import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.base.ResponseResult;
import com.itxinfei.eldercare.constant.AccraditationRecordConstant;
import com.itxinfei.eldercare.constant.PendingTasksConstant;
import com.itxinfei.eldercare.dto.LeaveDto;
import com.itxinfei.eldercare.dto.LeaveQueryDto;
import com.itxinfei.eldercare.entity.AccraditationRecord;
import com.itxinfei.eldercare.entity.Elder;
import com.itxinfei.eldercare.entity.Leave;
import com.itxinfei.eldercare.entity.User;
import com.itxinfei.eldercare.exception.BaseException;
import com.itxinfei.eldercare.mapper.AccraditationRecordMapper;
import com.itxinfei.eldercare.mapper.ElderMapper;
import com.itxinfei.eldercare.mapper.LeaveMapper;
import com.itxinfei.eldercare.service.AccraditationRecordService;
import com.itxinfei.eldercare.service.ActFlowCommService;
import com.itxinfei.eldercare.service.LeaveService;
import com.itxinfei.eldercare.utils.CodeUtil;
import com.itxinfei.eldercare.utils.ObjectUtil;
import com.itxinfei.eldercare.utils.RecoreVoBuilder;
import com.itxinfei.eldercare.utils.UserThreadLocal;
import com.itxinfei.eldercare.vo.LeaveVo;
import com.itxinfei.eldercare.vo.RecoreVo;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 请假Service实现类
 */
@Slf4j
@Service
public class LeaveServiceImpl implements LeaveService {

    private static final String LEAVE_CODE_PREFIX = "QJ";

    @Autowired
    private LeaveMapper leaveMapper;

    @Autowired
    private RedisTemplate<String, String> redisTemplate;

    @Autowired
    private AccraditationRecordMapper accraditationRecordMapper;

    @Autowired
    private ActFlowCommService actFlowCommService;

    @Autowired
    private AccraditationRecordService accraditationRecordService;

    @Autowired
    private ElderMapper elderMapper;

    @Autowired
    private com.itxinfei.eldercare.mapper.DeptMapper deptMapper;

    @Autowired
    private com.itxinfei.eldercare.mapper.UserMapper userMapper;

    /**
     * 请假申请
     */
    @Override
    // 修改点：补 rollbackFor。默认只对 RuntimeException 回滚，
    // 本方法会调用 Activiti 接口（可能抛受检异常），漏配将导致老人状态已改、流程未启动的数据不一致。
    @Transactional(rollbackFor = Exception.class)
    public ResponseResult createLeave(Leave leave) {

        // 验证是否已在请假中
        Long elderId = leave.getElderId();
        Leave dbLeave = leaveMapper.selectByElderId(elderId);
        if (dbLeave != null && leave.getFlowStatus() == null) {
            return ResponseResult.error(dbLeave.getName() + "已发起请假申请");
        }

        if (ObjectUtil.isNotEmpty(leave.getTaskId())) {
            // 修改模式：不重复修改老人状态
            Leave oldLeave = leaveMapper.getLeaveByCode(leave.getLeaveCode());
            // 修改点1：oldLeave 可能为空（leaveCode 不存在/被删除），原代码直接 .getElderId() 会 NPE
            if (oldLeave == null) {
                log.warn("请假单不存在，无法修改, leaveCode={}", leave.getLeaveCode());
                return ResponseResult.error("请假单不存在或已被删除");
            }
            // 修改点2：换老人时，原代码只把「新老人」置为 1（在院），
            // 却没把「原老人」从请假中恢复为在院，导致原老人被永久卡在请假状态。
            if (!oldLeave.getElderId().equals(leave.getElderId())) {
                // 原老人恢复为在院
                Elder oldElder = new Elder();
                oldElder.setId(oldLeave.getElderId());
                oldElder.setStatus(1);
                elderMapper.updateByPrimaryKeySelective(oldElder);
                // 新老人置为请假中
                Elder elder = new Elder();
                elder.setId(leave.getElderId());
                elder.setStatus(2);
                elderMapper.updateByPrimaryKeySelective(elder);
            }
        }

        // 从当前线程获取登录用户
        String subject = UserThreadLocal.getSubject();
        User user = JSON.parseObject(subject, User.class);

        // 请假标题
        String title = leave.getName() + "的请假申请";
        leave.setTitle(title);
        leave.setFlowStatus(Leave.FlowStatus.APPLY.getCode());
        leave.setStatus(Leave.Status.APPLICATION.getCode());

        if (leave.getLeaveCode() != null) {
            // 修改模式
            if (!user.getId().equals(leave.getApplicatId())) {
                return ResponseResult.error("不是申请人，不能提交数据");
            }
            leaveMapper.update(leave);
        } else {
            // 新增模式
            leave.setApplicat(user.getRealName());
            leave.setApplicatId(user.getId());
            leave.setCreateTime(LocalDateTime.now());
            leave.setCreateBy(user.getId());

            // 生成请假单号
            String leaveCode = CodeUtil.generateCode(LEAVE_CODE_PREFIX, redisTemplate, 5);
            leave.setLeaveCode(leaveCode);

            // 申请人部门编号
            String deptNo = user.getDeptNo();
            leave.setDeptNo(deptNo);

            leaveMapper.createLeave(leave);

            // 修改老人状态为请假中
            Elder elder = new Elder();
            elder.setId(leave.getElderId());
            elder.setStatus(2);
            elderMapper.updateByPrimaryKeySelective(elder);
        }

        // 完成/启动流程
        if (ObjectUtil.isNotEmpty(leave.getTaskId())) {
            actFlowCommService.completeProcess(leave.getTitle(), leave.getTaskId(), user.getId().toString(), 1, leave.getStatus());
        } else {
            Map<String, Object> variables = setVariables(leave.getLeaveCode());
            actFlowCommService.start(leave.getId(), "leave", user, variables, true);
        }

        // 保存审核记录
        Long nextAssignee = actFlowCommService.getNextAssignee("leave", "leave:" + leave.getId());
        RecoreVo recoreVo = getRecoreVo(
                leave,
                user,
                AccraditationRecordConstant.AUDIT_STATUS_PASS,
                "",
                "发起申请-申请请假",
                "护理组长审批-请假审批",
                nextAssignee,
                AccraditationRecordConstant.RECORD_HANDLE_TYPE_PROCESSED);
        accraditationRecordService.insert(recoreVo);

        return ResponseResult.success("提交成功");
    }

    /**
     * 获取操作记录数据
     */
    private RecoreVo getRecoreVo(Leave leave, User user, Integer status, String option,
                                 String step, String nextStep, Long nextAssignee, Integer handleType) {
        return RecoreVoBuilder.buildRecoreVo(leave.getId(), PendingTasksConstant.TASK_TYPE_LEAVE,
                leave.getFlowStatus(), user, status, option, step, nextStep, nextAssignee, handleType);
    }

    /**
     * 设置流程变量
     */
    public Map<String, Object> setVariables(String leaveCode) {
        Map<String, Object> variables = new HashMap<>();

        Leave leave = leaveMapper.getLeaveByCode(leaveCode);
        Long applicatId = leave.getApplicatId();
        variables.put("assignee0", applicatId);
        variables.put("assignee0Name", leave.getApplicat());
        variables.put("processTitle", leave.getTitle());

        // 护理部部门编号
        com.itxinfei.eldercare.entity.Dept dept = deptMapper.selectByDeptNo(com.itxinfei.eldercare.constant.RetreatConstant.NURSING_DEPT_CODE);
        Long leaderId = dept.getLeaderId();
        variables.put("assignee1", leaderId);

        // 流程类型：请假
        variables.put("processType", PendingTasksConstant.TASK_TYPE_LEAVE);
        variables.put("processCode", leave.getLeaveCode());
        variables.put("processStatus", 1);

        return variables;
    }

    /**
     * 查询请假信息
     */
    @Override
    public ResponseResult<LeaveVo> getLeave(String leaveCode, String assigneeId, Integer flowStatus, String taskId) {

        Leave leave = leaveMapper.getLeaveByCode(leaveCode);
        // 修改点：请假单不存在时直接返回错误，避免后续 NPE
        if (leave == null) {
            return ResponseResult.error("请假单不存在");
        }
        List<AccraditationRecord> accraditationRecordList = accraditationRecordMapper
                .getAccraditationRecordByBuisId(leave.getId(), PendingTasksConstant.TASK_TYPE_LEAVE);

        LeaveVo vo = new LeaveVo();
        vo.setLeave(leave);
        vo.setAccraditationRecords(accraditationRecordList);
        vo.setIsShow(1);
        vo.setIsRevocation(false);

        Integer dbFlowStatus = leave.getFlowStatus();

        // 撤回逻辑：flowStatus=1（护理组长审批中），操作人是申请人，前端传的是申请状态
        if (dbFlowStatus.equals(Leave.FlowStatus.NURSE_APPROVAL.getCode())
                && leave.getApplicatId().equals(Long.valueOf(assigneeId))
                && flowStatus.equals(Leave.FlowStatus.APPLY.getCode())
                && leave.getStatus().equals(Leave.Status.APPLICATION.getCode())) {
            vo.setIsRevocation(true);
        }

        if (flowStatus < 0) {
            flowStatus = leave.getFlowStatus();
        }

        Integer isShow = 1;
        if (ObjectUtil.isNotEmpty(taskId)) {
            isShow = actFlowCommService.isCurrentUserAndStep(taskId, flowStatus, leave);
        }

        // 撤回按钮：是上一个节点的审核人
        vo.setIsRevocation(isShow == 2 && flowStatus.equals(leave.getFlowStatus() - 1)
                && leave.getStatus().equals(Leave.Status.APPLICATION.getCode()));

        if (isShow.equals(2) || isShow.equals(3)) {
            isShow = 1;
        }

        vo.setIsShow(isShow);
        vo.setType(PendingTasksConstant.TASK_TYPE_LEAVE);

        // 审批通过后不可撤回
        if (flowStatus.equals(Leave.FlowStatus.NURSE_APPROVAL.getCode())) {
            vo.setIsRevocation(false);
        }

        // 查询下一个审批人
        AccraditationRecord lastRecord = accraditationRecordMapper
                .getLastByBuisId(leave.getId(), PendingTasksConstant.TASK_TYPE_LEAVE);
        if (ObjectUtil.isNotEmpty(lastRecord)) {
            vo.setNextApprover(lastRecord.getNextApproverRole());
        }

        return ResponseResult.success(vo);
    }

    /**
     * 提交请假申请（审批流转）
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public ResponseResult submitLeave(LeaveDto leaveDto) {

        String subject = UserThreadLocal.getSubject();
        User user = JSON.parseObject(subject, User.class);

        // 校验操作人
        if (leaveDto.getAssigneeId() == null || !leaveDto.getAssigneeId().equals(user.getId().toString())) {
            return ResponseResult.error("当前任务不属于你");
        }

        Leave leave = leaveMapper.getLeaveByCode(leaveDto.getCode());

        // 已完成则不能再次提交
        if (Leave.Status.FINISHED.getCode().equals(leave.getStatus())) {
            throw new BaseException("该请假申请已完成");
        }

        RecoreVo recoreVo = new RecoreVo();
        recoreVo.setRealName(user.getRealName());
        recoreVo.setUserId(user.getId());
        recoreVo.setStatus(AccraditationRecordConstant.AUDIT_STATUS_PASS);
        recoreVo.setId(leave.getId());
        recoreVo.setType(PendingTasksConstant.TASK_TYPE_LEAVE);
        recoreVo.setFlowStatus(leave.getFlowStatus());

        // 护理组长审批（formKey="1"）
        if (leave.getFlowStatus().equals(Leave.FlowStatus.NURSE_APPROVAL.getCode())) {
            recoreVo.setOption("同意");
            recoreVo.setStep("护理组长审批-请假审批");
            recoreVo.setNextStep("");
            recoreVo.setHandleType(AccraditationRecordConstant.RECORD_HANDLE_TYPE_AUDIT);

            // 更新请假状态为已完成
            leave.setStatus(Leave.Status.FINISHED.getCode());
            leaveMapper.updateStatus(leave.getId(), Leave.Status.FINISHED.getCode());

            // 更新老人状态为请假中
            Elder elder = new Elder();
            elder.setId(leave.getElderId());
            elder.setStatus(2);
            elderMapper.updateByPrimaryKeySelective(elder);
        }

        // 完成任务
        actFlowCommService.completeProcess("", leaveDto.getTaskId(), user.getId().toString(), 1, leave.getStatus());

        // 保存操作记录
        Long nextAssignee = actFlowCommService.getNextAssignee("leave", "leave:" + leave.getId());
        recoreVo.setNextAssignee(nextAssignee);
        accraditationRecordService.insert(recoreVo);

        return ResponseResult.success("提交成功");
    }

    /**
     * 审核拒绝
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public ResponseResult auditReject(String leaveCode, String reject, String taskId) {

        String subject = UserThreadLocal.getSubject();
        User user = JSON.parseObject(subject, User.class);

        Leave leave = leaveMapper.getLeaveByCode(leaveCode);
        if (leave == null) {
            throw new BaseException("请假单不存在");
        }
        // 修改点：加终态校验——已完成（FINISHED）/已关闭（CLOSED）的请假单不可驳回，
        // 避免已完成的请假被回退关闭导致老人状态不一致。
        if (Leave.Status.FINISHED.getCode().equals(leave.getStatus())
                || Leave.Status.CLOSED.getCode().equals(leave.getStatus())) {
            throw new BaseException("当前请假单状态不可驳回");
        }

        // 修改请假状态为已关闭
        leaveMapper.updateStatus(leave.getId(), Leave.Status.CLOSED.getCode());

        // 完成任务
        actFlowCommService.closeProcess(taskId, PendingTasksConstant.TASK_STATUS_CLOSED);

        // 保存审核记录
        RecoreVo recoreVo = getRecoreVo(leave, user,
                AccraditationRecordConstant.AUDIT_STATUS_REJECT,
                reject,
                "护理组长-请假审批",
                "",
                null,
                AccraditationRecordConstant.RECORD_HANDLE_TYPE_AUDIT);
        accraditationRecordService.insert(recoreVo);

        // 恢复老人状态
        Elder elder = new Elder();
        elder.setId(leave.getElderId());
        elder.setStatus(1);
        elderMapper.updateByPrimaryKeySelective(elder);

        return ResponseResult.success();
    }

    /**
     * 撤回
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public ResponseResult revocation(String leaveCode, Integer flowStatus, String taskId) {

        String subject = UserThreadLocal.getSubject();
        User user = JSON.parseObject(subject, User.class);

        Leave leave = leaveMapper.getLeaveByCode(leaveCode);
        if (leave == null) {
            throw new BaseException("请假单不存在");
        }

        // 已审核则不能撤回
        if (leave.getFlowStatus() > flowStatus) {
            throw new BaseException("请假单已审核，不能撤回");
        }

        // 越权校验：撤回仅允许流程发起人或该任务办理人
        actFlowCommService.assertTaskOperatable(taskId, "撤回");

        // 流程状态回退
        Integer state = flowStatus - 1;
        leaveMapper.updateLeaveFlowStatus(leave.getId(), state);

        // 撤回任务
        actFlowCommService.withdrawTask(taskId, false);

        // 保存审核记录
        String currentStep = "撤回处理-申请请假";
        if (leave.getFlowStatus().equals(Leave.FlowStatus.NURSE_APPROVAL.getCode())) {
            currentStep = "撤回审批-请假审批";
        }
        RecoreVo recoreVo = getRecoreVo(leave, user,
                AccraditationRecordConstant.AUDIT_STATUS_WITHDRAWS,
                "",
                currentStep,
                "",
                null,
                AccraditationRecordConstant.RECORD_HANDLE_TYPE_AUDIT);
        accraditationRecordService.insert(recoreVo);

        return ResponseResult.success();
    }

    /**
     * 驳回
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public ResponseResult disapprove(String leaveCode, String message, String taskId) {

        String subject = UserThreadLocal.getSubject();
        User user = JSON.parseObject(subject, User.class);

        Leave leave = leaveMapper.getLeaveByCode(leaveCode);
        if (leave == null) {
            throw new BaseException("请假单不存在");
        }

        // 越权校验：驳回仅允许当前任务办理人或流程发起人
        actFlowCommService.assertTaskOperatable(taskId, "驳回");

        // 回退到申请状态
        leaveMapper.updateLeaveFlowStatus(leave.getId(), Leave.FlowStatus.APPLY.getCode());

        actFlowCommService.rollBackTask(taskId, true);

        // 保存审核记录
        RecoreVo recoreVo = getRecoreVo(leave, user,
                AccraditationRecordConstant.AUDIT_STATUS_DISAPPROVE,
                message,
                "驳回申请-请假审批",
                "",
                null,
                AccraditationRecordConstant.RECORD_HANDLE_TYPE_AUDIT);
        accraditationRecordService.insert(recoreVo);

        return ResponseResult.success();
    }

    /**
     * 撤销
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public ResponseResult cancel(String leaveCode, String taskId) {
        String subject = UserThreadLocal.getSubject();
        User user = JSON.parseObject(subject, User.class);

        Leave leave = leaveMapper.getLeaveByCode(leaveCode);
        if (leave == null) {
            throw new BaseException("请假单不存在");
        }
        // 修改点：加终态校验——已完成（FINISHED）/已关闭（CLOSED）的请假单不可撤销。
        if (Leave.Status.FINISHED.getCode().equals(leave.getStatus())
                || Leave.Status.CLOSED.getCode().equals(leave.getStatus())) {
            throw new BaseException("当前请假单状态不可撤销");
        }

        // 流程状态回退
        leaveMapper.updateLeaveFlowStatus(leave.getId(), leave.getFlowStatus() - 1);
        // 状态改为已关闭
        leaveMapper.updateStatus(leave.getId(), Leave.Status.CLOSED.getCode());

        // 恢复老人状态
        Elder elder = new Elder();
        elder.setId(leave.getElderId());
        elder.setStatus(1);
        elderMapper.updateByPrimaryKeySelective(elder);

        actFlowCommService.closeProcess(taskId, PendingTasksConstant.TASK_STATUS_CLOSED);

        // 保存审核记录
        RecoreVo recoreVo = getRecoreVo(leave, user,
                AccraditationRecordConstant.AUDIT_STATUS_DISAPPROVE,
                "",
                "撤销申请-申请请假",
                "",
                null,
                AccraditationRecordConstant.RECORD_HANDLE_TYPE_PROCESSED);
        accraditationRecordService.insert(recoreVo);

        return ResponseResult.success();
    }

    /**
     * 销假（老人请假后返院确认）
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public ResponseResult reportBack(String leaveCode) {

        String subject = UserThreadLocal.getSubject();
        User user = JSON.parseObject(subject, User.class);

        Leave leave = leaveMapper.getLeaveByCode(leaveCode);
        if (leave == null) {
            throw new BaseException("请假单不存在");
        }

        // 仅"审批通过（已完成）"的请假单可销假，申请中/已关闭/已撤销的不允许
        if (!Leave.Status.FINISHED.getCode().equals(leave.getStatus())) {
            throw new BaseException("当前请假单状态不允许销假");
        }

        // 校验老人当前确实处于"请假中"，避免重复销假或老人状态已被其他流程改变时误改
        Elder dbElder = elderMapper.selectByPrimaryKey(leave.getElderId());
        if (dbElder == null) {
            throw new BaseException("老人不存在");
        }
        if (dbElder.getStatus() == null || dbElder.getStatus() != 2) {
            throw new BaseException("老人当前不在请假中，无需销假");
        }

        // 恢复老人为在住
        Elder elder = new Elder();
        elder.setId(leave.getElderId());
        elder.setStatus(1);
        elderMapper.updateByPrimaryKeySelective(elder);

        // 留痕（销假不涉及流程节点，handleType 标记为业务处理）
        RecoreVo recoreVo = getRecoreVo(leave, user,
                AccraditationRecordConstant.AUDIT_STATUS_PASS,
                "返院确认",
                "销假-返院确认",
                "",
                null,
                AccraditationRecordConstant.RECORD_HANDLE_TYPE_PROCESSED);
        accraditationRecordService.insert(recoreVo);

        log.info("销假成功，老人恢复在住, leaveCode={}, elderId={}, operator={}",
                leaveCode, leave.getElderId(), user.getId());
        return ResponseResult.success("销假成功");
    }

    /**
     * 请假管理列表查询
     * 修改点：增加 @DataScope 注解，按登录用户部门权限过滤请假数据（leave 表已含 dept_no 列，
     * LeaveMapper.selectByPage 已预留 ${params.dataScope} 占位符）。
     * 传入 leaveQueryDto.getParams()（与切面注入为同一 Map 引用），使 Mapper 能读取到部门隔离 SQL。
     */
    @Override
    @com.itxinfei.eldercare.base.DataScope
    public ResponseResult selectByPage(LeaveQueryDto leaveQueryDto) {
        com.github.pagehelper.PageHelper.startPage(leaveQueryDto.getPageNum(), leaveQueryDto.getPageSize());
        List<Leave> list = leaveMapper.selectByPage(
                leaveQueryDto.getLeaveCode(),
                leaveQueryDto.getName(),
                leaveQueryDto.getIdCardNo(),
                leaveQueryDto.getStartTime(),
                leaveQueryDto.getEndTime(),
                leaveQueryDto.getParams());
        com.github.pagehelper.Page<Leave> page = (com.github.pagehelper.Page<Leave>) list;
        return ResponseResult.success(PageResponse.of(page, Leave.class));
    }
}
