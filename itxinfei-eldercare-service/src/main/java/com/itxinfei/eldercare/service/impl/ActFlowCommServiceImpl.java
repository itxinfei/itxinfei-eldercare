package com.itxinfei.eldercare.service.impl;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.NumberUtil;
import cn.hutool.core.util.StrUtil;
import com.itxinfei.eldercare.exception.BaseException;
import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.constant.PendingTasksConstant;
import com.itxinfei.eldercare.dto.PendingTasksDto;
import com.itxinfei.eldercare.entity.*;
import com.itxinfei.eldercare.mapper.AccraditationRecordMapper;
import com.itxinfei.eldercare.mapper.HiActinstMapper;
import com.itxinfei.eldercare.service.ActFlowCommService;
import com.itxinfei.eldercare.utils.ObjectUtil;
import com.itxinfei.eldercare.utils.UserThreadLocal;
import lombok.extern.slf4j.Slf4j;
import org.flowable.bpmn.model.Process;
import org.flowable.bpmn.model.*;
import org.flowable.engine.HistoryService;
import org.flowable.engine.RepositoryService;
import org.flowable.engine.RuntimeService;
import org.flowable.engine.TaskService;
import org.flowable.engine.history.HistoricActivityInstance;
import org.flowable.engine.history.HistoricActivityInstanceQuery;
import org.flowable.task.api.history.HistoricTaskInstance;
import org.flowable.task.api.history.HistoricTaskInstanceQuery;
import org.flowable.common.engine.impl.identity.Authentication;
import org.flowable.engine.repository.Deployment;
import org.flowable.engine.runtime.ProcessInstance;
import org.flowable.task.api.Task;
import org.flowable.task.api.TaskInfo;
import org.flowable.task.api.TaskQuery;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@Transactional
public class ActFlowCommServiceImpl implements ActFlowCommService {

    @Autowired
    private RepositoryService repositoryService;

    @Autowired
    private RuntimeService runtimeService;

    @Autowired
    private TaskService taskService;

    @Autowired
    private HistoryService historyService;

    @Autowired
    private HiActinstMapper hiActinstMapper;

    @Autowired
    private AccraditationRecordMapper accraditationRecordMapper;


    @Override
    public Long getNextAssignee(String formKey, String bussinessKey) {
        // 改用 list() 取列表：singleResult() 在命中多个待办时会抛 ActivitiException 导致提交事务整体回滚 500
        List<Task> tasks = taskService.createTaskQuery()
                .processDefinitionKey(formKey) //流程Key
                .processInstanceBusinessKey(bussinessKey)
                .list();
        if (ObjectUtil.isEmpty(tasks)) {
            return null;
        }
        // 下一节点办理人可能因审批部门未配置人员而为 null/空/非数字，
        // 原代码 Long.valueOf 直接抛异常；现安全解析，跳过空办理人，全部无效则返回 null（调用方对 null 已有容忍）
        for (Task task : tasks) {
            Long assignee = parseAssignee(task.getAssignee());
            if (assignee != null) {
                return assignee;
            }
        }
        log.warn("未解析到有效的下一审批人, formKey={}, bussinessKey={}", formKey, bussinessKey);
        return null;
    }

    /**
     * 安全解析流程任务办理人 ID
     *
     * @param assignee 任务 assignee 字符串
     * @return 用户ID；为空或格式非法时返回 null
     */
    private Long parseAssignee(String assignee) {
        if (StrUtil.isBlank(assignee)) {
            return null;
        }
        try {
            return Long.valueOf(assignee.trim());
        } catch (NumberFormatException e) {
            log.warn("流程任务办理人格式非法，无法解析下一审批人, assignee={}", assignee);
            return null;
        }
    }

    /**
     * 部署流程定义
     */
    @Override
    public void saveNewDeploy(FlowInfo flowInfo) {
        Deployment deployment = repositoryService.createDeployment()
                .addClasspathResource(flowInfo.getFilepath())
                .name(flowInfo.getFlowname())
                .key(flowInfo.getFlowkey())
                .deploy();
        // 修改点：移除调试用 System.out，统一走 SLF4J
        log.info("流程部署id：{}，名称：{}", deployment.getId(), deployment.getName());
    }

    /**
     * 启动流程实例
     */
    @Override
    public ProcessInstance startProcess(String formKey, Map<String, Object> variables, String bussinessKey, Long id) {
        variables.put("bussinessKey", bussinessKey);
        //启动流程
        log.info("【启动流程】，formKey ：{},bussinessKey:{}", formKey, bussinessKey);
        ProcessInstance processInstance = runtimeService.startProcessInstanceByKey(formKey, bussinessKey, variables);
        //流程实例ID
        String processDefinitionId = processInstance.getProcessDefinitionId();
        log.info("【启动流程】- 成功，processDefinitionId：{}", processDefinitionId);
        return processInstance;
    }

    /**
     * 查看个人任务列表
     */
    @Override
    public List<Map<String, Object>> myTaskList(String userid) {

        /**
         * 根据负责人id  查询任务
         */
        TaskQuery taskQuery = taskService.createTaskQuery().taskAssignee(userid);

        List<Task> list = taskQuery.orderByTaskCreateTime().desc().list();

        List<Map<String, Object>> listmap = new ArrayList<Map<String, Object>>();
        for (Task task : list) {
            Map<String, Object> map = new HashMap<String, Object>();
            map.put("taskid", task.getId());
            map.put("taskname", task.getName());
            map.put("description", task.getDescription());
            map.put("priority", task.getPriority());
            map.put("owner", task.getOwner());
            map.put("assignee", task.getAssignee());
            map.put("delegationState", task.getDelegationState());
            map.put("processInstanceId", task.getProcessInstanceId());
            map.put("executionId", task.getExecutionId());
            map.put("processDefinitionId", task.getProcessDefinitionId());
            map.put("createTime", task.getCreateTime());
            map.put("taskDefinitionKey", task.getTaskDefinitionKey());
            map.put("dueDate", task.getDueDate());
            map.put("category", task.getCategory());
            map.put("parentTaskId", task.getParentTaskId());
            map.put("tenantId", task.getTenantId());
            listmap.add(map);
        }

        return listmap;
    }

    /**
     * 查看个人任务信息
     * @param pendingTasksDto
     */
    @Override
    public PageResponse<PendingTasks> myTaskInfoList(PendingTasksDto pendingTasksDto) {

        /**
         * 根据负责人id  查询任务
         */
        HistoricTaskInstanceQuery taskQuery = historyService.createHistoricTaskInstanceQuery();

        if (ObjectUtil.isNotEmpty(pendingTasksDto.getIsHandle())) {
            //是否是待处理
            if (pendingTasksDto.getIsHandle() == 1) {
                taskQuery.finished();
            } else {
                taskQuery.unfinished();
            }
        }

        //判断是我的申请还是我的待办
        if (ObjectUtil.isNotEmpty(pendingTasksDto.getApplicatId())) {
            taskQuery.taskAssignee(pendingTasksDto.getApplicatId().toString());
            taskQuery.processVariableValueEquals("assignee0", pendingTasksDto.getApplicatId());
            taskQuery.taskNameLike("%申请");
        } else {
            taskQuery.taskAssignee(pendingTasksDto.getAssigneeId().toString());
            taskQuery.taskNameLike("%处理");
        }
        //时间范围
        if (ObjectUtil.isNotEmpty(pendingTasksDto.getStartTime()) && ObjectUtil.isNotEmpty(pendingTasksDto.getEndTime())) {
            taskQuery.taskCreatedAfter(pendingTasksDto.getStartTime()).taskCreatedBefore(pendingTasksDto.getEndTime());
        }
        //单据类别（1：退住，2：请假，3：入住）
        if (ObjectUtil.isNotEmpty(pendingTasksDto.getType())) {
            taskQuery.processVariableValueEquals("processType", pendingTasksDto.getType());
        }
        //请求的任务ID
        if (ObjectUtil.isNotEmpty(pendingTasksDto.getCode())) {
            taskQuery.processVariableValueEquals("processCode", pendingTasksDto.getCode());
        }

        //任务状态（1：申请中，2:已完成，3:已关闭）
        if (ObjectUtil.isNotEmpty(pendingTasksDto.getStatus())) {
            taskQuery.processVariableValueEquals("processStatus", pendingTasksDto.getStatus());
        }
        //模糊查询当前申请人的单据
        if (ObjectUtil.isNotEmpty(pendingTasksDto.getApplicat())) {
            taskQuery.processVariableValueLike("assignee0Name", "%" + pendingTasksDto.getApplicat() + "%");
        }

        //统计条数
        long count = taskQuery.count();
        //执行查询
        List<HistoricTaskInstance> list = taskQuery.includeProcessVariables().orderByHistoricTaskInstanceStartTime().desc().listPage((pendingTasksDto.getPageNum() - 1) * pendingTasksDto.getPageSize(), pendingTasksDto.getPageSize());


        //log.info(" 任务查询 {} " , taskQuery);
        //封装数据
        List<PendingTasks> pendingTasks = new ArrayList<>();
        for (HistoricTaskInstance task : list) {

            Map<String, Object> variableInstances = task.getProcessVariables();
            PendingTasks pendingTask = new PendingTasks();
            pendingTask.setId(task.getId());
            // 修改点：逐项判空防御——原实现对流程变量直接 toString、Long.valueOf(assignee)，
            // 脏数据/未签收任务（assignee=null）/bussinessKey 格式异常时必 NPE/NumberFormatException，
            // 导致整个待办列表接口 500。现改为关键字段缺失或格式异常时跳过该条任务（continue），
            // 单条脏数据不影响整页返回。
            Object processCode = variableInstances.get("processCode");
            if (processCode == null) { continue; }
            pendingTask.setCode(processCode.toString());

            Object processType = variableInstances.get("processType");
            if (processType == null) { continue; }
            try {
                pendingTask.setType(Integer.parseInt(processType.toString()));
            } catch (NumberFormatException e) { continue; }

            Object processTitle = variableInstances.get("processTitle");
            pendingTask.setTitle(processTitle == null ? "" : processTitle.toString());
            Object assignee0Name = variableInstances.get("assignee0Name");
            pendingTask.setApplicat(assignee0Name == null ? "" : assignee0Name.toString());

            Object processStatus = variableInstances.get("processStatus");
            if (processStatus == null) { continue; }
            try {
                pendingTask.setStatus(Integer.parseInt(processStatus.toString()));
            } catch (NumberFormatException e) { continue; }

            // assignee 可能为 null（未签收的组任务），非数字时跳过赋值
            if (task.getAssignee() != null) {
                try {
                    pendingTask.setAssigneeId(Long.valueOf(task.getAssignee()));
                } catch (NumberFormatException e) {
                    log.warn("待办任务 assignee 非数字格式, taskId={}, assignee={}", task.getId(), task.getAssignee());
                }
            }

            // bussinessKey 格式校验：必须为 "xxx:id" 格式
            Object bussinessKeyObj = variableInstances.get("bussinessKey");
            if (bussinessKeyObj == null) { continue; }
            String[] keyParts = bussinessKeyObj.toString().split(":");
            if (keyParts.length < 2) { continue; }
            Long bussinessId;
            try {
                bussinessId = Long.parseLong(keyParts[1]);
            } catch (NumberFormatException e) { continue; }
            pendingTask.setApplicationTime(getStartTime(bussinessId, pendingTask.getType()));
            if (!pendingTask.getStatus().equals(PendingTasksConstant.TASK_STATUS_APPLICATION)) {
                pendingTask.setFinishTime(getFinishTime(bussinessId, pendingTask.getType()));
            }
            pendingTask.setCheckInId(bussinessId);
            pendingTasks.add(pendingTask);
        }
        //按照申请时间倒序查询
        List<PendingTasks> tasks = pendingTasks.stream()
                .sorted(Comparator.comparing(PendingTasks::getApplicationTime).reversed())
                .collect(Collectors.toList());
        //数据返回，逻辑分页
        return PageResponse.of(tasks, pendingTasksDto.getPageNum(), pendingTasksDto.getPageSize(), (count + pendingTasksDto.getPageSize() - 1) / pendingTasksDto.getPageSize(), count);
    }

    /**
     * 修改点：审核记录可能尚未生成（如流程刚启动、历史脏数据），
     * 原实现直接 .getCreateTime() 会 NPE，导致整个待办/已办列表接口 500。
     * 现改为记录不存在时返回 null，由前端按空值展示。
     *
     * @param id   业务id
     * @param type 业务类型
     * @return 首条审核记录时间，无记录时为 null
     */
    private LocalDateTime getStartTime(Long id, Integer type) {
        AccraditationRecord record = accraditationRecordMapper.getFirstByBuisId(id, type);
        return record == null ? null : record.getCreateTime();
    }

    /**
     * 修改点：同 getStartTime，补充空值防御。
     *
     * @param id   业务id
     * @param type 业务类型
     * @return 末条审核记录时间，无记录时为 null
     */
    private LocalDateTime getFinishTime(Long id, Integer type) {
        AccraditationRecord record = accraditationRecordMapper.getLastByBuisId(id, type);
        return record == null ? null : record.getCreateTime();
    }


    /**
     * 修改点：校验当前操作人是否有权处理该流程任务。
     * <p>
     * 判定规则（满足其一即通过）：
     * <ol>
     *   <li>任务已签收，且办理人（assignee）就是当前操作人；</li>
     *   <li>任务未签收，且当前操作人在任务的候选用户列表中；</li>
     *   <li>任务未签收且未配置任何候选人（老数据兼容），此时放行并记录告警。</li>
     * </ol>
     * 不满足则抛出业务异常，阻止越权审批。
     *
     * @param task   流程任务
     * @param userId 当前操作人id（字符串形式）
     * @throws BaseException 无权处理该任务时抛出
     */
    private void assertTaskAssignable(Task task, String userId) {
        if (StrUtil.isBlank(userId)) {
            throw new BaseException("未获取到当前操作人，无法处理审批任务");
        }
        String assignee = task.getAssignee();
        if (StrUtil.isNotBlank(assignee)) {
            if (!assignee.equals(userId)) {
                log.warn("拦截越权审批：taskId={}, assignee={}, 操作人={}", task.getId(), assignee, userId);
                throw new BaseException("该任务不属于您，无法处理");
            }
            return;
        }
        // 未签收任务：校验候选人
        List<org.flowable.identitylink.api.IdentityLink> links =
                taskService.getIdentityLinksForTask(task.getId());
        if (CollUtil.isEmpty(links)) {
            log.warn("流程任务未配置办理人与候选人，放行但需关注流程定义。taskId={}, 操作人={}",
                    task.getId(), userId);
            return;
        }
        boolean candidate = links.stream()
                .anyMatch(link -> userId.equals(link.getUserId()));
        if (!candidate) {
            log.warn("拦截越权审批：taskId={} 候选人中不含操作人={}", task.getId(), userId);
            throw new BaseException("该任务不属于您，无法处理");
        }
    }

    /**
     * 完成提交任务
     */
    @Override
    public void completeProcess(String title, String taskId, String userId, Integer code, Integer status) {
        //任务Id 查询任务对象
        Task task = taskService.createTaskQuery().taskId(taskId).singleResult();

        // 修改点：原来任务不存在时仅打日志然后静默返回，业务数据已被修改却没有推进流程，
        // 造成"业务已完成、流程仍挂起"的不一致。现改为抛业务异常触发事务回滚。
        if (task == null) {
            log.error("完成流程任务失败，任务不存在, taskId={}", taskId);
            throw new BaseException("流程任务不存在或已被处理，taskId=" + taskId);
        }

        // 修改点：校验任务归属。原实现完全信任前端传入的 taskId，
        // 任意登录用户只要猜到/拿到他人 taskId 即可替别人完成审批（越权审批）。
        // 现要求当前操作人必须是任务的办理人，或该任务的候选人之一。
        assertTaskAssignable(task, userId);

        //任务对象  获取流程实例Id
        String processInstanceId = task.getProcessInstanceId();

        // 修改点：Authentication 为 ThreadLocal 存储，原实现设置后不在 finally 清理，
        // 线程池复用时下一个请求会继承上一个审批人身份（身份串号，越权审批）。
        // 现用 try-finally 确保方法退出时清理。
        Authentication.setAuthenticatedUserId(userId);
        try {
            HistoricTaskInstanceQuery historicTaskInstanceQuery = historyService.createHistoricTaskInstanceQuery().processInstanceId(processInstanceId);
            List<HistoricTaskInstance> list = historicTaskInstanceQuery.list();
            // 修改点：formKey 可能为空或非数字，原代码直接 equals/parseInt 会抛 NPE / NumberFormatException
            String currentFormKey = task.getFormKey();
            String nextFormKey = null;
            if (StrUtil.isNotBlank(currentFormKey) && NumberUtil.isInteger(currentFormKey)) {
                nextFormKey = (Integer.parseInt(currentFormKey) + 1) + "";
            }
            if (CollUtil.isNotEmpty(list)) {
                String finalNextFormKey = nextFormKey;
                list.forEach(v -> {
                    String formKey = v.getFormKey();
                    if (StrUtil.isBlank(formKey)) {
                        return;
                    }
                    if (formKey.equals(finalNextFormKey)) {
                        historyService.deleteHistoricTaskInstance(v.getId());
                    }
                    if (Integer.valueOf(3).equals(code) && "0".equals(formKey)) {
                        historyService.deleteHistoricTaskInstance(v.getId());
                    }
                });
            }
            //完成办理
            Map<String, Object> variables = new HashMap<>();
            if (ObjectUtil.isNotEmpty(status)) {
                variables.put("processStatus", status);
            }
            if (ObjectUtil.isNotEmpty(title)) {
                variables.put("processTitle", title);
            }
            variables.put("ops", code);
            taskService.complete(taskId, variables);
        } finally {
            Authentication.setAuthenticatedUserId(null);
        }
    }

    @Override
    public void start(Long id, String formKey, User user, Map<String, Object> variables, boolean autoFinished) {
        //使用流程变量设置字符串（格式 ： Evection:Id 的形式）
        //使用正在执行对象表中的一个字段BUSINESS_KEY(Activiti提供的一个字段)，让启动的流程（流程实例）关联业务
        String bussinessKey = formKey + ":" + id;
        ProcessInstance processInstance = startProcess(formKey, variables, bussinessKey, id);
        //	流程实例ID
        String processDefinitionId = processInstance.getProcessDefinitionId();
        log.info("processDefinitionId is {}", processDefinitionId);
        List<Map<String, Object>> taskList = myTaskList(user.getId().toString());
        if (!CollectionUtils.isEmpty(taskList)) {
            for (Map<String, Object> map : taskList) {
                if (map.get("assignee").toString().equals(user.getId().toString()) &&
                        map.get("processDefinitionId").toString().equals(processDefinitionId)) {
                    log.info("processDefinitionId is {}", map.get("processDefinitionId").toString());
                    log.info("taskid is {}", map.get("taskid").toString());
                    if (autoFinished) {
                        completeProcess("", map.get("taskid").toString(), user.getId().toString(), 1, PendingTasksConstant.TASK_STATUS_APPLICATION);
                    }
                }

            }
        }
    }

    /**
     * 撤销思路
     *  - 设置流程变量为已结束
     *  - 删除流程实例
     *
     * @param taskId 任务id
     * @param status 状态 1申请中 2已完成 3已关闭
     */
    @Override
    public void assertTaskOperatable(String taskId, String action) {

        // 越权校验：仅持 taskId 的高危操作（驳回/撤回）必须确认当前用户有资格。
        // 驳回/撤回针对的任务可能是活动任务（当前办理人驳回），也可能是已办历史任务
        // （上一节点办理人撤回自己的流转），而活动任务在 ACT_HI_TASKINST 中同样有记录，
        // 故统一用历史任务查询取办理人。
        Long currentUserId = UserThreadLocal.getMgtUserId();
        HistoricTaskInstance taskInstance = historyService.createHistoricTaskInstanceQuery()
                .taskId(taskId).singleResult();
        if (taskInstance == null) {
            throw new BaseException("审批任务不存在，无法" + action);
        }
        Object initiatorObj = runtimeService.getVariable(taskInstance.getProcessInstanceId(), "assignee0");
        boolean isInitiator = currentUserId != null && initiatorObj != null
                && currentUserId.toString().equals(initiatorObj.toString());
        boolean isAssignee = currentUserId != null
                && currentUserId.toString().equals(taskInstance.getAssignee());
        if (!isInitiator && !isAssignee) {
            log.warn("越权{}被拦截, taskId={}, currentUserId={}, taskAssignee={}, assignee0={}",
                    action, taskId, currentUserId, taskInstance.getAssignee(), initiatorObj);
            throw new BaseException("无权" + action + "该审批流程");
        }
    }

    public void closeProcess(String taskId, Integer status) {

        // 越权校验：本方法会物理删除流程实例，必须针对当前活动任务且确认操作者有资格。
        // 合法操作者：① 流程发起人(assignee0)——本人撤销；② 当前任务办理人——审核人拒绝/关闭。
        Long currentUserId = UserThreadLocal.getMgtUserId();
        Task activeTask = taskService.createTaskQuery().taskId(taskId).singleResult();
        if (activeTask == null) {
            throw new BaseException("审批任务不存在或已处理，无法关闭");
        }
        String processInstanceId = activeTask.getProcessInstanceId();
        Object initiatorObj = runtimeService.getVariable(processInstanceId, "assignee0");
        boolean isInitiator = currentUserId != null && initiatorObj != null
                && currentUserId.toString().equals(initiatorObj.toString());
        boolean isAssignee = currentUserId != null
                && currentUserId.toString().equals(activeTask.getAssignee());
        if (!isInitiator && !isAssignee) {
            log.warn("越权关闭审批流程被拦截, taskId={}, currentUserId={}, assignee={}, assignee0={}",
                    taskId, currentUserId, activeTask.getAssignee(), initiatorObj);
            throw new BaseException("无权关闭该审批流程");
        }

        //设置流程变量
        List<Task> instanceTasks = taskService.createTaskQuery().processInstanceId(processInstanceId).list();
        if (instanceTasks.isEmpty()) {
            throw new BaseException("审批流程任务异常，无法关闭");
        }
        String executionId = instanceTasks.get(0).getExecutionId();
        // 设置参数
        Map<String, Object> variable = new HashMap<>();
        // 设置为已关闭
        variable.put("processStatus", status);
        //记录流程变量
        runtimeService.setVariables(executionId, variable);
        //删除流程实例
        runtimeService.deleteProcessInstance(processInstanceId,"申请人撤销");

    }

    /**
     * 是否查看当前审核用户的任务
     *
     * @param taskId
     * @param status
     * @param checkIn
     * @return
     */
    // 修改点：三个重载方法原实现均对 historicTaskInstance 和 formKey 直接操作，
    // 任务不存在（null）或 formKey 为空时必 NPE。现提取公共方法统一判空。
    @Override
    public Integer isCurrentUserAndStep(String taskId, Integer status, CheckIn checkIn) {
        HistoricTaskInstance historicTaskInstance = historyService.createHistoricTaskInstanceQuery().taskId(taskId).singleResult();
        return checkStepStatus(historicTaskInstance, status, checkIn.getFlowStatus(), checkIn.getStatus());
    }

    /**
     * 是否查看当前审核用户的任务
     * @param taskId
     * @param status
     * @param retreat
     * @return
     */
    @Override
    public Integer isCurrentUserAndStep(String taskId, Integer status, Retreat retreat) {
        HistoricTaskInstance historicTaskInstance = historyService.createHistoricTaskInstanceQuery().taskId(taskId).singleResult();
        return checkStepStatus(historicTaskInstance, status, retreat.getFlowStatus(), retreat.getStatus());
    }

    /**
     * 是否查看当前审核用户的任务
     * @param taskId
     * @param status
     * @param leave
     * @return
     */
    @Override
    public Integer isCurrentUserAndStep(String taskId, Integer status, Leave leave) {
        HistoricTaskInstance historicTaskInstance = historyService.createHistoricTaskInstanceQuery().taskId(taskId).singleResult();
        return checkStepStatus(historicTaskInstance, status, leave.getFlowStatus(), leave.getStatus());
    }

    /**
     * 审批步骤状态判定公共逻辑（判空防御版）。
     * @param historicTaskInstance 历史任务实例（可能为 null）
     * @param status 前端传入的当前步骤状态
     * @param flowStatus 业务单流程状态
     * @param entityStatus 业务单状态
     * @return 1=当前步骤匹配 0=步骤不匹配 2=上一步匹配 3=任务不存在或不匹配
     */
    private Integer checkStepStatus(HistoricTaskInstance historicTaskInstance, Integer status,
                                     Integer flowStatus, Integer entityStatus) {
        if (historicTaskInstance == null) {
            return 3;
        }
        String formKey = historicTaskInstance.getFormKey();
        if (flowStatus.equals(status) && entityStatus.equals(CheckIn.Status.APPLICATION.getCode())) {
            if (formKey != null && formKey.equals(flowStatus.toString())) {
                return 1;
            }
            return 0;
        }
        if (formKey != null && formKey.equals((flowStatus - 1) + "")
                && entityStatus.equals(CheckIn.Status.APPLICATION.getCode())) {
            return 2;
        }
        return 3;
    }


    /**
     * 驳回任务
     * @param taskId
     * @param first  是否默认退回流程第一个节点，true 是,false默认是上一个节点
     */
    @Override
    public void rollBackTask(String taskId, boolean first) {
        anyJump(taskId, first);
    }

    /**
     * 撤回任务
     *
     * @param taskId
     * @param first  是否默认退回流程第一个节点，true 是,false默认是上一个节点，
     */
    @Override
    public void withdrawTask(String taskId, boolean first) {
        anyJump(taskId, first);
    }

    /**
     * 跳转任务
     *
     * @param taskId
     * @param first  是否默认跳转流程第一个节点，true 是,false默认是上一个节点，
     */
    @Override
    public void jumpTask(String taskId, boolean first) {
        anyJump(taskId, first);
    }

    /**
     * 跳转任意节点
     *
     * @param taskId 当前操作节点
     * @param first  是否默认第一 是否驳回
     */
    @Override
    public void anyJump(String taskId, boolean first) {
        HistoricTaskInstance historicTaskInstance = historyService.createHistoricTaskInstanceQuery().taskId(taskId).singleResult();
        // 修改点：历史任务不存在时直接抛业务异常，避免 NPE 且让调用方事务回滚
        if (historicTaskInstance == null) {
            throw new BaseException("流程任务不存在，taskId=" + taskId);
        }
        //实例定义id：checkIn:1:0f97a26d-5697-11ee-bf3f-5405db5be13e
        String processDefinitionId = historicTaskInstance.getProcessDefinitionId();
        //实例id：16ea626d-5755-11ee-849a-5405db5be13e
        String processInstanceId = historicTaskInstance.getProcessInstanceId();
        // 对上一个节点和发起节点的支持:Activity_0pnd103
        String activityId = null;
        //找到需要驳回的节点中，比如：现在是：养老顾问-入住配置，那么要找的就是上一个节点：副院长-审批
        HistoricActivityInstance targetActivity = getRejectTargetActivity(null, processInstanceId, first);
        if (targetActivity != null) {
            activityId = targetActivity.getActivityId();
        }
        if (StrUtil.isEmpty(activityId)) {
            return;
        }
        try {
            //获取流程中的bpmn文件
            BpmnModel bpmnModel = repositoryService.getBpmnModel(processDefinitionId);
            //流程实例
            Process process = bpmnModel.getMainProcess();
            // 解析调整的目标节点
            //找到目标节点  -->  副院长-审批
            FlowNode targetFlowNode = (FlowNode) process.getFlowElement(activityId);
            //找到当前节点的所有连线
            List<SequenceFlow> incomingFlows = targetFlowNode.getIncomingFlows();

            List<SequenceFlow> targetSequenceFlow = new ArrayList<>();
            //遍历所有连线
            for (SequenceFlow incomingFlow : incomingFlows) {
                //连线的入节点
                FlowNode source = (FlowNode) incomingFlow.getSourceFlowElement();
                List<SequenceFlow> sequenceFlows;
                if (source instanceof ParallelGateway) {// 如果是并行网关同级节点，则跳转到所有节点
                    sequenceFlows = source.getOutgoingFlows();
                } else {
                    sequenceFlows = source.getOutgoingFlows();// 否则直接跳转到对应节点，包括为执行过的节点
                }
                targetSequenceFlow.addAll(sequenceFlows);
            }
            //获取当前任务中的所有待执行的任务
            List<Task> list = taskService.createTaskQuery().processInstanceId(processInstanceId).list();
            // 修改点：流程已结束时活动任务为空，转向不会执行，但原实现仍执行后面的
            // 删除历史任务逻辑，导致审批历史被误删而流程未跳转。流程已结束时直接返回。
            if (CollUtil.isEmpty(list)) {
                log.warn("anyJump：流程已结束或无活动任务，跳过跳转。processInstanceId={}", processInstanceId);
                return;
            }
            for (Task t : list) {
                //把一个任务动态转向目标节点
                //参数1：目标节点   参数2：当前任务   参数3：当前任务id    参数4:目标节点所有连线   参数5：默认flase，找上一个节点
                trunToTarget(process, t, first ? taskId : list.get(0).getId(), targetSequenceFlow, first);
            }
            if (!first) { // 撤回 删除最后的节点
                historyService.deleteHistoricTaskInstance(taskId);
                hiActinstMapper.deleteHiActivityInstByTaskId(taskId);
            } else {
                // 撤回 删除第一个
                List<HistoricTaskInstance> list1 = historyService.createHistoricTaskInstanceQuery().processInstanceId(processInstanceId).finished().orderByTaskCreateTime().asc().list();
                if (CollUtil.isNotEmpty(list1)) {
                    HistoricTaskInstance firstTask = list1.get(0);
                    historyService.deleteHistoricTaskInstance(firstTask.getId());
                }
            }
        } catch (Exception e) {
            // 修改点：原来仅打印日志后正常返回，导致流程跳转失败却被上层当成成功、业务数据不回滚。
            // 现改为记录日志后抛出业务异常，交由调用方事务统一回滚。
            log.error("流程跳转失败, taskId={}, first={}", taskId, first, e);
            throw new BaseException("流程跳转失败：" + e.getMessage());
        }
    }

    /**
     * 把一个任务动态转向目标节点
     * @param process   目标节点
     * @param task  当前任务
     * @param taskId             当前任务id
     * @param targetSequenceFlow  目标节点所有连线
     * @param first  默认flase，找上一个节点
     */
    private void trunToTarget(Process process, TaskInfo task, String
            taskId, List<SequenceFlow> targetSequenceFlow, boolean first) {

        //当前节点:入住选配-处理
        FlowNode curFlowNode = (FlowNode) process.getFlowElement(task.getTaskDefinitionKey());
        if (curFlowNode == null) {
            //遍历节点中的所有子模块
            for (FlowElement flowElement : process.getFlowElements()) {
                if (flowElement instanceof SubProcess) {
                    SubProcess subProcess = (SubProcess) flowElement;
                    FlowElement fe = subProcess.getFlowElement(task.getTaskDefinitionKey());
                    if (fe != null) {
                        curFlowNode = (FlowNode) fe;
                        break;
                    }
                }
            }
        }
        // 修改点：子流程中也找不到当前节点时直接抛异常，避免 curFlowNode 空指针
        if (curFlowNode == null) {
            throw new BaseException("流程定义中未找到当前节点：" + task.getTaskDefinitionKey());
        }
        //备份原始连线
        List<SequenceFlow> tempOutgoingSequenceFlows = new ArrayList<>(curFlowNode.getOutgoingFlows());
        //最新任务id与要删除的id一致
        // 修改点：BpmnModel 为 Activiti 进程级缓存的共享对象，此处会临时改写节点连线。
        // 必须保证任何异常路径下都能恢复原始连线，否则会污染缓存影响后续所有流程实例。
        try {
            if (taskId.equals(task.getId())) {
                //当前节点设置流出的连线
                curFlowNode.setOutgoingFlows(targetSequenceFlow);
                //完成当前任务
                taskService.complete(task.getId());
                if (!first) {
                    //删除任务实例
                    historyService.deleteHistoricTaskInstance(task.getId());
                    //删除历史任务
                    hiActinstMapper.deleteHiActivityInstByTaskId(task.getId());
                }
            }
        } finally {
            //恢复之前的连线
            curFlowNode.setOutgoingFlows(tempOutgoingSequenceFlows);
        }
    }

    /**
     * 获取历史撤回或回退目标节点,支持上一节点，第一个节点
     *
     * @param taskId            要回退的taskId
     * @param processInstanceId
     * @return
     */
    private HistoricActivityInstance getRejectTargetActivity(String taskId, String processInstanceId, boolean first) {

        HistoricActivityInstance targetActivity = null;
        HistoricActivityInstanceQuery query = historyService.createHistoricActivityInstanceQuery().processInstanceId(processInstanceId).activityType("userTask");

        // 取得所有历史任务按时间降序排序
        List<HistoricActivityInstance> historicActivityInstances = null;
        if (first) {// 退到第一个节点
            historicActivityInstances = query.orderByHistoricActivityInstanceStartTime().asc().list();
            return historicActivityInstances.get(0);
        } else { // 找到最近一个节点
            historicActivityInstances = query.orderByHistoricActivityInstanceStartTime().desc().list();
        }

        if (CollectionUtils.isEmpty(historicActivityInstances) || historicActivityInstances.size() < 2) {
            return null;
        }
        if (!StringUtils.isBlank(taskId)) {
            return targetActivity;
        }
        // 不传活动id的情况直接找第一个任务
        // 最后一条是当前正在进行的任务 需要找到最近的但是名称和当前任务不一样的任务去撤回
        HistoricActivityInstance current = historicActivityInstances.get(0);
        for (HistoricActivityInstance historicActivityInstance : historicActivityInstances) {
            if (!current.getActivityId().equals(historicActivityInstance.getActivityId())) {
                if (historicActivityInstance.getActivityType().equals("userTask")) {
                    targetActivity = historicActivityInstance;
                    break;
                }
            }
        }
        return targetActivity;
    }
}