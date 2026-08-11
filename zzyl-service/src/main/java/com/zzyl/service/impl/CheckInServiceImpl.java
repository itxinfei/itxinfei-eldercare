package com.zzyl.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.util.EnumUtil;
import cn.hutool.json.JSONUtil;
import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import com.zzyl.base.PageResponse;
import com.zzyl.base.ResponseResult;
import com.zzyl.constant.AccraditationRecordConstant;
import com.zzyl.constant.PendingTasksConstant;
import com.zzyl.constant.RetreatConstant;
import com.zzyl.dto.CheckInDto;
import com.zzyl.dto.CheckInOtherDto;
import com.zzyl.dto.ElderDto;
import com.zzyl.entity.*;
import com.zzyl.enums.CareGrade;
import com.zzyl.exception.BaseException;
import com.zzyl.mapper.*;
import com.zzyl.service.*;
import com.zzyl.utils.CodeUtil;
import com.zzyl.utils.ObjectUtil;
import com.zzyl.utils.RecoreVoBuilder;
import com.zzyl.utils.UserThreadLocal;
import com.zzyl.vo.*;
import com.zzyl.vo.retreat.ElderVo;
import com.zzyl.vo.retreat.TasVo;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.Resource;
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
    private AccraditationRecordService accraditationRecordService;

    @Autowired
    private ActFlowCommService actFlowCommService;

    @Autowired
    private CheckInConfigService checkInConfigService;

    @Autowired
    private ContractMapper contractMapper;

    @Autowired
    private NursingLevelService nursingLevelService;

    @Autowired
    private BedMapper bedMapper;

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
     * @param *    @param status
     * @param code
     * @return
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

        //如果flowStatus是第3步：养老顾问-入住配置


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
     * 同意入住申请
     *
     * @param id
     * @return
     */
    @Transactional
    @Override
    public ResponseResult<CheckInVo> submitCheckIn(Long id, String info, String taskId) {
        // 流程状态 操作记录
        CheckIn checkIn = checkInMapper.selectByPrimaryKey(id);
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

    /**
     * 审核拒绝
     *
     * @param id     入住单code
     * @param reject 拒绝原因
     * @return
     */
    @Transactional
    @Override
    public ResponseResult<CheckInVo> auditReject(Long id, String reject, String taskId) {
        // 流程状态 操作记录
        CheckIn checkIn = checkInMapper.selectByPrimaryKey(id);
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

    /**
     * 关闭入住申请：释放床位并删除老人档案
     *
     * @param checkIn 入住申请
     */
    private void close(CheckIn checkIn) {
        // 修改点：必须先按老人ID查出入住配置并释放床位，再删除老人数据。
        // 原顺序先删老人，若删除级联清理了入住配置则床位永远无法释放（床位泄漏）。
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
     * 撤回
     *
     * @param id
     * @param flowStatus
     * @return
     */
    @Transactional
    @Override
    public ResponseResult<CheckInVo> revocation(Long id, Integer flowStatus, String taskId) {
        // 流程状态 操作记录
        CheckIn checkIn = checkInMapper.selectByPrimaryKey(id);
        // 修改点：撤回前守卫——① 已完成（FINISHED）入住单禁止撤回，避免已签约/已入住状态被回退；
        // ② 已是最初状态（APPLY=0）时 flowStatus-1 会越界为 -1 污染状态码，直接拦截。
        if (CheckIn.Status.FINISHED.getCode().equals(checkIn.getStatus())) {
            throw new BaseException("已完成入住流程，不可撤回");
        }
        if (CheckIn.FlowStatus.APPLY.getCode().equals(checkIn.getFlowStatus())) {
            throw new BaseException("已是入住申请状态，不可撤回");
        }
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
        String name = EnumUtil.getBy(CheckIn.FlowStatus::getCode, checkIn.getFlowStatus()).getName();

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

    /**
     * 驳回
     *
     * @param id
     * @return
     */
    @Transactional
    @Override
    public ResponseResult<CheckInVo> disapprove(Long id, String message, String taskId) {
        // 流程状态 操作记录
        CheckIn checkIn = checkInMapper.selectByPrimaryKey(id);
        // 修改点：驳回前终态校验——已完成（FINISHED）入住单禁止驳回回退；
        // 已进入签约办理（SIGN=4，法务节点）后状态已接近落定，同样禁止驳回回退到申请态。
        if (CheckIn.Status.FINISHED.getCode().equals(checkIn.getStatus())) {
            throw new BaseException("已完成入住流程，不可驳回");
        }
        if (CheckIn.FlowStatus.SIGN.getCode().equals(checkIn.getFlowStatus())) {
            throw new BaseException("已进入签约办理，不可驳回");
        }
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
    public ResponseResult<PageResponse<CheckInVo>> selectByPage(String checkInCode, String name, String idCardNo, LocalDateTime start, LocalDateTime end, Integer pageNum, Integer pageSize, String deptNo, Long userId) {
        PageHelper.startPage(pageNum, pageSize);
        Page<List<CheckIn>> lists = checkInMapper.selectByPage(checkInCode, name, idCardNo, start, end, userId, deptNo);
        return ResponseResult.success(PageResponse.of(lists, CheckInVo.class));
    }

    /**
     * 撤销
     *
     * @param id 入住编码
     * @return
     */
    @Transactional
    @Override
    public ResponseResult<CheckInVo> cancel(Long id, String taskId) {
        // 流程状态 操作记录
        CheckIn checkIn = checkInMapper.selectByPrimaryKey(id);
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

    @Autowired
    private UserMapper userMapper;

    @Transactional
    @Override
    public ResponseResult<CheckInVo> review(CheckInDto checkInDto) {
        CheckIn checkIn = checkInMapper.selectByPrimaryKey(checkInDto.getId());
        JSONObject jsonObject = JSON.parseObject(checkInDto.getReviewInfo(), JSONObject.class);
        jsonObject.put("r1", checkInDto.getReviewInfo1());
        jsonObject.put("r2", checkInDto.getReviewInfo2());
        checkIn.setReviewInfo(JSONUtil.toJsonStr(jsonObject));
        // 修改点：CAS 抢占推进（入住评估 REVIEW → 入住审核 APPROVAL），阻断并发/重复提交导致的状态回退
        casFlowStatusOrThrow(checkIn, CheckIn.FlowStatus.APPROVAL.getCode());
        //设置流程状态
        checkIn.setFlowStatus(CheckIn.FlowStatus.APPROVAL.getCode());
        checkInMapper.updateByPrimaryKeySelective(checkIn);

        if (ObjectUtil.isNotEmpty(checkInDto.getSave()) && checkInDto.getSave().equals(1)) {
            return ResponseResult.success(BeanUtil.toBean(checkIn, CheckInVo.class));
        }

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
        // 解析评估报告 reviewInfo2.lastGrade（最终等级名），匹配护理等级并写入老人入住配置，
        // 使养老顾问在入住配置步骤直接带出护理等级，进而自动关联对应护理计划。
        applyAssessmentGrade(checkIn);

        return ResponseResult.success(BeanUtil.toBean(checkIn, CheckInVo.class));
    }

    /**
     * 评估结论自动定级联动。
     * <p>
     * 解析评估报告中的最终护理等级名称（lastGrade），匹配 nursing_level 种子数据，
     * 通过 {@link CheckInConfigService#applyNursingLevel} 写入/预建老人入住配置的护理等级。
     * </p>
     *
     * @param checkIn 入住申请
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
            // 修改点：若评估报告含评估总分(assessmentTotal)，用 CareGrade.ofTotal 反算等级做交叉校验，
            // 防止前端传错的等级名导致定级偏差；以总分反算结果为准更可信。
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
                // 修改点：等级已匹配但缺少关联护理计划，属配置断点，告警提示业务先完善 NursingLevel.planId，
                // 避免"定级成功却无护理计划"的静默断点。仍写入护理等级，保证入住配置可见。
                log.warn("评估自动定级告警：护理等级[{}]未配置关联护理计划(planId为空)，将导致后续无法生成护理任务, checkInId={}",
                        lastGrade, checkIn.getId());
            }
            checkInConfigService.applyNursingLevel(checkIn.getElderId(), nursingLevel.getId());
        } catch (Exception e) {
            // 定级联动失败不应阻断主流程（评估已审批通过），仅记录日志人工跟进
            log.error("评估自动定级联动异常, checkInId={}, elderId={}", checkIn.getId(), checkIn.getElderId(), e);
        }
    }

    /**
     * 从入住申请取出评估报告（reviewInfo2）字符串。
     *
     * @param checkIn 入住申请
     * @return reviewInfo2 字符串，不存在时返回 null
     */
    private String checkInDtoReviewInfo2(CheckIn checkIn) {
        String reviewInfo = checkIn.getReviewInfo();
        if (reviewInfo == null || reviewInfo.trim().isEmpty()) {
            return null;
        }
        JSONObject jsonObject = JSON.parseObject(reviewInfo, JSONObject.class);
        return jsonObject.getString("r2");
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

    /**
     * 修改点：CAS 状态推进守卫——仅当 flow_status 仍为期望值时更新为目标值，
     * 影响行数为 0 说明并发/重复操作已变更状态，阻断状态回退（参照 Retreat 模式）。
     *
     * @param checkIn      入住单（其 flowStatus 为期望的当前状态）
     * @param targetStatus 目标状态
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
