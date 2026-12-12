package com.itxinfei.eldercare.service.impl;

import cn.hutool.json.JSONUtil;
import com.alibaba.fastjson.JSON;
import com.itxinfei.eldercare.base.ResponseResult;
import com.itxinfei.eldercare.constant.AccraditationRecordConstant;
import com.itxinfei.eldercare.constant.PendingTasksConstant;
import com.itxinfei.eldercare.dto.RetreatClearingBillDto;
import com.itxinfei.eldercare.dto.RetreatDto;
import com.itxinfei.eldercare.entity.*;
import com.itxinfei.eldercare.exception.BaseException;
import com.itxinfei.eldercare.handler.CommonPayHandler;
import com.itxinfei.eldercare.mapper.*;
import com.itxinfei.eldercare.service.*;
import com.itxinfei.eldercare.utils.BillAmountCalc;
import com.itxinfei.eldercare.utils.ObjectUtil;
import com.itxinfei.eldercare.utils.RecoreVoBuilder;
import com.itxinfei.eldercare.utils.StringUtils;
import com.itxinfei.eldercare.utils.UserThreadLocal;
import com.itxinfei.eldercare.vo.*;
import com.itxinfei.eldercare.vo.retreat.*;
import cn.hutool.core.util.StrUtil;
import jakarta.annotation.Resource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 退住审批服务实现。
 * <p>
 * 修改点：从 RetreatServiceImpl 拆分退住审批/状态流转域（提交审批/驳回/撤回/撤销
 * 及 CAS 状态推进、终态护栏等辅助逻辑），保持原业务行为不变；RetreatServiceImpl 委托本类实现。
 */
@Service
public class RetreatApprovalServiceImpl implements RetreatApprovalService {

    private static final Logger log = LoggerFactory.getLogger(RetreatApprovalServiceImpl.class);

    @Autowired
    private RetreatMapper retreatMapper;

    @Autowired
    private BillMapper billMapper;

    @Autowired
    private ActFlowCommService actFlowCommService;

    @Autowired
    private AccraditationRecordService accraditationRecordService;

    @Autowired
    private RetreatBillMapper retreatBillMapper;

    @Autowired
    @Qualifier("wechatCommonPayHandler")
    private CommonPayHandler commonPayHandler;

    @Autowired
    private TradingMapper tradingMapper;

    @Autowired
    private BillService billService;

    @Autowired
    private ContractMapper contractMapper;

    @Autowired
    private ElderMapper elderMapper;

    @Autowired
    private CheckInConfigService checkInConfigService;

    @Autowired
    private BedMapper bedMapper;

    @Autowired
    private BedCleanService bedCleanService;

    @Resource
    private ElderAssessmentService elderAssessmentService;

    @Autowired
    private BalanceService balanceService;

    @Override
    @Transactional
    public ResponseResult submitRetreat(RetreatDto retreatDto) {

        //从当前线程中获取用户数据
        String subject = UserThreadLocal.getSubject();
        UserVo user = JSON.parseObject(subject, UserVo.class);

        /**
         * 判断当前操作人与登录人是否一致
         */
        if (retreatDto.getAssigneeId() == null || !retreatDto.getAssigneeId().equals(user.getId().toString())) {
            return ResponseResult.error("当前任务不属于你");
        }

        //查询退住数据
        Retreat retreat = retreatMapper.getRetreatByCode(retreatDto.getCode());
        // 修改点：退住单不存在或流程状态为空时直接拦截，避免后续全链路 NPE
        if (ObjectUtil.isEmpty(retreat) || retreat.getFlowStatus() == null) {
            throw new BaseException("退住申请不存在或流程状态异常，code=" + retreatDto.getCode());
        }

        //判断老人是否已经完成了退住
        if (CheckIn.Status.FINISHED.getCode().equals(retreat.getStatus())) {
            throw new BaseException("该老人已经完成退住办理");
        }

        //准备操作记录对象
        RecoreVo recoreVo = new RecoreVo();
        recoreVo.setRealName(user.getRealName());
        recoreVo.setUserId(user.getId());
        recoreVo.setStatus(AccraditationRecordConstant.AUDIT_STATUS_PASS);
        recoreVo.setId(retreat.getId());
        recoreVo.setType(AccraditationRecordConstant.RECORD_TYPE_RETREAT);
        recoreVo.setFlowStatus(retreat.getFlowStatus());
        // 修改点：以下各审批分支互斥（retreat.flowStatus 在方法内不会变化），
        // 原来使用并列 if 容易被误读为可级联执行，统一改为 else if 明确语义
        //审核状态为1，护理员组长审核
        if (retreat.getFlowStatus().equals(Retreat.FlowStatus.APPLY_APPROVAL.getCode())) {
            //更新退住单状态（CAS 幂等推进）
            casFlowStatusOrThrow(retreat, Retreat.FlowStatus.RESCISSION_CONTRACT.getCode());
            //操作记录
            recoreVo.setOption("同意");
            recoreVo.setStep("护理组长审批-申请审批");
            recoreVo.setNextStep("法务处理-解除合同");
            recoreVo.setHandleType(AccraditationRecordConstant.RECORD_HANDLE_TYPE_AUDIT);
        }

        //审核状态为2，法务提交解除协议
        else if (retreat.getFlowStatus().equals(Retreat.FlowStatus.RESCISSION_CONTRACT.getCode())) {
            //操作记录
            recoreVo.setOption("同意");
            recoreVo.setStep("法务处理-解除合同");
            recoreVo.setNextStep("结算员处理-调整账单");
            recoreVo.setHandleType(AccraditationRecordConstant.RECORD_HANDLE_TYPE_PROCESSED);
            //更新退住单流程状态（CAS 幂等推进）
            casFlowStatusOrThrow(retreat, Retreat.FlowStatus.RECONCILIATION_BILL.getCode());

            //查询老人合同
            Contract contract = contractMapper.selectByElderId(retreat.getElderId());
            // 修改点：合同缺失时拦截，避免 NPE
            if (ObjectUtil.isEmpty(contract)) {
                throw new BaseException("未找到该老人的合同，无法解除");
            }
            if (retreatDto.getRescissionContract() == null) {
                throw new BaseException("请上传解除协议");
            }
            //修改合同
            contract.setReleaseDate(LocalDateTime.now());
            contract.setReleasePdfUrl(retreatDto.getRescissionContract().getContractUrl());
            contract.setReleaseSubmitter(user.getRealName());
            contractMapper.updateByPrimaryKeySelective(contract);
        }

        //审核状态为3，结算员调整账单
        else if (retreat.getFlowStatus().equals(Retreat.FlowStatus.RECONCILIATION_BILL.getCode())) {
            //保存账单
            RetreatBill retreatBill = new RetreatBill();
            retreatBill.setRetreatId(retreat.getId());
            retreatBill.setBillJson(retreatDto.getBillJson());
            //更新退住单流程状态（CAS 幂等推进，先抢状态再写账单，避免并发重复插入退住账单）
            casFlowStatusOrThrow(retreat, Retreat.FlowStatus.BILL_APPROVAL.getCode());
            retreatBillMapper.insert(retreatBill);

            //操作记录
            recoreVo.setOption("同意");
            recoreVo.setStep("结算员处理-调整账单");
            recoreVo.setNextStep("结算组长审批-账单审批");
            recoreVo.setHandleType(AccraditationRecordConstant.RECORD_HANDLE_TYPE_PROCESSED);
        }

        //审核状态为4，结算组长审核
        else if (retreat.getFlowStatus().equals(Retreat.FlowStatus.BILL_APPROVAL.getCode())) {

            //更新退住单流程状态（CAS 幂等推进）
            casFlowStatusOrThrow(retreat, Retreat.FlowStatus.RETREAT_APPROVAL.getCode());

            //操作记录
            recoreVo.setOption("同意");
            recoreVo.setStep("结算组长审批-账单审批");
            recoreVo.setNextStep("院长审批-退住审批");
            recoreVo.setHandleType(AccraditationRecordConstant.RECORD_HANDLE_TYPE_AUDIT);
        }

        //审核状态为5，副院长审核
        else if (retreat.getFlowStatus().equals(Retreat.FlowStatus.RETREAT_APPROVAL.getCode())) {
            //操作记录
            recoreVo.setOption("同意");
            recoreVo.setStep("院长审批-退住审批");
            recoreVo.setNextStep("结算处理-费用算清");
            recoreVo.setHandleType(AccraditationRecordConstant.RECORD_HANDLE_TYPE_AUDIT);
            //更新退住单流程状态（CAS 幂等推进：本分支后续会触发真实退款+清算，
            //必须先抢到状态，避免并发/重复提交造成重复退款资损）
            casFlowStatusOrThrow(retreat, Retreat.FlowStatus.BILL_SETTLEMENT.getCode());

            //停止老人合同
            contractMapper.updateStatusByElderId(retreat.getElderId(), 3);

            //处理账单，应退&&转为余额
            RetreatBill retreatBill = retreatBillMapper.selectByRetreatId(retreat.getId());
            if (retreatBill != null && StringUtils.isNotEmpty(retreatBill.getBillJson())) {
                RetreatBillVo billVo = JSONUtil.toBean(retreatBill.getBillJson(), RetreatBillVo.class);
                //处理退款
                List<DueBack> dueBackList = billVo.getDueBackList();
                dueBackList.stream()
                        .filter(x -> x.getType() == 1)
                        .forEach(v -> {
                            TradingVo tradingVo = new TradingVo();
                            tradingVo.setTradingOrderNo(v.getTradingOrderNo());
                            tradingVo.setCreateType(2);
                            // 修改点：退款必须携带 productOrderNo，WechatCommonPayHandler.refundTrading
                            // 强校验交易单与业务订单绑定一致（防越权退款），缺失则直接抛 REFUND_FAIL。
                            // DueBack 仅有 tradingOrderNo，此处通过交易单号反查 Trading 补全 productOrderNo。
                            Trading trading = tradingMapper.selectByTradingOrderNo(v.getTradingOrderNo());
                            if (trading == null || trading.getProductOrderNo() == null) {
                                log.error("退住退款失败：交易单不存在或缺少 productOrderNo, tradingOrderNo={}", v.getTradingOrderNo());
                                throw new BaseException("退款失败：交易单信息缺失");
                            }
                            tradingVo.setProductOrderNo(trading.getProductOrderNo());
                            commonPayHandler.refundTrading(tradingVo);
                        });

                RetreatClearingBillDto retreatClearingBillDto = new RetreatClearingBillDto();

                retreatClearingBillDto.setDueBackList(dueBackList.stream().filter(v -> v.getType() == 0).collect(Collectors.toList()));

                retreatClearingBillDto.setLocalDateTime(retreat.getCheckOutTime());

                retreatClearingBillDto.setUserId(user.getId());
                //老人id
                retreatClearingBillDto.setElderId(retreat.getElderId());

                BalanceVo balanceVo = billVo.getBalanceVo();
                // 修改点：账单 JSON 中余额信息可能缺失，各金额字段做空值兜底，避免 NPE
                BigDecimal depositAmount = BigDecimal.ZERO;
                BigDecimal arrearsAmount = BigDecimal.ZERO;
                if (balanceVo != null) {
                    depositAmount = balanceVo.getDepositAmount() == null ? BigDecimal.ZERO : balanceVo.getDepositAmount();
                    arrearsAmount = balanceVo.getArrearsAmount() == null ? BigDecimal.ZERO : balanceVo.getArrearsAmount();
                    //押金备注
                    retreatClearingBillDto.setDepositRemark(balanceVo.getRemark());
                }
                //余额扣减金额：押金余额 - 欠费，负数记为 0（不反向补差）
                // 修改点：复用 BillAmountCalc.depositDeductions 固化金额公式，避免内联重复与回归
                retreatClearingBillDto.setDepositDeductions(
                        BillAmountCalc.depositDeductions(depositAmount, arrearsAmount));

                //关闭账户，清空数据
                billService.retreatClearingBill(retreatClearingBillDto);
            }
        }

        //审核状态为6，结算员算清费用
        else if (retreat.getFlowStatus().equals(Retreat.FlowStatus.BILL_SETTLEMENT.getCode())) {
            //操作记录
            recoreVo.setOption("同意");
            recoreVo.setStep("结算处理-费用算清");
            recoreVo.setNextStep("");
            recoreVo.setHandleType(AccraditationRecordConstant.RECORD_HANDLE_TYPE_PROCESSED);

            //修改退住单状态 status为为2(已完成)
            // 修改点：先用 CAS 抢占「已完成」状态，抢不到说明其他请求已完成算清，
            // 直接放弃本次，避免 balanceService.close 重复执行造成重复退款/重复关账。
            int finished = retreatMapper.casStatus(retreat.getId(), retreat.getStatus(),
                    Retreat.Status.FINISHED.getCode());
            if (finished == 0) {
                log.warn("退住算清并发拦截：状态已变更，放弃本次处理。retreatId={}, expectStatus={}",
                        retreat.getId(), retreat.getStatus());
                return ResponseResult.error("该退住单已被处理，请刷新后重试");
            }
            retreat.setStatus(Retreat.Status.FINISHED.getCode());

            RetreatBill retreatBill1 = retreatBillMapper.selectByRetreatId(retreat.getId());
            // 修改点：退住账单缺失时按 0 退款关闭账户，避免 getRefundAmount() NPE
            BigDecimal refundAmount = (retreatBill1 == null || retreatBill1.getRefundAmount() == null)
                    ? BigDecimal.ZERO : retreatBill1.getRefundAmount();
            balanceService.close(retreat.getElderId(), refundAmount);

            // FR-3.30.02：退住结算完成即确保存在出院评估小结（当天幂等）；
            // 自动生成为增强动作，异常只告警不阻塞退住主流程。
            try {
                String operatorName = StrUtil.isNotBlank(user.getNickName()) ? user.getNickName() : user.getRealName();
                elderAssessmentService.ensureDischargeSummary(retreat.getElderId(), user.getId(), operatorName);
            } catch (Exception e) {
                log.warn("退住结算自动生成出院小结失败, elderId={}, retreatId={}", retreat.getElderId(), retreat.getId(), e);
            }

            //老人状态改为禁用
            Elder elder = new Elder();
            elder.setId(retreat.getElderId());
            elder.setStatus(5);
            elderMapper.updateByPrimaryKeySelective(elder);

            CheckInConfig checkInConfig = checkInConfigService.findCurrentConfigByElderId(retreat.getElderId());
            if (ObjectUtil.isNotEmpty(checkInConfig)) {
                // 床位状态
                Bed bedByNum = bedMapper.getBedByNum(checkInConfig.getBedNo());
                // 修改点：床位记录缺失时仅告警，不影响退住流程收尾
                if (ObjectUtil.isNotEmpty(bedByNum)) {
                    // FR-3.27：退住结算完成即由系统置为「待打扫(3)」并写进入待打扫留痕；
                    // CAS 仅允许 已入住(1)→待打扫(3)，异常情况由服务内部容错跳过并告警。
                    bedCleanService.markPendingClean(bedByNum.getId(), user.getId());
                    elderMapper.clearBedNum(retreat.getElderId());
                } else {
                    log.warn("退住结算未找到床位, elderId={}, bedNo={}", retreat.getElderId(), checkInConfig.getBedNo());
                }
            }
        }

        //完成任务
        actFlowCommService.completeProcess("", retreatDto.getTaskId(), user.getId().toString(), 1, retreat.getStatus());

        //保存操作记录
        Long nextAssignee = actFlowCommService.getNextAssignee("retreat", "retreat:" + retreat.getId());
        recoreVo.setNextAssignee(nextAssignee);
        accraditationRecordService.insert(recoreVo);

        return ResponseResult.success("提交成功");
    }

    @Override
    @Transactional
    public ResponseResult auditReject(String retreatCode, String reject, String taskId) {

        String subject = UserThreadLocal.getSubject();
        User user = JSON.parseObject(subject, User.class);

        //查询退住单
        Retreat retreat = retreatMapper.getRetreatByCode(retreatCode);
        if (retreat == null) {
            throw new BaseException("退住单不存在");
        }

        // 修改点：终态护栏，已清算完成的退住单（FINISHED）禁止拒绝操作
        assertRetreatRollbackable(retreat, "退住审核拒绝");

        // 越权校验：仅当前任务办理人可审核拒绝
        actFlowCommService.assertTaskOperatable(taskId, "拒绝");

        //修改退住单状态为3（已关闭）
        retreatMapper.updateStatus(retreat.getId(), Retreat.Status.CLOSED.getCode());

        //完成任务
        actFlowCommService.closeProcess(taskId, PendingTasksConstant.TASK_STATUS_CLOSED);
        //获取当前的审核步骤
        String step = getCurrentStep(retreat.getFlowStatus());
        //保存审核记录
        RecoreVo recoreVo = buildRecoreVo(retreat, user,
                AccraditationRecordConstant.AUDIT_STATUS_REJECT,
                reject,
                step, "", null, AccraditationRecordConstant.RECORD_HANDLE_TYPE_AUDIT);
        accraditationRecordService.insert(recoreVo);

        //如果审核状态大于3，则需要恢复老人合同为生效
        if (retreat.getFlowStatus() > 3) {
            contractMapper.updateByElderId(retreat.getElderId(), 1);
        }

        //退住审核拒绝，则恢复老人状态
        Elder elder = new Elder();
        elder.setId(retreat.getElderId());
        elder.setStatus(1);
        elderMapper.updateByPrimaryKeySelective(elder);

        return ResponseResult.success();
    }

    @Override
    @Transactional
    public ResponseResult revocation(String retreatCode, Integer flowStatus, String taskId) {

        //获取登录用户
        String subject = UserThreadLocal.getSubject();
        User user = JSON.parseObject(subject, User.class);

        //查询退住单
        Retreat retreat = retreatMapper.getRetreatByCode(retreatCode);
        if (retreat == null) {
            throw new BaseException("退住单不存在");
        }

        // 修改点：终态护栏，已清算完成的退住单（FINISHED）禁止撤回
        assertRetreatRollbackable(retreat, "退住撤回");

        // 越权校验：撤回仅允许流程发起人或该任务办理人（上一节点办理人撤回自己的流转）
        actFlowCommService.assertTaskOperatable(taskId, "撤回");

        //当前状态+1 == reteat.flowstatus
        if (retreat.getFlowStatus() > flowStatus) {
            throw new BaseException("退住单已审核，不能撤回");
        }

        //如果状态为3(则需要删除之前上传的合同)
        if (flowStatus.equals(Retreat.FlowStatus.RECONCILIATION_BILL.getCode())) {
            //如果审核状态大于3，则需要恢复老人合同为生效
            contractMapper.updateByElderId(retreat.getElderId(), 1);
        }

        //如果状态为4,删除账单信息
        if (flowStatus.equals(Retreat.FlowStatus.BILL_APPROVAL.getCode())) {
            retreatBillMapper.deleteByByRetreatId(retreat.getId());
        }

        //修改退住单  状态回退 -1
        Integer state = flowStatus - 1;
        retreatMapper.updateRetreatByFlowStatus(retreat.getId(), state);
        //撤回任务
        actFlowCommService.withdrawTask(taskId, false);

        //保存审核记录
        String currentStep = "撤回处理";
        if (retreat.getFlowStatus() == 1) {
            currentStep = "撤回处理";
        }
        if (retreat.getFlowStatus() == 4 || retreat.getFlowStatus() == 5) {
            currentStep = "撤回审批";
        }
        currentStep = currentStep + "-" + getRecordCurrentStep(retreat.getFlowStatus() - 1);
        RecoreVo recoreVo = buildRecoreVo(retreat, user,
                AccraditationRecordConstant.AUDIT_STATUS_WITHDRAWS, "",
                currentStep, "",
                null, AccraditationRecordConstant.RECORD_HANDLE_TYPE_AUDIT);
        accraditationRecordService.insert(recoreVo);

        return ResponseResult.success();
    }

    @Override
    @Transactional
    public ResponseResult disapprove(String retreatCode, String message, String taskId) {

        //获取登录用户
        String subject = UserThreadLocal.getSubject();
        User user = JSON.parseObject(subject, User.class);

        //查询退住单
        Retreat retreat = retreatMapper.getRetreatByCode(retreatCode);
        if (retreat == null) {
            throw new BaseException("退住单不存在");
        }

        // 修改点：终态护栏，已清算完成的退住单（FINISHED）禁止驳回
        assertRetreatRollbackable(retreat, "退住驳回");

        // 越权校验：驳回仅允许当前任务办理人或流程发起人
        actFlowCommService.assertTaskOperatable(taskId, "驳回");

        //删除账单数据
        retreatBillMapper.deleteByByRetreatId(retreat.getId());

        //修改退住状态为0
        retreatMapper.updateRetreatByFlowStatus(retreat.getId(), Retreat.FlowStatus.APPLY.getCode());

        //如果审核状态大于3，则需要恢复老人合同为生效
        if (retreat.getFlowStatus() > 3) {
            contractMapper.updateByElderId(retreat.getElderId(), 1);
        }

        actFlowCommService.rollBackTask(taskId, true);

        //保存审核记录
        RecoreVo recoreVo = buildRecoreVo(retreat, user,
                AccraditationRecordConstant.AUDIT_STATUS_DISAPPROVE, message,
                "驳回申请-" + getRecordCurrentStep(retreat.getFlowStatus()), "",
                null, AccraditationRecordConstant.RECORD_HANDLE_TYPE_AUDIT);
        accraditationRecordService.insert(recoreVo);

        return ResponseResult.success();
    }

    @Override
    @Transactional
    public ResponseResult cancel(String retreatCode, String taskId) {
        String subject = UserThreadLocal.getSubject();
        User user = JSON.parseObject(subject, User.class);

        //查询退住单
        Retreat retreat = retreatMapper.getRetreatByCode(retreatCode);
        if (retreat == null) {
            throw new BaseException("退住单不存在");
        }

        // 修改点：终态护栏，已清算完成的退住单（FINISHED）禁止撤销
        assertRetreatRollbackable(retreat, "退住撤销");

        // 修改点：原逻辑先 flowStatus-1 再覆盖为 CLOSED 存在状态错乱风险；
        // 此处直接使用 CAS 抢占业务状态，避免并发回退或误覆盖已清算完成的退住单
        int updated = retreatMapper.casStatus(retreat.getId(), retreat.getStatus(), Retreat.Status.CLOSED.getCode());
        if (updated == 0) {
            throw new BaseException("退住单状态已变更，撤销失败，请刷新后重试");
        }

        //如果审核状态大于2，则需要恢复老人合同为生效
        if (retreat.getFlowStatus() > 2) {
            contractMapper.updateByElderId(retreat.getElderId(), 1);
        }

        //申请人撤销操作，则恢复老人状态
        Elder elder = new Elder();
        elder.setId(retreat.getElderId());
        elder.setStatus(1);
        elderMapper.updateByPrimaryKeySelective(elder);

        actFlowCommService.closeProcess(taskId, PendingTasksConstant.TASK_STATUS_CLOSED);

        //保存审核记录
        RecoreVo recoreVo = buildRecoreVo(retreat, user,
                AccraditationRecordConstant.AUDIT_STATUS_DISAPPROVE, "",
                "撤销申请-申请退住", "",
                null, AccraditationRecordConstant.RECORD_HANDLE_TYPE_PROCESSED);
        accraditationRecordService.insert(recoreVo);

        return ResponseResult.success();
    }

    /**
     * CAS 推进退住流程状态，抢不到则抛异常回滚整个审批事务。
     *
     * @param retreat      当前退住单（其 flowStatus 为读取时的期望值）
     * @param targetStatus 目标流程状态
     */
    private void casFlowStatusOrThrow(Retreat retreat, Integer targetStatus) {
        int rows = retreatMapper.casFlowStatus(retreat.getId(), retreat.getFlowStatus(), targetStatus);
        if (rows == 0) {
            log.warn("退住审批并发拦截：流程状态已变更。retreatId={}, expectFlowStatus={}, targetFlowStatus={}",
                    retreat.getId(), retreat.getFlowStatus(), targetStatus);
            throw new BaseException("该退住单已被其他人处理，请刷新后重试");
        }
    }

    /**
     * 获取当前操作步骤（审批视角，仅 1/4/5 分支）
     */
    private String getCurrentStep(Integer flowStatus) {
        String step = "";
        switch (flowStatus) {
            case 1:
                step = "护理组长-申请审批";
                break;
            case 4:
                step = "结算组长-账单审批";
                break;
            case 5:
                step = "副院长-退住审批";
                break;
        }
        return step;
    }

    /**
     * 获取操作记录步骤名（全流程 0-6）
     */
    private String getRecordCurrentStep(Integer flowStatus) {
        String currentStep = "";
        switch (flowStatus) {
            case 0:
                currentStep = "申请退住";
                break;
            case 1:
                currentStep = "申请审批";
                break;
            case 2:
                currentStep = "解除合同";
                break;
            case 3:
                currentStep = "调整账单";
                break;
            case 4:
                currentStep = "账单审批";
                break;
            case 5:
                currentStep = "退住审批";
                break;
            case 6:
                currentStep = "费用清算";
                break;
        }
        return currentStep;
    }

    /**
     * 终态护栏：已清算完成的退住单（status=FINISHED）禁止任何回退操作
     */
    private void assertRetreatRollbackable(Retreat retreat, String action) {
        if (Retreat.Status.FINISHED.getCode().equals(retreat.getStatus())) {
            throw new BaseException(action + "失败：退住单已清算完成，不可撤销");
        }
    }

    /**
     * 构建操作记录 VO（复用 RecoreVoBuilder）
     */
    private RecoreVo buildRecoreVo(Retreat retreat, User user, Integer status, String option,
                                   String step, String nextStep, Long nextAssignee, Integer handleType) {
        return RecoreVoBuilder.buildRecoreVo(retreat.getId(), AccraditationRecordConstant.RECORD_TYPE_RETREAT,
                retreat.getFlowStatus(), user, status, option, step, nextStep, nextAssignee, handleType);
    }

}
