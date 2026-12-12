package com.itxinfei.eldercare.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.json.JSONUtil;
import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.base.ResponseResult;
import com.itxinfei.eldercare.constant.AccraditationRecordConstant;
import com.itxinfei.eldercare.constant.PendingTasksConstant;
import com.itxinfei.eldercare.constant.RetreatConstant;
import com.itxinfei.eldercare.dto.CheckInDto;
import com.itxinfei.eldercare.dto.CheckInOtherDto;
import com.itxinfei.eldercare.dto.ElderDto;
import com.itxinfei.eldercare.entity.*;
import com.itxinfei.eldercare.exception.BaseException;
import com.itxinfei.eldercare.mapper.*;
import com.itxinfei.eldercare.service.*;
import com.itxinfei.eldercare.utils.CodeUtil;
import com.itxinfei.eldercare.utils.ObjectUtil;
import com.itxinfei.eldercare.utils.RecoreVoBuilder;
import com.itxinfei.eldercare.utils.UserThreadLocal;
import com.itxinfei.eldercare.vo.*;
import com.itxinfei.eldercare.vo.retreat.ElderVo;
import com.itxinfei.eldercare.vo.retreat.TasVo;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
public class CheckInServiceImpl implements CheckInService {

    @Autowired
    private CheckInMapper checkInMapper;

    @Autowired
    private ElderService elderService;

    @Autowired
    private DeptMapper deptMapper;

    private static final String CHECK_IN_CODE_PREFIX = "RZ";

    @Autowired
    private RedisTemplate<String, String> redisTemplate;

    @Autowired
    private AccraditationRecordMapper accraditationRecordMapper;

    @Autowired
    private OpsRuleConfigService opsRuleConfigService;

    @Autowired
    private AccraditationRecordService accraditationRecordService;

    @Autowired
    private ActFlowCommService actFlowCommService;

    @Autowired
    private CheckInConfigService checkInConfigService;

    @Autowired
    private ContractMapper contractMapper;

    @Autowired
    private NursingLevelService nursingLevelService;

    // 修改点：入住审批/状态流转域（submitCheckIn/auditReject/revocation/disapprove/cancel/review
    // 及 CAS 推进、自动定级联动辅助逻辑）已拆分至 CheckInApprovalService，
    // CheckInService 接口签名与调用方保持不变，此处委托实现，降低本类体积。
    @Autowired
    private CheckInApprovalService checkInApprovalService;

    @Transactional
    @Override
    public ResponseResult<CheckInVo> createCheckIn(CheckInDto checkInDto) {
        //1.验证状态
        ElderVo elderVo = elderService.selectByIdCardAndName(checkInDto.getElderDto().getIdCardNo(), checkInDto.getElderDto().getName());
        if (elderVo != null && checkInDto.getId() == null && !elderVo.getStatus().equals(5)) {
            return ResponseResult.error(checkInDto.getElderDto().getName() + "已经发起了申请入住");
        }
        //获取当前登录人
        String subject = UserThreadLocal.getSubject();
        User user = JSON.parseObject(subject, User.class);

        CheckIn checkIn = BeanUtil.toBean(checkInDto, CheckIn.class);
        JSONObject jsonObject = JSON.parseObject(checkIn.getOtherApplyInfo(), JSONObject.class);
        ElderDto elderDto = checkIn.getElderDto();

        CheckInOtherDto checkInOtherDto = BeanUtil.toBean(checkInDto, CheckInOtherDto.class);
        // 修改点：otherApplyInfo 中 age/sex 可能为 null，getInteger 返回 null 时直接 toString 会 NPE；
        // 此处做防空处理，缺省为 0，避免入住申请因 JSON 字段缺失而崩溃
        Integer age = jsonObject.getInteger("age");
        Integer sex = jsonObject.getInteger("sex");
        elderDto.setAge(age == null ? "0" : age.toString());
        elderDto.setSex(sex == null ? "0" : sex.toString());
        jsonObject.put("checkInOtherDto", JSONUtil.toJsonStr(checkInOtherDto));
        jsonObject.put("elderDto", JSONUtil.toJsonStr(checkIn.getElderDto()));

        // 插入新的
        elderDto.setImage(checkInDto.getUrl1());
        //设置流程状态
        checkIn.setFlowStatus(CheckIn.FlowStatus.REVIEW.getCode());
        checkIn.setStatus(CheckIn.Status.APPLICATION.getCode());
        checkIn.setApplicat(user.getRealName());
        checkIn.setApplicatId(user.getId());
        //设置修改时间-->方便前端判断数据新旧
        checkIn.setUpdateTime(LocalDateTime.now());

        //判断id是否为空
        //id为空，则新增老人和入住信息
        //id不为空，修改老人和修改入住信息
        if (checkIn.getId() != null) {
            CheckIn checkIn1 = checkInMapper.selectByPrimaryKey(checkIn.getId());
            if (!user.getId().equals(checkIn1.getApplicatId())) {
                return ResponseResult.error("不是申请人，不能提交数据");
            }
            JSONObject jsonObjectOld = JSON.parseObject(checkIn1.getOtherApplyInfo(), JSONObject.class);
            String elderDtostrOld = jsonObjectOld.getString("elderDto");
            ElderDto elderDtoOld = JSON.parseObject(elderDtostrOld, ElderDto.class);
            Boolean flag = !elderDtoOld.getName().equals(elderDto.getName());
            elderDto.setId(checkIn1.getElderId());
            Elder elder = elderService.updateByPrimaryKeySelective(elderDto, flag);
            //入住标题
            String title = elder.getName() + "的入住申请";
            checkIn.setTitle(title);
            String elderDtostr = jsonObject.getString("elderDto");
            ElderDto elderDto1 = JSON.parseObject(elderDtostr, ElderDto.class);
            elderDto1.setName(elder.getName());
            jsonObject.put("elderDto", JSONUtil.toJsonStr(elderDto1));
            jsonObject.put("name", elder.getName());
            checkIn.setOtherApplyInfo(JSONUtil.toJsonStr(jsonObject));
            checkInMapper.updateByPrimaryKeySelective(checkIn);
        } else {
            //保存老人信息
            Elder elder = elderService.insert(elderDto);
            String elderDtostr = jsonObject.getString("elderDto");
            ElderDto elderDto1 = JSON.parseObject(elderDtostr, ElderDto.class);
            elderDto1.setName(elder.getName());
            jsonObject.put("elderDto", JSONUtil.toJsonStr(elderDto1));
            checkIn.setOtherApplyInfo(JSONUtil.toJsonStr(jsonObject));
            checkIn.setElderId(elder.getId());
            //入住标题
            String title = elder.getName() + "的入住申请";
            checkIn.setTitle(title);
            //设置流程状态
            checkIn.setFlowStatus(CheckIn.FlowStatus.REVIEW.getCode());
            checkIn.setStatus(CheckIn.Status.APPLICATION.getCode());
            checkIn.setApplicat(user.getRealName());
            checkIn.setApplicatId(user.getId());

            //申请人部门编号
            String deptNo = user.getDeptNo();
            String code = CodeUtil.generateCode(CHECK_IN_CODE_PREFIX, redisTemplate, 5);
            checkIn.setCheckInCode(code);
            checkIn.setDeptNo(deptNo);
            checkIn.setCounselor(user.getRealName());
            checkIn.setCreateTime(LocalDateTime.now());
            checkInMapper.insert(checkIn);
        }

        //如果是修改的话，则直接完成流程即可
        if (ObjectUtil.isNotEmpty(checkInDto.getTaskId())) {
            actFlowCommService.completeProcess(checkIn.getTitle(), checkInDto.getTaskId(), user.getId().toString(), 1, checkIn.getStatus());
        } else {
            //准备流程变量
            Map<String, Object> variables = setVariables(checkIn.getId());
            //启动流程实例
            actFlowCommService.start(checkIn.getId(), "checkIn", user, variables, true);
        }

        //保存审核记录
        Long nextAssignee = actFlowCommService.getNextAssignee("checkIn", "checkIn:" + checkIn.getId());
        RecoreVo recoreVo = getRecoreVo(
                checkIn,
                user,
                AccraditationRecordConstant.AUDIT_STATUS_PASS,
                "同意", "发起申请-申请入住",
                "护理组组长处理-入住评估",
                nextAssignee, AccraditationRecordConstant.RECORD_HANDLE_TYPE_PROCESSED);
        accraditationRecordService.insert(recoreVo);

        return ResponseResult.success(BeanUtil.toBean(checkIn, CheckInVo.class));
    }

    /**
     * 获取操作记录数据
     *
     * @param checkIn      入住对象
     * @param user         当前登录用户
     * @param status       审核状态
     * @param option       操作意见
     * @param step         当前步骤
     * @param nextStep     下一步说明
     * @param nextAssignee 下一个审核人
     * @return
     */
    private RecoreVo getRecoreVo(CheckIn checkIn, User user, Integer status, String option, String step, String nextStep, Long nextAssignee, Integer handleType) {
        return RecoreVoBuilder.buildRecoreVo(checkIn.getId(), AccraditationRecordConstant.RECORD_TYPE_CHECK_IN,
                checkIn.getFlowStatus(), user, status, option, step, nextStep, nextAssignee, handleType);
    }

    /**
     * 查询入住信息
     *
     * @param code 入住编码
     */
    @Override
    public ResponseResult<TasVo> getCheckIn(String code, String assigneeId, Integer flowStatus, String taskId) {

        //查询入住信息
        if (ObjectUtil.isNull(code)) {
            throw new BaseException("入住编码为空");
        }
        CheckIn checkIn = checkInMapper.selectByCheckInCode(code);

        //方便前端展示，封装数据
        CheckInVo checkInVo = BeanUtil.toBean(checkIn, CheckInVo.class);
        JSONObject jsonObject = JSON.parseObject(checkInVo.getOtherApplyInfo(), JSONObject.class);
        if (ObjectUtil.isNotEmpty(jsonObject)) {
            String s = jsonObject.getString("checkInOtherDto");
            CheckInOtherDto checkInOtherDto = JSON.parseObject(s, CheckInOtherDto.class);
            BeanUtil.copyProperties(checkInOtherDto, checkInVo);
            jsonObject.remove("checkInOtherDto");
            checkInVo.setOtherApplyInfo(JSONUtil.toJsonStr(jsonObject));
            String elderDto = jsonObject.getString("elderDto");
            ElderDto elderDto1 = JSON.parseObject(elderDto, ElderDto.class);
            checkInVo.setElderDto(elderDto1);
        }
        //查询入住评估内容
        JSONObject review = JSON.parseObject(checkInVo.getReviewInfo(), JSONObject.class);
        if (ObjectUtil.isNotEmpty(review)) {
            String r1 = review.getString("r1");
            String r2 = review.getString("r2");
            checkInVo.setReviewInfo1(r1);
            checkInVo.setReviewInfo2(r2);
            review.remove("r1");
            review.remove("r2");
            checkInVo.setReviewInfo(JSONUtil.toJsonStr(review));
        } else {
            checkInVo.setReviewInfo(null);
        }

        //查询入住配置
        CheckInConfig currentConfigByElderId = checkInConfigService.findCurrentConfigByElderId(checkIn.getElderId());
        CheckInConfigVo checkInConfigVo = BeanUtil.toBean(currentConfigByElderId, CheckInConfigVo.class);
        if (ObjectUtil.isNotEmpty(checkInConfigVo)) {
            NursingLevelVo byId = nursingLevelService.getById(checkInConfigVo.getNursingLevelId());
            checkInVo.setNursingLevelVo(byId);
            if (ObjectUtil.isNotEmpty(checkInConfigVo.getRemark())) {
                checkInConfigVo.setFloorId(Long.parseLong(checkInConfigVo.getRemark().split(":")[0]));
                checkInConfigVo.setRoomId(Long.parseLong(checkInConfigVo.getRemark().split(":")[1]));
                checkInConfigVo.setBedId(Long.parseLong(checkInConfigVo.getRemark().split(":")[2]));
                checkInConfigVo.setFloorName(checkInConfigVo.getRemark().split(":")[3]);
                checkInConfigVo.setCode(checkInConfigVo.getRemark().split(":")[4]);
            }
        }
        checkInVo.setCheckInConfigVo(checkInConfigVo);

        //合同信息
        Contract contract = contractMapper.selectByElderId(checkIn.getElderId());
        ContractVo contractVo = BeanUtil.toBean(contract, ContractVo.class);
        checkInVo.setContractVo(contractVo);

        if (flowStatus < 0) {
            flowStatus = checkIn.getFlowStatus();
        }

        Integer isShow = 1;

        if (ObjectUtil.isNotEmpty(taskId)) {
            //查询当前流程在第几步
            isShow = actFlowCommService.isCurrentUserAndStep(taskId, flowStatus, checkIn);
        }

        TasVo tasVo = new TasVo();

        //只有在院长审批之后，养老顾问设置入住配置之前才会有撤回按钮
        tasVo.setIsRevocation(isShow == 2 && flowStatus.equals(checkIn.getFlowStatus() - 1) && checkIn.getStatus().equals(CheckIn.Status.APPLICATION.getCode()));

        //如果当前是院长审批，如果是养老顾问设置入住配置，显示表单数据
        if (isShow.equals(2) || isShow.equals(3)) {
            isShow = 1;
        }

        // 默认显示入住申请基本信息数据
        checkInVo.setIsShow(isShow);
        tasVo.setCheckIn(checkInVo);
        tasVo.setIsShow(isShow);
        //流程类型：入住
        tasVo.setType(3);

        //审批记录数据
        List<AccraditationRecord> accraditationRecordList = accraditationRecordMapper.getAccraditationRecordByBuisId(checkIn.getId(), PendingTasksConstant.TASK_TYPE_CHECK_IN);
        tasVo.setAccraditationRecords(accraditationRecordList);

        //查询下一个审核人
        AccraditationRecord accraditationRecord = accraditationRecordMapper.getLastByBuisId(checkIn.getId(), PendingTasksConstant.TASK_TYPE_CHECK_IN);
        if (ObjectUtil.isNotEmpty(accraditationRecord)) {
            tasVo.setNextApprover(accraditationRecord.getNextApproverRole());
        }
        return ResponseResult.success(tasVo);
    }

    /**
     * 同意入住申请（委托 CheckInApprovalService）
     *
     * @param id 入住单ID
     */
    @Transactional
    @Override
    public ResponseResult<CheckInVo> submitCheckIn(Long id, String info, String taskId) {
        return checkInApprovalService.submitCheckIn(id, info, taskId);
    }

    /**
     * 审核拒绝（委托 CheckInApprovalService）
     *
     * @param id 入住单code
     */
    @Transactional
    @Override
    public ResponseResult<CheckInVo> auditReject(Long id, String reject, String taskId) {
        return checkInApprovalService.auditReject(id, reject, taskId);
    }

    /**
     * 撤回（委托 CheckInApprovalService）
     */
    @Transactional
    @Override
    public ResponseResult<CheckInVo> revocation(Long id, Integer flowStatus, String taskId) {
        return checkInApprovalService.revocation(id, flowStatus, taskId);
    }

    /**
     * 驳回（委托 CheckInApprovalService）
     */
    @Transactional
    @Override
    public ResponseResult<CheckInVo> disapprove(Long id, String message, String taskId) {
        return checkInApprovalService.disapprove(id, message, taskId);
    }

    @Override
    public ResponseResult<PageResponse<CheckInVo>> selectByPage(String checkInCode, String name, String idCardNo, LocalDateTime start, LocalDateTime end, Integer pageNum, Integer pageSize, String deptNo, Long userId) {
        // 数据范围：运营配置中心可改（checkin.data.scope），未配置 / 停用时默认 SELF_OR_DEPT（14.5.112 F12）
        // 必须在 startPage 之前读取：配置走 OpsRuleConfigMapper.selectByCode（SQL 末尾带 LIMIT 1），
        // 若置于分页上下文中会被 PageHelper 追加 LIMIT ?，导致 SQL 语法错误（List 接口整体 500）。
        String scope = opsRuleConfigService.getString("checkin.data.scope", "scope", "SELF_OR_DEPT");
        PageHelper.startPage(pageNum, pageSize);
        Page<CheckIn> lists = checkInMapper.selectByPage(checkInCode, name, idCardNo, start, end, userId, deptNo, scope);
        return ResponseResult.success(PageResponse.of(lists, CheckInVo.class));
    }

    /**
     * 撤销（委托 CheckInApprovalService）
     *
     * @param id 入住编码
     */
    @Transactional
    @Override
    public ResponseResult<CheckInVo> cancel(Long id, String taskId) {
        return checkInApprovalService.cancel(id, taskId);
    }

    /**
     * 入住评估（委托 CheckInApprovalService）
     */
    @Transactional
    @Override
    public ResponseResult<CheckInVo> review(CheckInDto checkInDto) {
        return checkInApprovalService.review(checkInDto);
    }

    @Override
    public Map<String, Object> setVariables(Long id) {
        //设置流程变量
        Map<String, Object> variables = new HashMap<>();

        // 养老顾问
        CheckIn checkIn = checkInMapper.selectByPrimaryKey(id);
        // 修改点：入住单不存在时直接抛业务异常，避免后续全链路 NPE
        if (ObjectUtil.isEmpty(checkIn)) {
            throw new BaseException("入住申请不存在，id=" + id);
        }
        Long applicatId = checkIn.getApplicatId();
        variables.put("assignee0", applicatId);

        variables.put("assignee0Name", checkIn.getApplicat());
        variables.put("processTitle", checkIn.getTitle());

        // 护理部部门编号
        variables.put("assignee1", leaderIdOrNull(RetreatConstant.NURSING_DEPT_CODE));

        // 副院长
        // 修改点：部门未配置人员时原 get(0) 会抛 IndexOutOfBoundsException，改为安全取值
        List<Long> userIdList = userMapper.selectByDeptNo(RetreatConstant.DEAN_OFFICE_DEPT_CODE);
        variables.put("assignee2", firstOrNull(userIdList, RetreatConstant.DEAN_OFFICE_DEPT_CODE));

        // 养老顾问
        variables.put("assignee3", applicatId);

        // 法务员工
        //设置下一个审核人
        //找到法务部门编号--->通过编号查询法务中所有的员工（非leader）---->获取最后一个人，找到这个人的id
        List<Long> legatUser = userMapper.selectByDeptNo(RetreatConstant.LEGAL_DEPT_CODE);
        variables.put("assignee4", lastOrNull(legatUser, RetreatConstant.LEGAL_DEPT_CODE));

        // 流程类型入住
        variables.put("processType", 3);

        // 流程类型入住
        variables.put("processCode", checkIn.getCheckInCode());

        // 流程类型入住
        variables.put("processStatus", 1);
        return variables;
    }

    @Autowired
    private UserMapper userMapper;

    /**
     * 安全获取部门人员列表中的第一个用户ID
     *
     * @param ids     部门人员ID列表
     * @param deptNo  部门编号，仅用于日志定位
     * @return 第一个ID，列表为空时返回 null
     */
    private Long firstOrNull(List<Long> ids, String deptNo) {
        if (ObjectUtil.isEmpty(ids)) {
            log.warn("部门未配置审批人员, deptNo={}, assignee 将为空", deptNo);
            return null;
        }
        return ids.get(0);
    }

    /**
     * 安全获取部门人员列表中的最后一个用户ID
     *
     * @param ids     部门人员ID列表
     * @param deptNo  部门编号，仅用于日志定位
     * @return 最后一个ID，列表为空时返回 null
     */
    private Long lastOrNull(List<Long> ids, String deptNo) {
        if (ObjectUtil.isEmpty(ids)) {
            log.warn("部门未配置审批人员, deptNo={}, assignee 将为空", deptNo);
            return null;
        }
        return ids.get(ids.size() - 1);
    }

    /**
     * 安全获取部门领导ID
     *
     * @param deptNo 部门编号
     * @return 部门领导ID，部门不存在时返回 null
     */
    private Long leaderIdOrNull(String deptNo) {
        Dept dept = deptMapper.selectByDeptNo(deptNo);
        if (ObjectUtil.isEmpty(dept)) {
            log.warn("部门不存在, deptNo={}, assignee 将为空", deptNo);
            return null;
        }
        return dept.getLeaderId();
    }
}
