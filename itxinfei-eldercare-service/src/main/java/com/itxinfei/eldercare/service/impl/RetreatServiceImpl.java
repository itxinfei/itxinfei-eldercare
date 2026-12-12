package com.itxinfei.eldercare.service.impl;

import cn.hutool.core.date.LocalDateTimeUtil;
import cn.hutool.json.JSONUtil;
import com.alibaba.fastjson.JSON;
import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.base.ResponseResult;
import com.itxinfei.eldercare.base.DataScope;
import com.itxinfei.eldercare.constant.AccraditationRecordConstant;
import com.itxinfei.eldercare.constant.PendingTasksConstant;
import com.itxinfei.eldercare.constant.RetreatConstant;
import com.itxinfei.eldercare.dto.BillDto;
import com.itxinfei.eldercare.dto.RetreatDto;
import com.itxinfei.eldercare.dto.RetreatReqDto;
import com.itxinfei.eldercare.entity.*;
import com.itxinfei.eldercare.exception.BaseException;
import com.itxinfei.eldercare.mapper.*;
import com.itxinfei.eldercare.service.*;
import com.itxinfei.eldercare.utils.CodeUtil;
import com.itxinfei.eldercare.utils.ObjectUtil;
import com.itxinfei.eldercare.utils.RecoreVoBuilder;
import com.itxinfei.eldercare.utils.StringUtils;
import com.itxinfei.eldercare.utils.UserThreadLocal;
import com.itxinfei.eldercare.vo.RecoreVo;
import com.itxinfei.eldercare.vo.UserVo;
import com.itxinfei.eldercare.vo.retreat.RetreatBillVo;
import com.itxinfei.eldercare.vo.retreat.TasVo;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * @author itxinfei-eldercare
 */
@Service
public class RetreatServiceImpl implements RetreatService {

    /**
     * 日志对象（显式声明，避免依赖 Lombok 注解处理器，保证各环境一致可用）
     */
    private static final Logger log = LoggerFactory.getLogger(RetreatServiceImpl.class);

    private static final String RETREAT_CODE_PREFIX = "TZ";

    @Autowired
    private RetreatMapper retreatMapper;

    @Autowired
    private RedisTemplate<String, String> redisTemplate;

    @Autowired
    private AccraditationRecordMapper accraditationRecordMapper;

    @Autowired
    private BillMapper billMapper;

    @Autowired
    private ActFlowCommService actFlowCommService;

    @Autowired
    private AccraditationRecordService accraditationRecordService;

    @Autowired
    private DeptMapper deptMapper;

    @Autowired
    private BillService billService;

    @Autowired
    private UserMapper userMapper;

    @Autowired
    private RetreatBillMapper retreatBillMapper;

    @Autowired
    private ElderMapper elderMapper;

    @Autowired
    private CheckInConfigService checkInConfigService;

    @Autowired
    private ContractMapper contractMapper;

    // 修改点：退住审批/状态流转域（submitRetreat/auditReject/revocation/disapprove/cancel 及 CAS 推进辅助逻辑）
    // 已拆分至 RetreatApprovalService，RetreatService 接口签名与调用方保持不变，此处委托实现，降低本类体积。
    @Autowired
    private RetreatApprovalService retreatApprovalService;

    /**
     * 退住申请
     * @param retreat
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public ResponseResult createRetreat(Retreat retreat) {

        //1.验证状态
        Long elderId = retreat.getElderId();
        Retreat dbRetreat = retreatMapper.selectByElderId(elderId);
        if (dbRetreat != null && retreat.getFlowStatus() == null) {
            return ResponseResult.error(dbRetreat.getName() + "已经发起了申请退住");
        }

        if (ObjectUtil.isNotEmpty(retreat.getTaskId())) {
            // 修改
            Retreat oldRetreat = retreatMapper.selectByCode(retreat.getRetreatCode());
            // 修改点：历史退住单可能查不到，加空值判断避免 NPE
            if (ObjectUtil.isNotEmpty(oldRetreat) && !oldRetreat.getElderId().equals(retreat.getElderId())) {
                Elder elder = new Elder();
                elder.setId(retreat.getElderId());
                elder.setStatus(1);
                elderMapper.updateByPrimaryKeySelective(elder);
            }
        }

        //是否在入住期限内
        CheckInConfig currentConfigByElderId = checkInConfigService.findCurrentConfigByElderId(retreat.getElderId());
        // 修改点：入住配置缺失时返回明确业务提示，而不是抛 NPE
        if (ObjectUtil.isEmpty(currentConfigByElderId)) {
            return ResponseResult.error("未找到该老人的入住配置，无法发起退住");
        }
        if (currentConfigByElderId.getCostStartTime().isAfter(retreat.getCheckOutTime()) || currentConfigByElderId.getCostEndTime().isBefore(retreat.getCheckOutTime())) {
            return ResponseResult.error("请在费用期限内发起退住申请");
        }

        Bill bill = billMapper.selectFirstByElder(elderId);
        // 修改点：首月账单缺失时返回业务提示，避免 getBillMonth() NPE
        if (ObjectUtil.isEmpty(bill) || StringUtils.isEmpty(bill.getBillMonth())) {
            return ResponseResult.error("该老人尚无账单数据，无法发起退住");
        }
        // 账单开始结束时间
        int year = Integer.parseInt(bill.getBillMonth().substring(0, 4));
        int monthOfYear = Integer.parseInt(bill.getBillMonth().substring(5, 7));
        LocalDateTime firstDayOfMonth = LocalDateTime.of(year, monthOfYear, 1, 0, 0, 0);
        while (firstDayOfMonth.plusMonths(1).isBefore(retreat.getCheckOutTime())) {
            // 生成首月账单
            BillDto billDto = new BillDto();
            billDto.setElderId(elderId);
            String format = LocalDateTimeUtil.format(firstDayOfMonth.plusMonths(1), "yyyy-MM");
            billDto.setBillMonth(format);
            try {
                billService.createMonthBill(billDto);
            }catch (Exception e) {
                // 修改点：吞异常改为 SLF4J 记录，避免月度账单生成失败被静默忽略
                log.error("生成月度账单失败, elderId={}, billMonth={}", elderId, format, e);
            }
            firstDayOfMonth = firstDayOfMonth.plusMonths(1);
        }

        // 软关闭不在账单周期内 并且未支付的账单（已支付的未来账单保留，由退住清算正常计退预交款）
        billMapper.closeUnpaidFutureBills(elderId, retreat.getCheckOutTime());
        //从当前线程中获取用户数据
        String subject = UserThreadLocal.getSubject();
        User user = JSON.parseObject(subject, User.class);
        //申请人部门编号
        String deptNo = user.getDeptNo();

        //退住标题
        String title = retreat.getName() + "的退住申请";
        //设置流程状态
        retreat.setFlowStatus(Retreat.FlowStatus.APPLY_APPROVAL.getCode());
        retreat.setStatus(Retreat.Status.APPLICATION.getCode());
        if (retreat.getRetreatCode() != null) {
            if (!user.getId().equals(retreat.getApplicatId())) {
                return ResponseResult.error("不是申请人，不是能提交数据");
            }
            //申请人的名字
            retreat.setTitle(title);
            //修改
            retreatMapper.update(retreat);

        } else {
            retreat.setApplicat(user.getRealName());
            retreat.setApplicatId(user.getId());
            //创建时间
            retreat.setCreateTime(LocalDateTime.now());
            retreat.setTitle(title);
            retreat.setCreateBy(user.getId());//创建人
            retreat.setStatus(Retreat.Status.APPLICATION.getCode());
            //设置下个操作人
            String retreatCode = CodeUtil.generateCode(RETREAT_CODE_PREFIX, redisTemplate, 5);
            retreat.setRetreatCode(retreatCode);
            retreat.setDeptNo(deptNo);
            //设置下一个状态
            retreatMapper.createRetreat(retreat);

            //修改老人状态为退住中....
            Elder elder = new Elder();
            elder.setId(retreat.getElderId());
            elder.setStatus(3);
            elderMapper.updateByPrimaryKeySelective(elder);
        }
        if (ObjectUtil.isNotEmpty(retreat.getTaskId())) {
            actFlowCommService.completeProcess(retreat.getTitle(), retreat.getTaskId(), user.getId().toString(), 1, retreat.getStatus());
        }else {
            Map<String, Object> variables = setVariables(retreat.getRetreatCode());
            actFlowCommService.start(retreat.getId(), "retreat", user, variables, true);
        }
        //保存审核（操作）记录
        Long nextAssignee = actFlowCommService.getNextAssignee("retreat", "retreat:" + retreat.getId());
        RecoreVo recoreVo = getRecoreVo(
                retreat,
                user,
                AccraditationRecordConstant.AUDIT_STATUS_PASS,
                "",
                "发起申请-申请退住",
                "护理组长审批-申请审批",
                nextAssignee,
                AccraditationRecordConstant.RECORD_HANDLE_TYPE_PROCESSED);
        accraditationRecordService.insert(recoreVo);

        return ResponseResult.success("提交成功");
    }

    /**
     * 获取操作记录数据
     * @param retreat  退住对象
     * @param user  当前登录用户
     * @param status  审核状态
     * @param option  操作意见
     * @param step  当前步骤
     * @param nextStep  下一步骤
     * @param nextAssignee  下一个审核人
     * @param handleType  处理类型
     * @return
     */
    private RecoreVo getRecoreVo(Retreat retreat, User user, Integer status, String option, String step, String nextStep, Long nextAssignee, Integer handleType) {
        return RecoreVoBuilder.buildRecoreVo(retreat.getId(), AccraditationRecordConstant.RECORD_TYPE_RETREAT,
                retreat.getFlowStatus(), user, status, option, step, nextStep, nextAssignee, handleType);
    }


    public Map<String, Object> setVariables(String id) {
        //设置流程变量
        Map<String,Object> variables = new HashMap<>();

        // 护理员
        Retreat retreat = retreatMapper.getRetreatByCode(id);
        Long applicatId = retreat.getApplicatId();
        variables.put("assignee0", applicatId);

        variables.put("assignee0Name", retreat.getApplicat());
        variables.put("processTitle", retreat.getTitle());

        // 护理部部门编号
        Dept dept = deptMapper.selectByDeptNo(RetreatConstant.NURSING_DEPT_CODE);
        //部门领导id
        Long leaderId = dept.getLeaderId();
        variables.put("assignee1",leaderId);

        // 法务员工
        //设置下一个审核人
        //找到法务部门编号--->通过编号查询法务中所有的员工（非leader）---->获取最后一人，找到这个人的id
        List<Long> legatUserIds = userMapper.selectByDeptNo(RetreatConstant.LEGAL_DEPT_CODE);
        variables.put("assignee2", firstOrNull(legatUserIds));

        // 结算员
        List<Long> jsUserIds = userMapper.selectByDeptNo(RetreatConstant.SETTLEMENT_DEPT_CODE);
        variables.put("assignee3", firstOrNull(jsUserIds));

        // 结算组长
        Dept jsDept = deptMapper.selectByDeptNo(RetreatConstant.SETTLEMENT_DEPT_CODE);
        //部门领导id
        Long jsLeaderId = jsDept.getLeaderId();
        variables.put("assignee4", jsLeaderId);

        // 副院长
        List<Long> fyzUserIdList = userMapper.selectByDeptNo(RetreatConstant.DEAN_OFFICE_DEPT_CODE);
        variables.put("assignee5", firstOrNull(fyzUserIdList));

        // 结算员
        variables.put("assignee6", firstOrNull(jsUserIds));

        // 流程类型
        variables.put("processType", 1);

        // 流程类型
        variables.put("processCode", retreat.getRetreatCode());

        // 流程类型
        variables.put("processStatus", 1);
        return variables;
    }

    /**
     * 安全获取部门人员列表中的第一个用户 ID
     * 部门未配置人员时返回 null，避免 IndexOutOfBoundsException 导致退住流程启动失败
     *
     * @param ids 部门人员 ID 列表
     * @return 第一个 ID 或 null
     */
    private Long firstOrNull(List<Long> ids) {
        if (ObjectUtil.isEmpty(ids)) {
            log.warn("部门未配置审批人员，assignee 将为空，请检查部门人员配置");
            return null;
        }
        return ids.get(0);
    }

    /**
     * 查询退住信息
     * @param retreatCode 退住单号
     * @param assigneeId  审核人
     * @return
     */
    @Override
    public ResponseResult<TasVo> getRetreat(String retreatCode, String assigneeId, Integer flowStatus, String taskId) {

        //当前登录人id
        Long mgtUserId = UserThreadLocal.getMgtUserId();
        //需要返回到前端的数据
        TasVo vo = new TasVo();

        //查询退住单数据
        Retreat retreat = retreatMapper.getRetreatByCode(retreatCode);
        //审批记录数据
        List<AccraditationRecord> accraditationRecordList = accraditationRecordMapper.getAccraditationRecordByBuisId(retreat.getId(), PendingTasksConstant.TASK_TYPE_RETREAT);
        vo.setAccraditationRecords(accraditationRecordList);
        vo.setRetreat(retreat);
        //默认显示退住数据
        vo.setIsShow(1);

        //默认不显示撤回按钮
        vo.setIsRevocation(false);

        //当前退住单状态
        Integer dbFlowstatus = retreat.getFlowStatus();

        //申请人撤回单独处理，如果前端传递过来的流程状态0(申请人状态),数据库目前的流程状态为1(护理组长待审批状态) 且 操作人是申请人  则显示撤回
        if (dbFlowstatus.equals(Retreat.FlowStatus.APPLY_APPROVAL.getCode())
                && retreat.getApplicatId().equals(mgtUserId)
                && flowStatus.equals(Retreat.FlowStatus.APPLY.getCode())
                && retreat.getStatus().equals(Retreat.Status.APPLICATION.getCode())) {
            vo.setIsRevocation(true);
        }

        if (flowStatus < 0 ) {
            flowStatus = retreat.getFlowStatus();
        }

        Integer isShow = 1;

        if (ObjectUtil.isNotEmpty(taskId)) {
            isShow = actFlowCommService.isCurrentUserAndStep(taskId, flowStatus, retreat);
        }

        //默认不显示撤回按钮
        vo.setIsRevocation(isShow == 2 && flowStatus.equals(retreat.getFlowStatus() - 1) && retreat.getStatus().equals(Retreat.Status.APPLICATION.getCode()));

        if (isShow.equals(2)) {
            isShow = 1;
        }
        if (isShow.equals(3)) {
            isShow = 1;
        }
        // 默认显示入住申请基本信息数据
        vo.setIsShow(isShow);

        vo.setType(1);
        //副院长审批完成之后，则不能撤回
        if (flowStatus.equals(Retreat.FlowStatus.RETREAT_APPROVAL.getCode())) {
            vo.setIsRevocation(false);
        }

        //查询解除协议
        Contract contract = contractMapper.selectByElderId(retreat.getElderId());
        RescissionContract rescissionContract = new RescissionContract();
        rescissionContract.setRescissionContractName(retreat.getName() + "的解除协议");
        rescissionContract.setContractUrl(contract.getReleasePdfUrl());
        rescissionContract.setRelieveTime(contract.getReleaseDate());
        rescissionContract.setCommitor(contract.getReleaseSubmitter());
        vo.setRescissionContract(rescissionContract);

        //如果状态为3:结算员调整账单，则需要查询账单列表
        if (dbFlowstatus.equals(Retreat.FlowStatus.RECONCILIATION_BILL.getCode())) {
            //账单列表
            RetreatBillVo retreatBillVo = billService.retreatSettlement(retreat.getElderId(), retreat.getCheckOutTime(), retreat.getStatus());
            vo.setRetreatBillVo(retreatBillVo);
        }

        //状态大于3 且 小于6 ，为结算审批、院长审批两个状态显示的账单内容
        if (dbFlowstatus > 3 && dbFlowstatus < 6) {
            RetreatBill retreatBill = retreatBillMapper.selectByRetreatId(retreat.getId());
            if (retreatBill != null && StringUtils.isNotEmpty(retreatBill.getBillJson())) {
                RetreatBillVo billVo = JSONUtil.toBean(retreatBill.getBillJson(), RetreatBillVo.class);

                vo.setRetreatBillVo(billVo);
            }
        }

        //订单已完成或已关闭
        if (!retreat.getStatus().equals(Retreat.Status.APPLICATION.getCode())) {
            //展示记录
            RetreatBill retreatBill = retreatBillMapper.selectByRetreatId(retreat.getId());
            vo.setIsShow(1);
            vo.setRetreatBill(retreatBill);
        }

        //展示最终账单数据(计算算清费用最终的账单显示)
        if (dbFlowstatus.equals(Retreat.FlowStatus.BILL_SETTLEMENT.getCode())) {
            if (flowStatus >= 3 && flowStatus < 6) {
                RetreatBill retreatBill = retreatBillMapper.selectByRetreatId(retreat.getId());
                if (retreatBill != null && StringUtils.isNotEmpty(retreatBill.getBillJson())) {
                    RetreatBillVo billVo = JSONUtil.toBean(retreatBill.getBillJson(), RetreatBillVo.class);
                    vo.setRetreatBillVo(billVo);
                }
            } else {
                //退款金额、预缴款金额
                RetreatBillVo retreatBillVo = billService.retreatSettlement(retreat.getElderId(), retreat.getCheckOutTime(), retreat.getStatus());
                vo.setRetreatBillVo(retreatBillVo);
            }

        }

        vo.setType(1);
        AccraditationRecord accraditationRecord = accraditationRecordMapper.getLastByBuisId(retreat.getId(), PendingTasksConstant.TASK_TYPE_RETREAT);
        if (ObjectUtil.isNotEmpty(accraditationRecord)) {
            vo.setNextApprover(accraditationRecord.getNextApproverRole());
        }
        return ResponseResult.success(vo);
    }

    /**
     * -提交退住申请
     * -护理组长审核
     * -法务人员提交
     * -结算员提交
     * -结算员组长审核
     * -副院长审核
     * -结算员调整账单提交
     *
     * @param retreatDto
     * @return
     */
    @Override
    @Transactional
    public ResponseResult submitRetreat(RetreatDto retreatDto) {
        // 修改点：退住审批/状态流转域已拆分至 RetreatApprovalService，此处委托实现
        return retreatApprovalService.submitRetreat(retreatDto);
    }

    /**
     * 审核拒绝
     *
     * @param retreatCode 退住单code
     * @param reject      拒绝意见
     * @return
     */
    @Transactional
    @Override
    public ResponseResult auditReject(String retreatCode, String reject, String taskId) {
        // 修改点：退住审批/状态流转域已拆分至 RetreatApprovalService，此处委托实现
        return retreatApprovalService.auditReject(retreatCode, reject, taskId);
    }

    /**
     * 撤回
     *
     * @param retreatCode
     * @param flowStatus
     * @return
     */
    @Transactional
    @Override
    public ResponseResult revocation(String retreatCode, Integer flowStatus, String taskId) {
        // 修改点：退住审批/状态流转域已拆分至 RetreatApprovalService，此处委托实现
        return retreatApprovalService.revocation(retreatCode, flowStatus, taskId);
    }

    /**
     * 驳回
     *
     * @param retreatCode
     * @return
     */
    @Transactional
    @Override
    public ResponseResult disapprove(String retreatCode, String message, String taskId) {
        // 修改点：退住审批/状态流转域已拆分至 RetreatApprovalService，此处委托实现
        return retreatApprovalService.disapprove(retreatCode, message, taskId);
    }

    /**
     * 撤销
     *
     * @param retreatCode 退住编码
     * @return
     */
    @Transactional
    @Override
    public ResponseResult cancel(String retreatCode, String taskId) {
        // 修改点：退住审批/状态流转域已拆分至 RetreatApprovalService，此处委托实现
        return retreatApprovalService.cancel(retreatCode, taskId);
    }

    /**
     * 退住管理列表查询
     * @return
     */
    @Override
    @DataScope
    public ResponseResult selectByPage(RetreatReqDto retreatReqDto) {
        PageHelper.startPage(retreatReqDto.getPageNum(), retreatReqDto.getPageSize());
        Page<Retreat> pages = retreatMapper.selectByPage(retreatReqDto);
        PageResponse<Retreat> of = PageResponse.of(pages, Retreat.class);
        return ResponseResult.success(of);
    }
}
