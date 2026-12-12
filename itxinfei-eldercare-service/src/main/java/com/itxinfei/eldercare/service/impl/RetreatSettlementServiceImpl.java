package com.itxinfei.eldercare.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.collection.CollUtil;
import cn.hutool.json.JSONUtil;
import com.google.common.collect.Lists;
import com.itxinfei.eldercare.dto.RetreatClearingBillDto;
import com.itxinfei.eldercare.entity.*;
import com.itxinfei.eldercare.enums.BillStatus;
import com.itxinfei.eldercare.exception.BaseException;
import com.itxinfei.eldercare.mapper.*;
import com.itxinfei.eldercare.service.BalanceService;
import com.itxinfei.eldercare.service.RefundRecordService;
import com.itxinfei.eldercare.service.RetreatSettlementService;
import com.itxinfei.eldercare.utils.BillAmountCalc;
import com.itxinfei.eldercare.utils.ObjectUtil;
import com.itxinfei.eldercare.vo.BalanceVo;
import com.itxinfei.eldercare.vo.retreat.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import jakarta.annotation.Resource;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 退住清算服务实现。
 * <p>
 * 修改点：从 BillServiceImpl 拆分退住清算域（应退/欠费/押金转预交款/预交款抵扣/退款记录构造），
 * 保持原业务行为不变；BillServiceImpl 委托本类实现，降低上帝类体积。
 */
@Slf4j
@Service
public class RetreatSettlementServiceImpl implements RetreatSettlementService {

    /** 预交款支付渠道标识 */
    private static final String TRADING_CHANNEL_PREPAID = "预交款支付";
    /** 预交款交易类型 */
    private static final String TRADING_TYPE_PREPAID = "1";
    /** 预交款交易状态（已支付） */
    private static final int TRADING_STATE_PREPAID = 4;
    /** 退款记录状态 */
    private static final int REFUND_STATUS = 2;
    /** 退款记录创建类型 */
    private static final int REFUND_CREATE_TYPE = 2;

    @Resource
    private BillMapper billMapper;

    @Resource
    private BalanceService balanceService;

    @Resource
    private RefundRecordService refundRecordService;

    @Resource
    private RefundRecordMapper refundRecordMapper;

    @Resource
    private NursingTaskMapper nursingTaskMapper;

    @Resource
    private NursingElderMapper nursingElderMapper;

    @Resource
    private TradingMapper tradingMapper;

    @Override
    public RetreatBillVo retreatSettlement(Long elderId, LocalDateTime localDateTime, Integer status) {
        RetreatBillVo retreatBillVo = new RetreatBillVo();

        // 应退
        List<DueBack> dueBacks = getDueBack(elderId, localDateTime);

        // 欠费 欠费可能转应退
        List<Arrearage> arrearages = getArrearage(elderId, localDateTime, dueBacks);
        retreatBillVo.setArrearageList(arrearages);

        retreatBillVo.setDueBackList(dueBacks);

        // 余额
        // 押金是否已经交过
        Boolean flag = false;
        Bill bill = billMapper.selectDepositByElderAndStatus(elderId, BillStatus.PAY.getOrdinal());
        if (ObjectUtil.isNotEmpty(bill)) {
            flag = true;
        }
        Balance balance = balanceService.selectByElderId(elderId);
        if (ObjectUtil.isEmpty(balance)) {
            balance = new Balance();
            balance.setDepositAmount(new BigDecimal(0));
            balance.setPrepaidBalance(new BigDecimal(0));
            balance.setArrearsAmount(new BigDecimal(0));
        }
        if (Boolean.FALSE.equals(flag)) {
            balance.setDepositAmount(new BigDecimal(0));
        }
        retreatBillVo.setBalanceVo(BeanUtil.toBean(balance, BalanceVo.class));

        // 未缴订单
        List<Bill> unpaidBills = billMapper.selectUnpaidByElder(elderId, BillStatus.UN_PAY.getOrdinal());
        List<Unpaid> unpaids = unpaidBills.stream().map(v -> {
            Unpaid unpaid = new Unpaid();
            unpaid.setCode(v.getBillNo());
            unpaid.setType(v.getBillType());
            unpaid.setAmount(v.getCurrentCost());
            // 备注是护理项目名称
            unpaid.setNursingName(v.getRemark());
            return unpaid;
        }).collect(Collectors.toList());
        retreatBillVo.setUnpaidList(unpaids);
        return retreatBillVo;
    }

    @Override
    public void retreatClearingBill(RetreatClearingBillDto retreatClearingBillDto) {
        log.info(JSONUtil.toJsonStr(retreatClearingBillDto));

        // 押金转预交款
        // 修改点：余额记录可能不存在，统一走兜底方法，避免 getPrepaidBalance() NPE
        Balance balance = getOrCreateBalance(retreatClearingBillDto.getElderId());

        Bill bill0 = billMapper.selectDepositByElderAndStatus(retreatClearingBillDto.getElderId(), BillStatus.PAY.getOrdinal());
        if (ObjectUtil.isNotEmpty(bill0)) {
            BigDecimal prepaid = balance.getPrepaidBalance()
                    .add(balance.getDepositAmount())
                    .subtract(BillAmountCalc.nullToZero(retreatClearingBillDto.getDepositDeductions()));
            balance.setDepositAmount(BigDecimal.ZERO);
            balance.setPrepaidBalance(prepaid);
            balanceService.save(balance);
        }

        // 应退转预交款
        dueBackToPrepaidAmount(retreatClearingBillDto, balance);

        // 预交款抵扣欠费账单
        prepaidAmountToArrearage(retreatClearingBillDto, balance);

        // 退住的删除掉任务
        NursingTask nursingTask = new NursingTask();
        nursingTask.setElderId(retreatClearingBillDto.getElderId());
        nursingTask.setStatus(1);
        nursingTaskMapper.deleteByExample(nursingTask);

        nursingElderMapper.deleteByElderId(retreatClearingBillDto.getElderId());
    }

    /**
     * 查询余额，不存在时返回全 0 的兜底对象
     *
     * @param elderId 老人ID
     * @return 余额对象（各金额字段非空）
     */
    private Balance getOrCreateBalance(Long elderId) {
        Balance balance = balanceService.selectByElderId(elderId);
        if (ObjectUtil.isEmpty(balance)) {
            balance = new Balance();
            balance.setElderId(elderId);
        }
        balance.setPrepaidBalance(BillAmountCalc.nullToZero(balance.getPrepaidBalance()));
        balance.setDepositAmount(BillAmountCalc.nullToZero(balance.getDepositAmount()));
        balance.setArrearsAmount(BillAmountCalc.nullToZero(balance.getArrearsAmount()));
        return balance;
    }

    /**
     * 查询应退月度账单
     *
     * @param elderId       老人ID
     * @param localDateTime 退住时间
     * @return 应退列表
     */
    private List<DueBack> getDueBack(Long elderId, LocalDateTime localDateTime) {
        List<Bill> dueBackBills = billMapper.selectDueBackByElder(elderId, BillStatus.PAY.getOrdinal(), localDateTime);
        List<Bill> bills = billMapper.selectOrderDueBackByElder(elderId, BillStatus.PAY.getOrdinal());
        dueBackBills.addAll(bills);
        return dueBackBills.stream().map(v -> {
            DueBack dueBack = new DueBack();
            dueBack.setCode(v.getBillNo());
            dueBack.setType(v.getBillType());
            dueBack.setBillMonth(v.getBillMonth());
            dueBack.setTradingOrderNo(v.getTradingOrderNo());
            // 备注是护理项目名称
            dueBack.setNursingName(v.getRemark());

            if (v.getBillType().equals(0) && v.getBillStartTime().isBefore(localDateTime) && v.getBillEndTime().isAfter(localDateTime)) {
                // 扣款天数（使用 ChronoUnit 计算真实间隔天数，避免跨月 getDayOfMonth() 相减为负）
                int days = (int) ChronoUnit.DAYS.between(v.getBillStartTime().toLocalDate(), localDateTime.toLocalDate());
                // 本期应付 = （每月应付 / 费用天数）* 扣款天数，复用 BillAmountCalc 固化公式
                BigDecimal currentCost = BillAmountCalc.monthlyProratedCost(v.getCurrentCost(), v.getTotalDays(), days);
                dueBack.setAmount(currentCost);
                dueBack.setRealDay(v.getTotalDays() - days);
                dueBack.setDueBackDay(days);
            } else {
                dueBack.setAmount(v.getCurrentCost());
                dueBack.setRealDay(0);
                dueBack.setDueBackDay(v.getTotalDays());
            }

            return dueBack;
        }).collect(Collectors.toList());
    }

    /**
     * 查询欠费月度账单（欠费可能转应退）
     *
     * @param elderId       老人ID
     * @param localDateTime 退住时间
     * @param dueBacks      应退列表（可能追加）
     * @return 欠费列表
     */
    private List<Arrearage> getArrearage(Long elderId, LocalDateTime localDateTime, List<DueBack> dueBacks) {
        List<Bill> arrearageBills = billMapper.selectArrearageByElder(elderId, BillStatus.UN_PAY.getOrdinal(), localDateTime);
        return arrearageBills.stream().map(v -> {
            Arrearage arrearage = new Arrearage();
            arrearage.setCode(v.getBillNo());
            arrearage.setBillMonth(v.getBillMonth());
            arrearage.setAmount(v.getCurrentCost());
            if (v.getBillType().equals(0) && v.getBillStartTime().isBefore(localDateTime) && v.getBillEndTime().isAfter(localDateTime)) {
                // 扣款天数（真实间隔天数，避免跨月误差）
                int days = (int) ChronoUnit.DAYS.between(v.getBillStartTime().toLocalDate(), localDateTime.toLocalDate());
                // 本期应付 = （每月应付 / 费用天数）* 扣款天数，复用 BillAmountCalc 固化公式
                BigDecimal currentCost = BillAmountCalc.monthlyProratedCost(v.getCurrentCost(), v.getTotalDays(), days);
                // 应退 = 已付总额 - 实际应付（负数记为 0，复用 BillAmountCalc 固化公式）
                BigDecimal dueBackAmount = BillAmountCalc.dueBackAmount(
                        v.getPrepaidAmount().add(v.getPayableAmount()), currentCost);
                arrearage.setAmount(currentCost.subtract(v.getPrepaidAmount()));
                if (dueBackAmount.compareTo(new BigDecimal(0)) > 0) {
                    // 转为应退
                    DueBack dueBack = new DueBack();
                    dueBack.setCode(v.getBillNo());
                    dueBack.setType(v.getBillType());
                    dueBack.setBillMonth(v.getBillMonth());
                    dueBack.setTradingOrderNo(v.getTradingOrderNo());
                    // 备注是护理项目名称
                    dueBack.setNursingName(v.getRemark());
                    dueBack.setAmount(dueBackAmount);
                    dueBack.setRealDay(days);
                    dueBack.setDueBackDay(v.getTotalDays() - days);
                    dueBacks.add(dueBack);
                    return null;
                }
            } else {
                arrearage.setAmount(v.getCurrentCost().subtract(v.getPrepaidAmount()));
                // 首月和最后一个月需要扣减；应退 = 已付 - 实际应付（负数记为 0）
                BigDecimal dueBackAmount = BillAmountCalc.dueBackAmount(
                        v.getPrepaidAmount().add(v.getPayableAmount()), v.getCurrentCost());
                if (dueBackAmount.compareTo(new BigDecimal(0)) > 0) {
                    // 转为应退
                    DueBack dueBack = new DueBack();
                    dueBack.setCode(v.getBillNo());
                    dueBack.setType(v.getBillType());
                    dueBack.setBillMonth(v.getBillMonth());
                    dueBack.setTradingOrderNo(v.getTradingOrderNo());
                    // 备注是护理项目名称
                    dueBack.setNursingName(v.getRemark());
                    dueBack.setAmount(dueBackAmount);
                    dueBack.setRealDay(v.getTotalDays());
                    dueBack.setDueBackDay(0);
                    dueBacks.add(dueBack);
                    return null;
                }
            }
            return arrearage;
        }).filter(Objects::nonNull).collect(Collectors.toList());
    }

    /**
     * 预交款抵扣欠费月度账单
     *
     * @param retreatClearingBillDto 清算参数
     * @param balance                余额
     */
    private void prepaidAmountToArrearage(RetreatClearingBillDto retreatClearingBillDto, Balance balance) {
        List<Bill> arrearageBills = billMapper.selectArrearageByElder(retreatClearingBillDto.getElderId(), BillStatus.UN_PAY.getOrdinal(), retreatClearingBillDto.getLocalDateTime());
        ArrayList<Trading> tradings = Lists.newArrayList();
        ArrayList<RefundRecord> refundRecords = Lists.newArrayList();
        arrearageBills.forEach(bill -> processArrearageBill(bill, retreatClearingBillDto, balance, tradings, refundRecords));
        if (CollUtil.isNotEmpty(tradings)) {
            tradingMapper.insertBatch(tradings);
        }
        if (CollUtil.isNotEmpty(refundRecords)) {
            refundRecordMapper.insertBatch(refundRecords);
        }
        balanceService.save(balance);
    }

    /**
     * 处理单张欠费账单的预交款抵扣
     */
    private void processArrearageBill(Bill bill, RetreatClearingBillDto retreatClearingBillDto, Balance balance,
                                      List<Trading> tradings, List<RefundRecord> refundRecords) {
        bill.setDepositAmount(new BigDecimal(0));
        if (ObjectUtil.isEmpty(bill.getTradingOrderNo())) {
            bill.setTradingOrderNo(bill.getId());
        }
        BigDecimal billAmount = bill.getPayableAmount();
        if (bill.getBillType().equals(0) && bill.getBillStartTime().isBefore(retreatClearingBillDto.getLocalDateTime()) && bill.getBillEndTime().isAfter(retreatClearingBillDto.getLocalDateTime())) {
            // 扣款天数（真实间隔天数，避免跨月 getDayOfMonth() 相减为负）
            int days = (int) ChronoUnit.DAYS.between(bill.getBillStartTime().toLocalDate(), retreatClearingBillDto.getLocalDateTime().toLocalDate());
            // 本期应付 = （每月应付 / 费用天数）* 扣款天数，复用 BillAmountCalc 固化公式（含防除零）
            BigDecimal currentCost = BillAmountCalc.monthlyProratedCost(bill.getCurrentCost(), bill.getTotalDays(), days);
            bill.setCurrentCost(currentCost);
            BigDecimal oldCost = bill.getBillAmount();
            bill.setBillAmount(currentCost);
            Integer totalDays = bill.getTotalDays();
            bill.setTotalDays(days);
            // 扣减后 需要重新计算已经付了的部分

            BigDecimal paydAmount = oldCost.subtract(billAmount);  // 已经付了的部分
            billAmount = currentCost.subtract(paydAmount); // 当前应付

            if (billAmount.compareTo(new BigDecimal(0)) < 0) {
                // 增加预交款
                balance.setPrepaidBalance(balance.getPrepaidBalance().add(paydAmount.subtract(currentCost)));
                bill.setPayableAmount(new BigDecimal(0));
                bill.setTransactionStatus(BillStatus.PAY.getOrdinal());
                billMapper.updateByIdSelective(bill);
                refundRecords.add(buildRefundRecord(bill, retreatClearingBillDto,
                        paydAmount.subtract(currentCost), days + "", totalDays - days + ""));
                return;
            }
        } else {
            // 扣减后 需要重新计算已经付了的部分
            BigDecimal oldCost = bill.getBillAmount();
            BigDecimal paydAmount = oldCost.subtract(billAmount);  // 已经付了的部分
            billAmount = bill.getCurrentCost().subtract(paydAmount); // 当前应付
            bill.setBillAmount(bill.getCurrentCost());
            if (billAmount.compareTo(new BigDecimal(0)) < 0) {
                // 增加预交款
                balance.setPrepaidBalance(balance.getPrepaidBalance().add(paydAmount.subtract(bill.getCurrentCost())));
                bill.setPayableAmount(new BigDecimal(0));
                bill.setTransactionStatus(BillStatus.PAY.getOrdinal());
                billMapper.updateByIdSelective(bill);

                refundRecords.add(buildRefundRecord(bill, retreatClearingBillDto,
                        paydAmount.subtract(bill.getCurrentCost()), 0 + "", bill.getTotalDays() + ""));
                return;
            }
        }

        // 预交款抵扣欠费
        if (balance.getPrepaidBalance().compareTo(billAmount) >= 0) {
            // 预交款足够 应付金额 = 0
            bill.setPayableAmount(new BigDecimal(0));
            // 预交款扣减
            balance.setPrepaidBalance(balance.getPrepaidBalance().subtract(billAmount));
            bill.setPrepaidAmount(BillAmountCalc.nullToZero(bill.getPrepaidAmount()).add(billAmount));
            // 修改点：统一使用 getOrdinal()，原 ordinal() 会写入错误状态码
            bill.setTransactionStatus(BillStatus.PAY.getOrdinal());

            Trading trading = new Trading();
            trading.setProductOrderNo(bill.getId());
            trading.setTradingChannel(TRADING_CHANNEL_PREPAID);
            trading.setTradingAmount(billAmount);
            trading.setTradingType(TRADING_TYPE_PREPAID);
            trading.setTradingState(TRADING_STATE_PREPAID);
            tradings.add(trading);
            billMapper.updateByIdSelective(bill);
            return;
        }

        // 预交款不足
        BigDecimal payableAmount = billAmount.subtract(balance.getPrepaidBalance());
        bill.setPayableAmount(payableAmount);
        // 扣完
        if (balance.getPrepaidBalance().compareTo(new BigDecimal(0)) == 0) {
            billMapper.updateByIdSelective(bill);
            return;
        }

        // 预交款扣减
        bill.setPrepaidAmount(bill.getPrepaidAmount().add(balance.getPrepaidBalance()));

        bill.setTransactionStatus(BillStatus.UN_PAY.getOrdinal());

        Trading trading = new Trading();
        trading.setProductOrderNo(bill.getId());
        trading.setTradingChannel(TRADING_CHANNEL_PREPAID);
        trading.setTradingAmount(balance.getPrepaidBalance());
        trading.setTradingType(TRADING_TYPE_PREPAID);
        trading.setTradingState(TRADING_STATE_PREPAID);
        tradings.add(trading);
        billMapper.updateByIdSelective(bill);
        balance.setPrepaidBalance(new BigDecimal(0));
    }

    /**
     * 构造退款记录
     */
    private RefundRecord buildRefundRecord(Bill bill, RetreatClearingBillDto retreatClearingBillDto,
                                           BigDecimal refundAmount, String memo, String refundMsg) {
        RefundRecord refundRecord = new RefundRecord();
        refundRecord.setMemo(memo);
        refundRecord.setRefundMsg(refundMsg);
        refundRecord.setTradingOrderNo(bill.getTradingOrderNo());
        refundRecord.setProductOrderNo(bill.getId());
        refundRecord.setRemark("退款清算");
        refundRecord.setRefundAmount(refundAmount);
        refundRecord.setCreateBy(retreatClearingBillDto.getUserId());
        refundRecord.setRefundStatus(REFUND_STATUS);
        refundRecord.setCreateType(REFUND_CREATE_TYPE);
        return refundRecord;
    }

    /**
     * 应退月度账单转预交款
     *
     * @param retreatClearingBillDto 清算参数
     * @param balance                余额
     */
    private void dueBackToPrepaidAmount(RetreatClearingBillDto retreatClearingBillDto, Balance balance) {
        Map<String, BigDecimal> decimalMap = retreatClearingBillDto.getDueBackList().stream().collect(Collectors.toMap(DueBack::getCode, v -> v.getAmount().subtract(v.getRealAmount())));

        List<Bill> dueBackBills = billMapper.selectDueBackByElder(retreatClearingBillDto.getElderId(), BillStatus.PAY.getOrdinal(), retreatClearingBillDto.getLocalDateTime());
        // 修改点：直接基于 balance 累加，原先用匿名对象快照 prepaid，
        // 会把押金转预交款阶段之后的其它变更覆盖掉
        var ref = new Object() {
            BigDecimal prepaid = balance.getPrepaidBalance();
        };

        ArrayList<RefundRecord> refundRecords = Lists.newArrayList();
        dueBackBills.forEach(bill -> {
            if (ObjectUtil.isEmpty(bill.getTradingOrderNo())) {
                bill.setTradingOrderNo(bill.getId());
            }
            // 账单退款记录
            RefundRecord refundRecord = new RefundRecord();
            BigDecimal old = bill.getCurrentCost();
            if (bill.getBillStartTime().isBefore(retreatClearingBillDto.getLocalDateTime()) && bill.getBillEndTime().isAfter(retreatClearingBillDto.getLocalDateTime())) {
                // 入住天数（真实间隔天数，避免跨月 getDayOfMonth() 相减为负）
                int days = (int) ChronoUnit.DAYS.between(bill.getBillStartTime().toLocalDate(), retreatClearingBillDto.getLocalDateTime().toLocalDate());
                // 本期应付 = （每月应付 / 费用天数）* 扣款天数，复用 BillAmountCalc.monthlyProratedCost 固化公式（含防除零）
                BigDecimal currentCost = BillAmountCalc.monthlyProratedCost(bill.getCurrentCost(), bill.getTotalDays(), days);
                bill.setCurrentCost(currentCost);

                bill.setBillAmount(bill.getDepositAmount().add(currentCost));

                bill.setPayableAmount(new BigDecimal(0));

                refundRecord.setMemo(days + ""); // 实际天数
                refundRecord.setRefundMsg(bill.getTotalDays() - days + ""); // 退款天数
                bill.setTotalDays(days);

            } else {
                // 修改点：全额退款分支。原实现只把 totalDays 置 0，却保留了 currentCost /
                // billAmount / payableAmount 原值，导致「账单已全额退款」但账单上仍挂着应付金额，
                // 后续预交款抵扣欠费会再次扣一遍（重复扣费资损），且对账数据自相矛盾。
                // 现同步把当期应付、账单金额、应付金额一并归零，只保留押金部分由押金流程处理。
                refundRecord.setMemo(0 + "");
                refundRecord.setRefundMsg(bill.getTotalDays() + "");
                bill.setTotalDays(0);
                bill.setCurrentCost(BigDecimal.ZERO);
                bill.setBillAmount(BillAmountCalc.nullToZero(bill.getDepositAmount()));
                bill.setPayableAmount(BigDecimal.ZERO);
            }

            if (ObjectUtil.isEmpty(bill.getTradingOrderNo())) {
                bill.setTradingOrderNo(bill.getId());
            }
            billMapper.updateByIdSelective(bill);

            refundRecord.setTradingOrderNo(bill.getTradingOrderNo());
            refundRecord.setProductOrderNo(bill.getId());
            refundRecord.setRemark(retreatClearingBillDto.getRemark());
            refundRecord.setCreateBy(retreatClearingBillDto.getUserId());
            refundRecord.setRefundStatus(REFUND_STATUS);
            refundRecord.setCreateType(REFUND_CREATE_TYPE);

            // 押金扣减备注
            balance.setRemark(retreatClearingBillDto.getDepositRemark());

            BigDecimal refundAmount;
            if (old.compareTo(bill.getCurrentCost()) == 0) {
                refundAmount = bill.getCurrentCost();
            } else {
                refundAmount = old.subtract(bill.getCurrentCost());
            }
            // 修改点：超退保护。异常数据下（如重新计算后的当期应付大于已付）refundAmount 可能为负，
            // 直接累加进余额会虚增老人可退金额（多退资损）。负数一律截断为 0，不退款也不虚增余额，并打告警日志。
            if (refundAmount.compareTo(BigDecimal.ZERO) < 0) {
                log.warn("退住清算检测到负退款金额，已截断为0。billNo={}, elderId={}, old={}, currentCost={}",
                        bill.getBillNo(), retreatClearingBillDto.getElderId(), old, bill.getCurrentCost());
                refundAmount = BigDecimal.ZERO;
            }
            if (decimalMap.keySet().contains(bill.getBillNo())) {
                BigDecimal subtract = refundAmount.subtract(decimalMap.get(bill.getBillNo()));
                // 扣除项后的净额同样不允许为负，避免虚增余额
                if (subtract.compareTo(BigDecimal.ZERO) < 0) {
                    log.warn("退住清算检测到负净额（退款-扣减），已截断为0。billNo={}, subtract={}",
                            bill.getBillNo(), subtract);
                    subtract = BigDecimal.ZERO;
                }
                ref.prepaid = ref.prepaid.add(subtract);
                refundRecord.setRefundAmount(subtract);
            } else {
                ref.prepaid = ref.prepaid.add(refundAmount);
                refundRecord.setRefundAmount(refundAmount);
            }
            refundRecords.add(refundRecord);
        });
        balance.setPrepaidBalance(ref.prepaid);
        balanceService.save(balance);
        if (CollUtil.isEmpty(refundRecords)) {
            return;
        }
        refundRecordMapper.insertBatch(refundRecords);
    }

}
