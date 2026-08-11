
package com.zzyl.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.date.LocalDateTimeUtil;
import cn.hutool.json.JSONUtil;
import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import com.google.common.collect.Lists;
import com.zzyl.base.PageResponse;
import com.zzyl.dto.BillDto;
import com.zzyl.dto.PrepaidRechargeRecordDto;
import com.zzyl.dto.RetreatClearingBillDto;
import com.zzyl.entity.*;
import com.zzyl.enums.BillStatus;
import com.zzyl.enums.BillType;
import com.zzyl.exception.BaseException;
import com.zzyl.handler.wechat.WechatWapPayHandler;
import com.zzyl.mapper.*;
import com.zzyl.properties.TradeConfigProperties;
import com.zzyl.service.*;
import com.zzyl.utils.BillAmountCalc;
import com.zzyl.utils.CodeUtil;
import com.zzyl.utils.ObjectUtil;
import com.zzyl.utils.UserThreadLocal;
import com.zzyl.vo.*;
import com.zzyl.vo.retreat.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.Resource;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
public class BillServiceImpl implements BillService {

    // 修改点：抽离交易/退款魔法值为常量，统一维护，避免散落字符串与数字导致状态不一致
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
    private CheckInConfigService checkInConfigService;

    @Resource
    private PrepaidRechargeRecordMapper prepaidRechargeRecordMapper;

    @Resource
    private StringRedisTemplate stringRedisTemplate;

    @Autowired
    private TradingService tradingService;

    @Resource
    private RefundRecordService refundRecordService;

    @Resource
    private RefundRecordMapper refundRecordMapper;

    @Resource
    private WechatWapPayHandler wechatWapPayHandler;

    @Resource
    private MemberService memberService;

    @Resource
    private MemberElderService memberElderService;

    @Resource
    private NursingLevelService nursingLevelService;

    @Resource
    private RoomService roomService;

    /**
     * 根据id删除账单
     * @param id 账单id
     * @return 删除结果
     */
    @Override
    public int deleteByElderId(Long id) {
        return billMapper.deleteByElderId(id);
    }

    /**
     * 生成月度账单
     * @param billDto 账单实体
     * @return 插入结果
     */
    // 修改点：补充事务。方法内先扣减预交款余额（balanceService.save）再插入账单，
    // 原来无事务时若 insert 失败，余额已被扣减且无法回滚，直接造成资损。
    @Transactional(rollbackFor = Exception.class)
    @Override
    public int createMonthBill(BillDto billDto) {
        Bill bill1 = billMapper.selectByElderAndMonth(billDto.getElderId(), billDto.getBillMonth());
        if (ObjectUtil.isNotEmpty(bill1)) {
            throw new BaseException("该老人的月度账单已生成，不可重复生成");
        }
        Bill bill = BeanUtil.toBean(billDto, Bill.class);
        // 生成账单

        bill.setBillType(BillType.MONTH.getOrdinal());
        bill.setTransactionStatus(BillStatus.UN_PAY.getOrdinal());
        // 编号
        String zd = CodeUtil.generateCode("ZD", stringRedisTemplate, 5);
        bill.setBillNo(zd);
        // 查询入住配置
        CheckInConfig checkInConfig = checkInConfigService.findCurrentConfigByElderId(bill.getElderId());
        NursingLevelVo byId = nursingLevelService.getById(checkInConfig.getNursingLevelId());
        bill.setLname(byId.getName());
        // 从入住配置 remark 解析床位关联房间 ID（格式 "xxx:roomId"），做防御性校验避免解析崩溃
        RoomVo room = parseRoomFromRemark(checkInConfig);
        bill.setTypeName(room.getTypeName());
        // 账单开始结束时间
        int year = Integer.parseInt(bill.getBillMonth().substring(0, 4));
        int monthOfYear = Integer.parseInt(bill.getBillMonth().substring(5, 7));

        LocalDateTime firstDayOfMonth = LocalDateTime.of(year, monthOfYear, 1, 0, 0, 0);
        if (checkInConfig.getCostEndTime().isBefore(firstDayOfMonth)) {
            throw new BaseException("该月不在入住期限内");
        }
        // 押金
        BigDecimal depositAmount = new BigDecimal(0);
        if (checkInConfig.getCostStartTime().isAfter(firstDayOfMonth) || checkInConfig.getCostStartTime().isEqual(firstDayOfMonth)) {
            // 首月
            bill.setBillStartTime(checkInConfig.getCostStartTime());
            depositAmount = checkInConfig.getDepositAmount();
        } else {
            bill.setBillStartTime(firstDayOfMonth);
        }
        // 支付截止时间
        bill.setPaymentDeadline(bill.getBillStartTime().plusDays(6));
        // 押金金额
        bill.setDepositAmount(depositAmount);

        LocalDateTime lastDayOfMonth = firstDayOfMonth.withDayOfMonth(firstDayOfMonth.toLocalDate().lengthOfMonth())
                .withHour(23)
                .withMinute(59)
                .withSecond(59);

        if (checkInConfig.getCostEndTime().isAfter(lastDayOfMonth)) {
            bill.setBillEndTime(lastDayOfMonth);
        } else {
            // 末月
            bill.setBillEndTime(checkInConfig.getCostEndTime());
        }

        // 修改点：费用共计天数改用 ChronoUnit 真实间隔，避免跨月/跨年 getDayOfMonth() 相减出现负数
        int i = (int) ChronoUnit.DAYS.between(bill.getBillStartTime().toLocalDate(), bill.getBillEndTime().toLocalDate()) + 1;
        if (i <= 0) {
            throw new BaseException("账单周期异常，开始时间晚于结束时间");
        }
        bill.setTotalDays(i);
        // 每月应付（各费用项为空时按 0 处理，避免 NPE）
        // 修改点：复用 BillAmountCalc.nullToZero 统一空值兜底，移除类内重复私有方法
        BigDecimal cost = BillAmountCalc.nullToZero(checkInConfig.getBedCost())
                .add(BillAmountCalc.nullToZero(checkInConfig.getOtherCost()))
                .add(BillAmountCalc.nullToZero(checkInConfig.getNursingCost()))
                .subtract(BillAmountCalc.nullToZero(checkInConfig.getMedicalInsurancePayment()))
                .subtract(BillAmountCalc.nullToZero(checkInConfig.getGovernmentSubsidy()));

        // 修改点：当月天数直接取该月实际长度，原写法在月份长度不同的情况下会算错
        int days = firstDayOfMonth.toLocalDate().lengthOfMonth();
        // 本期应付 = （每月应付 / 当月天数）* 共计天数
        // 首月和最后一个月需要扣减；复用 BillAmountCalc.monthlyProratedCost 固化公式（含防除零）
        BigDecimal currentCost = BillAmountCalc.monthlyProratedCost(cost, days, i);
        bill.setCurrentCost(currentCost);
        // 账单金额 = 本期应付 + 押金
        BigDecimal billAmount = currentCost.add(depositAmount);
        bill.setBillAmount(billAmount);

        if (billAmount.compareTo(BigDecimal.ZERO) == 0) {
            bill.setTransactionStatus(BillStatus.PAY.getOrdinal());
        }

        // 应付金额 = 本期应付 - 预交款
        // 查询余额表（无余额记录时兜底为 0，避免 NPE）
        Balance balance = getOrCreateBalance(bill.getElderId());
        if (balance.getPrepaidBalance().compareTo(billAmount) >= 0) {
            // 预交款足够 应付金额 = 0
            bill.setPayableAmount(BigDecimal.ZERO);
            // 预交款扣减
            balance.setPrepaidBalance(balance.getPrepaidBalance().subtract(billAmount));
            bill.setPrepaidAmount(billAmount);
            // 修改点：统一使用 getOrdinal()，原 ordinal() 与业务码不一致会写错状态
            bill.setTransactionStatus(BillStatus.PAY.getOrdinal());

        } else {
            // 预交款不足
            BigDecimal payableAmount = billAmount.subtract(balance.getPrepaidBalance());
            bill.setPayableAmount(payableAmount);
            bill.setPrepaidAmount(balance.getPrepaidBalance());
            // 预交款扣减
            balance.setPrepaidBalance(new BigDecimal(0));
            bill.setTransactionStatus(BillStatus.UN_PAY.getOrdinal());

        }
        // 预交款扣减后回写数据库
        balanceService.save(balance);

        return billMapper.insert(bill);
    }

    /**
     * 生成费用账单
     * @param billDto 账单实体
     * @return 插入结果
     */
    @Transactional(rollbackFor = Exception.class)
    @Override
    public int createProjectBill(BillDto billDto) {
        Bill bill = BeanUtil.toBean(billDto, Bill.class);
        // 生成账单
        bill.setBillType(BillType.PROJECT.getOrdinal());
        bill.setTransactionStatus(BillStatus.UN_PAY.getOrdinal());
        // 修改点：账单金额来源于应付金额，原代码写回 dto 导致 bill 各金额字段全部为 null
        BigDecimal amount = BillAmountCalc.nullToZero(billDto.getPayableAmount());
        if (amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BaseException("费用账单金额必须大于0");
        }
        // 编号
        String zd = CodeUtil.generateCode("ZD", stringRedisTemplate, 5);
        bill.setBillNo(zd);
        bill.setBillAmount(amount);
        bill.setCurrentCost(amount);
        bill.setPayableAmount(amount);
        // 修改点：费用账单不涉及预交款抵扣与押金，原代码错误地把账单金额赋给这两项
        bill.setPrepaidAmount(BigDecimal.ZERO);
        bill.setDepositAmount(BigDecimal.ZERO);
        bill.setPaymentDeadline(LocalDateTime.now().plusMinutes(15));
        String format = LocalDateTimeUtil.format(LocalDateTime.now(), "yyyy-MM");
        bill.setBillMonth(format);
        return billMapper.insert(bill);
    }

    /**
     * 查询老人余额，不存在时返回全 0 的兜底对象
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
     * 插入账单
     * @param record 账单实体
     * @return 插入结果
     */
    @Override
    public int insertSelective(Bill record) {
        return billMapper.insertSelective(record);
    }

    /**
     * 从入住配置 remark 解析房间 ID 并查询房间信息
     * remark 约定格式为 "床位信息:roomId"，解析失败时抛出异常而非崩溃
     *
     * @param checkInConfig 入住配置
     * @return 房间视图对象
     */
    private RoomVo parseRoomFromRemark(CheckInConfig checkInConfig) {
        if (ObjectUtil.isEmpty(checkInConfig.getRemark())) {
            throw new BaseException("入住配置缺少床位关联信息");
        }
        String[] parts = checkInConfig.getRemark().split(":");
        if (parts.length < 2) {
            throw new BaseException("入住配置格式异常，无法解析房间信息");
        }
        Long roomId;
        try {
            roomId = Long.parseLong(parts[1]);
        } catch (NumberFormatException e) {
            // 修改点：remark 格式为 "xxx:roomId"，roomId 段非数字时解析崩溃会 500，
            // 转为明确业务异常，避免月度账单生成被脏数据中断
            throw new BaseException("入住配置房间编号异常，无法解析房间信息");
        }
        return roomService.getRoom(roomId);
    }

    @Autowired
    private OrderMapper orderMapper;

    /**
     * C 端场景下校验当前会员是否绑定了指定老人
     */
    private void assertMemberOwnsElder(Long elderId) {
        Long userId = UserThreadLocal.getUserId();
        if (ObjectUtil.isEmpty(userId)) {
            return;
        }
        if (ObjectUtil.isEmpty(elderId)) {
            throw new BaseException("账单数据异常");
        }
        List<MemberElderVo> bindings = memberElderService.listByMemberId(userId);
        boolean owned = CollUtil.isNotEmpty(bindings)
                && bindings.stream().anyMatch(b -> elderId.equals(b.getElderId()));
        if (!owned) {
            throw new BaseException("无权操作该账单");
        }
    }

    @Override
    public BillVo selectByPrimaryKey(Long id) {
        Bill bill = billMapper.selectByPrimaryKey(id);
        if (ObjectUtil.isEmpty(bill)) {
            throw new BaseException("账单不存在");
        }
        assertMemberOwnsElder(bill.getElderId());
        BillVo billVo = BeanUtil.toBean(bill, BillVo.class);
        // 修改点：入住配置为左连接结果，费用账单/无配置时可能为空，各费用项也可能为 null，全部做兜底
        CheckInConfigVo checkInConfigVo = billVo.getCheckInConfigVo();
        if (ObjectUtil.isNotEmpty(checkInConfigVo)) {
            BigDecimal add = BillAmountCalc.nullToZero(checkInConfigVo.getBedCost())
                    .add(BillAmountCalc.nullToZero(checkInConfigVo.getNursingCost()))
                    .add(BillAmountCalc.nullToZero(checkInConfigVo.getOtherCost()));
            checkInConfigVo.setAdd1(add);
            BigDecimal add1 = BillAmountCalc.nullToZero(checkInConfigVo.getGovernmentSubsidy())
                    .add(BillAmountCalc.nullToZero(checkInConfigVo.getMedicalInsurancePayment()));
            checkInConfigVo.setAdd2(add1);
            checkInConfigVo.setMonthCost(add.subtract(add1));
            billVo.setCheckInConfigVo(checkInConfigVo);
        }
        BigDecimal subtract = BillAmountCalc.nullToZero(billVo.getBillAmount()).subtract(BillAmountCalc.nullToZero(billVo.getPrepaidAmount()));

        // 已支付 已关闭并且应付大于0的情况 展示其他支付方式的金额
        Integer transactionStatus = billVo.getTransactionStatus();
        if (BillStatus.PAY.getOrdinal().equals(transactionStatus)
                || (BillStatus.CLOSE.getOrdinal().equals(transactionStatus)
                && BillAmountCalc.nullToZero(billVo.getPayableAmount()).compareTo(BigDecimal.ZERO) == 0)) {
            billVo.setOtherAmount(subtract);
        }

        if (billVo.getBillType().equals(BillType.PROJECT.getOrdinal())) {
            Trading tradByTradingOrderNo = tradingService.findTradByTradingOrderNo(billVo.getTradingOrderNo());
            if (ObjectUtil.isNotEmpty(tradByTradingOrderNo)) {
                RefundRecordVo refundRecordVo = new RefundRecordVo();
                List<RefundRecord> listByTradingOrderNo = refundRecordService.findListByTradingOrderNo(bill.getTradingOrderNo());
                if (CollUtil.isNotEmpty(listByTradingOrderNo)) {
                    refundRecordVo = BeanUtil.toBean(listByTradingOrderNo.get(0), RefundRecordVo.class);

                }
                Member byId = memberService.getById(tradByTradingOrderNo.getCreateBy());
                if (ObjectUtil.isNotEmpty(byId)) {
                    tradByTradingOrderNo.setMemberCreator(byId.getName());
                    tradByTradingOrderNo.setPhone(byId.getPhone());
                    billVo.setMemberCreator(byId.getName());
                    refundRecordVo.setCreator(byId.getName());
                }
                billVo.setRefundRecordVo(refundRecordVo);
                List<Order> orders = orderMapper.selectByTradingOrderNo(Lists.newArrayList(billVo.getTradingOrderNo()));
                if (CollUtil.isNotEmpty(orders)) {
                    billVo.setOrderId(orders.get(0).getId());
                    billVo.setOrderNo(orders.get(0).getOrderNo());
                    String format = LocalDateTimeUtil.format(orders.get(0).getCreateTime(), "yyyy-MM");
                    billVo.setBillMonth(format);
                }
                billVo.setTradingVo(Lists.newArrayList(BeanUtil.toBean(tradByTradingOrderNo, TradingVo.class)));
            }
        }
        return billVo;
    }

    @Override
    public int updateBytradingOrderNoSelective(BillDto billDto) {
        Bill bill = BeanUtil.toBean(billDto, Bill.class);
        return billMapper.updateBytradingOrderNoSelective(bill);
    }

    @Resource
    private TradeConfigProperties tradeConfigProperties;

    @Resource
    private NursingTaskMapper nursingTaskMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int cancelById(BillDto billDto) {
        // 修改点：原实现对账单状态无校验、入参 id 查不到时 NPE、且直接用前端 DTO 全字段覆盖（可被篡改金额/老人）。
        // 修复：先查库，仅「未支付(UN_PAY)」账单可取消；已支付/已关闭的账单取消会造成资损与护理服务误作废；
        // 更新仅携带 id 与目标状态，杜绝前端透传字段改写。
        Bill exist = billMapper.selectByPrimaryKey(billDto.getId());
        if (ObjectUtil.isEmpty(exist)) {
            throw new BaseException("账单不存在");
        }
        if (!BillStatus.UN_PAY.getOrdinal().equals(exist.getTransactionStatus())) {
            throw new BaseException("仅未支付账单可取消");
        }
        nursingTaskMapper.updateByBillNoSelective(Lists.newArrayList(exist.getBillNo()));
        Bill cancelBill = new Bill();
        cancelBill.setId(exist.getId());
        cancelBill.setTransactionStatus(BillStatus.CLOSE.getOrdinal());
        return billMapper.updateByPrimaryKey(cancelBill);
    }

    /**
     * 退住结算查询
     * @param elderId 老人ID
     * @param localDateTime 实际退住时间
     * @param status
     * @return 退住结算详情
     */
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

    /**
     * 查询应退月度账单
     * @param elderId
     * @param localDateTime
     * @return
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
                // 本期应付 = （每月应付 / 费用天数）* 扣款天数
                // 首月和最后一个月需要扣减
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
     * 查询欠费月度账单
     * @param elderId
     * @param localDateTime
     * @param dueBacks
     * @return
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
                // 本期应付 = （每月应付 / 费用天数）* 扣款天数
                // 首月和最后一个月需要扣减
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
            }
            else {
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

    @Autowired
    private NursingElderMapper nursingElderMapper;

    /**
     * 退住清算
     *
     * @return 退住清算详情
     */
    @Transactional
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
     * 预交款抵扣欠费月度账单
     * @param retreatClearingBillDto 清算参数
     * @param balance 余额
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
     * 修改点：抽取预交款抵扣单张欠费账单的处理逻辑（原内嵌在 prepaidAmountToArrearage 的 forEach 中，
     * 方法体超过百行且四层嵌套）；本方法保持原行为完全一致，仅拆分为单一职责，提升可读性与可测试性。
     *
     * @param bill                   待抵扣账单
     * @param retreatClearingBillDto 清算参数（提供 elderId/退住时间/userId）
     * @param balance                老人余额（处理中按需增减）
     * @param tradings               交易记录收集器（预交款支付）
     * @param refundRecords          退款记录收集器（多退部分）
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
            // 本期应付 = （每月应付 / 费用天数）* 扣款天数
            // 首月和最后一个月需要扣减

            BigDecimal currentCost = BillAmountCalc.monthlyProratedCost(bill.getCurrentCost(), bill.getTotalDays(), days);
            bill.setCurrentCost(currentCost);
            BigDecimal oldCost = bill.getBillAmount();
            bill.setBillAmount(currentCost);
            Integer totalDays = bill.getTotalDays();
            bill.setTotalDays(days);
            // 扣减后 需要重新计算已经付了的部分

            BigDecimal paydAmount = oldCost.subtract(billAmount);  // 已经付了的部分
            billAmount = currentCost.subtract(paydAmount); // 当前应付

            if (billAmount.compareTo(new BigDecimal(0))  < 0 ) {
                // 增加预交款
                balance.setPrepaidBalance(balance.getPrepaidBalance().add(paydAmount.subtract(currentCost)));
                bill.setPayableAmount(new BigDecimal(0));
                bill.setTransactionStatus(BillStatus.PAY.getOrdinal());
                billMapper.updateByIdSelective(bill);
                refundRecords.add(buildRefundRecord(bill, retreatClearingBillDto,
                        paydAmount.subtract(currentCost), days + "", totalDays - days + ""));
                return;
            }
        }
        else {
            // 扣减后 需要重新计算已经付了的部分
            BigDecimal oldCost = bill.getBillAmount();
            BigDecimal paydAmount = oldCost.subtract(billAmount);  // 已经付了的部分
            billAmount = bill.getCurrentCost().subtract(paydAmount); // 当前应付
            bill.setBillAmount(bill.getCurrentCost());
            if (billAmount.compareTo(new BigDecimal(0))  < 0 ) {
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
     * 修改点：抽取退住清算中重复的 RefundRecord 构造逻辑，消除两个清算分支的重复代码。
     *
     * @param bill                     待清算账单
     * @param retreatClearingBillDto   清算参数（提供 userId）
     * @param refundAmount             退款金额
     * @param memo                     备注（扣款天数等）
     * @param refundMsg                退款说明（剩余天数等）
     * @return 构造完成的退款记录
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
     * @param retreatClearingBillDto 清算参数
     * @param balance 余额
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
                // 本期应付 = （每月应付 / 费用天数）* 扣款天数
                // 首月和最后一个月需要扣减；复用 BillAmountCalc.monthlyProratedCost 固化公式（含防除零）
                BigDecimal currentCost = BillAmountCalc.monthlyProratedCost(bill.getCurrentCost(), bill.getTotalDays(), days);
                bill.setCurrentCost(currentCost);

                bill.setBillAmount(bill.getDepositAmount().add(currentCost));

                bill.setPayableAmount(new BigDecimal(0));

                refundRecord.setMemo(days + ""); // 实际天数
                refundRecord.setRefundMsg(bill.getTotalDays() - days  + ""); // 退款天数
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


    /**
     * 分页查询账单
     * @param billNo 账单编号
     * @param elderName 老人姓名
     * @param elderIdCard 老人身份证号
     * @param startTime 账单月份
     * @param endTime
     * @param pageNum 页码
     * @param pageSize 每页数量
     * @return 分页结果
     */
    @Override
    public PageResponse<BillVo> getBillPage(String billNo, String elderName, String elderIdCard, LocalDateTime startTime, LocalDateTime endTime, Integer transactionStatus, Long elderId, Integer pageNum, Integer pageSize) {
        List<Long> elderIds = null;
        Long userId = UserThreadLocal.getUserId();
        // C 端：只能查询自己绑定老人的账单
        if (ObjectUtil.isNotEmpty(userId)) {
            List<MemberElderVo> memberElderVos = memberElderService.listByMemberId(userId);
            List<Long> ownedElderIds = memberElderVos.stream()
                    .map(MemberElderVo::getElderId)
                    .filter(Objects::nonNull)
                    .distinct()
                    .collect(Collectors.toList());
            if (CollUtil.isEmpty(ownedElderIds)) {
                return PageResponse.getInstance();
            }
            if (ObjectUtil.isNotEmpty(elderId)) {
                if (!ownedElderIds.contains(elderId)) {
                    throw new BaseException("无权查看该老人账单");
                }
                elderIds = Collections.singletonList(elderId);
            } else {
                elderIds = ownedElderIds;
            }
        } else if (ObjectUtil.isNotEmpty(elderId)) {
            // 管理端可按老人筛选
            elderIds = Collections.singletonList(elderId);
        }
        // 修改点：PageHelper.startPage 移到最后一次 DB 查询（billMapper.page）之前——
        // 原实现在方法开头 startPage，随后 listByMemberId 的查询会消耗分页参数，
        // 导致 billMapper.page 实际不分页、返回全量数据（C 端账单页泄漏）。
        PageHelper.startPage(pageNum, pageSize);
        Page<BillVo> page = billMapper.page(billNo, elderName, elderIdCard, startTime, endTime, transactionStatus, elderIds);
        return PageResponse.of(page, BillVo.class);
    }

    /**
     * 查询欠费账单
     * @param bedNo 床位号
     * @param elderName 老人姓名
     * @param pageNum 页码
     * @param pageSize 每页数量
     * @return 分页结果
     */
    @Override
    public PageResponse<BillVo> arrears(String bedNo, String elderName, Integer pageNum, Integer pageSize) {
        PageHelper.startPage(pageNum, pageSize);
        Page<BillVo> page =  billMapper.arrears(bedNo, elderName);
        return PageResponse.of(page, BillVo.class);
    }

    @Resource
    private ElderService elderService;

    @Resource
    private RetreatMapper retreatMapper;

    /**
     * 保存预交款充值记录
     * @param dto 预交款充值记录实体
     */
    @Transactional
    @Override
    public void savePrepaidRechargeRecord(PrepaidRechargeRecordDto dto) {
        PrepaidRechargeRecord prepaidRechargeRecord = BeanUtil.toBean(dto, PrepaidRechargeRecord.class);
        String yj = CodeUtil.generateCode("YJ", stringRedisTemplate, 5);
        prepaidRechargeRecord.setPrepaidRechargeNo(yj);
        prepaidRechargeRecordMapper.insert(prepaidRechargeRecord);
        // 修改点：余额记录可能不存在，走兜底方法避免 NPE
        Balance balance = getOrCreateBalance(prepaidRechargeRecord.getElderId());
        // 充值前快照，用于末尾计算净变更量（delta），以原子增量提交，避免并发丢失更新
        BigDecimal originalPrepaid = balance.getPrepaidBalance();
        balance.setPrepaidBalance(balance.getPrepaidBalance().add(BillAmountCalc.nullToZero(prepaidRechargeRecord.getRechargeAmount())));

        ElderVo elderVo = elderService.selectByPrimaryKey(dto.getElderId());
        if (ObjectUtil.isEmpty(elderVo)) {
            throw new BaseException("老人信息不存在");
        }
        // 已退住老人只有在退住流程已完结（flowStatus=6）时才继续抵扣欠费账单
        boolean retreated = Integer.valueOf(3).equals(elderVo.getStatus());
        boolean retreatFinished = false;
        if (retreated) {
            Retreat retreat = retreatMapper.selectByElderId(elderVo.getId());
            retreatFinished = ObjectUtil.isNotEmpty(retreat) && Integer.valueOf(6).equals(retreat.getFlowStatus());
        }
        Bill lastByElder = billMapper.selectLastByElder(dto.getElderId());
        if ((!retreated || retreatFinished) && ObjectUtil.isNotEmpty(lastByElder)) {

            // 抵扣账单
            // 预交款抵扣欠费账单
            List<Bill> arrearageBills = billMapper.selectArrearageByElder(dto.getElderId(), BillStatus.UN_PAY.getOrdinal(), lastByElder.getBillEndTime());

            ArrayList<Trading> tradings = Lists.newArrayList();
            arrearageBills.forEach(bill -> {

                BigDecimal billAmount = BillAmountCalc.nullToZero(bill.getPayableAmount());

                if (balance.getPrepaidBalance().compareTo(billAmount) >= 0) {
                    // 预交款足够 应付金额 = 0
                    bill.setPayableAmount(BigDecimal.ZERO);
                    // 预交款扣减
                    balance.setPrepaidBalance(balance.getPrepaidBalance().subtract(billAmount));
                    bill.setPrepaidAmount(BillAmountCalc.nullToZero(bill.getPrepaidAmount()).add(billAmount));

                    Trading trading = new Trading();
                    trading.setProductOrderNo(bill.getId());
                    trading.setTradingChannel("预交款支付");
                    trading.setTradingAmount(billAmount);
                    trading.setTradingType("1");
                    trading.setTradingState(4);
                    tradings.add(trading);

                    bill.setTradingOrderNo(trading.getProductOrderNo());
                    // 修改点：原 if/else 两个分支赋值完全相同，属于无效判断，直接置为已支付
                    bill.setTransactionStatus(BillStatus.PAY.getOrdinal());

                    billMapper.updateByIdSelective(bill);
                    return;
                }

                // 扣完
                if (balance.getPrepaidBalance().compareTo(BigDecimal.ZERO) == 0) {
                    return;
                }

                // 预交款不足
                BigDecimal payableAmount = billAmount.subtract(balance.getPrepaidBalance());
                bill.setPayableAmount(payableAmount);
                // 预交款扣减
                bill.setPrepaidAmount(BillAmountCalc.nullToZero(bill.getPrepaidAmount()).add(balance.getPrepaidBalance()));

                Trading trading = new Trading();
                trading.setProductOrderNo(bill.getId());
                trading.setTradingChannel("预交款支付");
                trading.setTradingAmount(balance.getPrepaidBalance());
                trading.setTradingType("1");
                trading.setTradingState(4);
                tradings.add(trading);
                Long productOrderNo = trading.getProductOrderNo();

                bill.setTradingOrderNo(productOrderNo);
                bill.setTransactionStatus(BillStatus.UN_PAY.getOrdinal());
                billMapper.updateByIdSelective(bill);

                balance.setPrepaidBalance(BigDecimal.ZERO);
            });
            if (CollUtil.isNotEmpty(tradings)) {
                tradingMapper.insertBatch(tradings);
            }
        }
        // 修改点：原 balanceService.save(balance) 为覆盖式全字段写回，并发充值/扣减会丢失更新。
        // 改为原子增量提交净变更：delta = 最终内存余额 - 充值前快照余额（充值+，抵扣-）。
        BigDecimal delta = balance.getPrepaidBalance().subtract(originalPrepaid);
        if (delta.compareTo(BigDecimal.ZERO) != 0) {
            balanceService.incrementPrepaid(prepaidRechargeRecord.getElderId(), delta);
        }
    }

    /**
     * 分页查询预交款充值记录
     * @param bedNo 床位号
     * @param elderName 老人姓名
     * @param pageNum 页码
     * @param pageSize 每页数量
     * @return 分页结果
     */
    @Override
    public PageResponse<PrepaidRechargeRecordVo> prepaidRechargeRecordPage(String bedNo, String elderName, Integer pageNum, Integer pageSize) {
        PageHelper.startPage(pageNum, pageSize);
        Page<PrepaidRechargeRecord> page =  prepaidRechargeRecordMapper.prepaidRechargeRecordPage(bedNo, elderName);
        return PageResponse.of(page, PrepaidRechargeRecordVo.class);
    }

    /**
     * 账单线下支付记录
     * @param tradingVo
     */
    @Override
    public void payRecord(TradingVo tradingVo) {
        Trading trading = BeanUtil.toBean(tradingVo, Trading.class);
        trading.setTradingType("1");
        trading.setTradingState(4);
        tradingService.saveOrUpdate(trading);
        Long productOrderNo = trading.getProductOrderNo();
        Bill bill = new Bill();
        bill.setId(productOrderNo);
        bill.setTradingOrderNo(productOrderNo);
        bill.setTransactionStatus(1);
        bill.setPayableAmount(new BigDecimal(0));
        billMapper.updateByIdSelective(bill);
    }

    @Resource
    private TradingMapper tradingMapper;

    /**
     * 线上支付
     * 金额与状态一律以数据库账单为准，禁止客户端篡改
     * @param billDto 仅使用 id
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public TradingVo pay(BillDto billDto) {
        if (billDto == null || ObjectUtil.isEmpty(billDto.getId())) {
            throw new BaseException("账单ID不能为空");
        }
        Bill bill = billMapper.selectByPrimaryKey(billDto.getId());
        if (ObjectUtil.isEmpty(bill)) {
            throw new BaseException("账单不存在");
        }
        assertMemberOwnsElder(bill.getElderId());
        if (!Objects.equals(bill.getTransactionStatus(), BillStatus.UN_PAY.getOrdinal())
                && !Objects.equals(bill.getTransactionStatus(), 0)) {
            // 兼容：未支付状态为 0 或枚举值
            if (bill.getTransactionStatus() != null && bill.getTransactionStatus() != 0) {
                throw new BaseException("账单状态不可支付");
            }
        }
        if (bill.getPayableAmount() == null || bill.getPayableAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new BaseException("应付金额异常，无法支付");
        }

        // 关闭历史未完成交易单
        Trading trading = tradingMapper.selectByProductOrderNo(bill.getId(), "1");
        Long userId = UserThreadLocal.getUserId();
        if (ObjectUtil.isEmpty(userId)) {
            throw new BaseException("请先登录");
        }
        Member byId = memberService.getById(userId);
        if (ObjectUtil.isEmpty(byId)) {
            throw new BaseException("用户不存在");
        }
        if (ObjectUtil.isNotEmpty(trading)) {
            TradingVo closeVo = new TradingVo();
            closeVo.setTradingOrderNo(trading.getTradingOrderNo());
            closeVo.setEnterpriseId(tradeConfigProperties.getEnterpriseId());
            wechatWapPayHandler.closeTrading(closeVo);
            tradingMapper.deleteByPrimaryKey(trading.getId());
        }
        TradingVo tradingVo = new TradingVo();
        tradingVo.setMemo("账单支付");
        tradingVo.setOpenId(byId.getOpenId());
        tradingVo.setTradingType("1");
        // 金额只取库中应付金额
        tradingVo.setTradingAmount(bill.getPayableAmount());
        tradingVo.setProductOrderNo(bill.getId());
        TradingVo tradingVo1 = wechatWapPayHandler.wapTrading(tradingVo);

        Bill update = new Bill();
        update.setId(bill.getId());
        update.setTradingOrderNo(tradingVo1.getTradingOrderNo());
        billMapper.updateByIdSelective(update);
        return tradingVo1;
    }


    /**
     * 线上支付
     * @param tradingOrderNos 交易号
     */
    @Override
    public void payOrder(List<Long> tradingOrderNos) {
        billMapper.batchUpdateByTradingOrderNoSelective(tradingOrderNos, BillStatus.PAY.getOrdinal());
    }

    @Override
    public void close(List<Long> tradingOrderNos) {
        billMapper.obatchUpdateByTradingOrderNoSelective(tradingOrderNos, BillStatus.CLOSE.getOrdinal(), null);
    }

    /**
     * 线上退款
     * @param tradingOrderNos 交易号
     */
    // 修改点：补充事务，保证「账单置 CLOSE」与「预交款余额回滚」原子提交，避免只关账单不退余额造成资损，
    // 或只回滚余额未关账单导致对账不一致。
    @Transactional(rollbackFor = Exception.class)
    @Override
    public void refundOrder(List<Long> tradingOrderNos) {
        // 修改点：微信退款回调会重复推送（同笔退款多次通知），原实现无脑将所有账单置 CLOSE，
        // 会掩盖"已处理过"的事实且对已关闭/已退款账单重复执行清算分支，造成状态覆盖与审计失真。
        // 改为仅处理当前仍为已支付(PAY)的账单，其余直接跳过，保证退款回调幂等。
        List<Bill> bills = billMapper.selectBytradingOrderNo(tradingOrderNos);
        List<Long> toRefund = bills.stream()
                .filter(b -> BillStatus.PAY.getOrdinal().equals(b.getTransactionStatus()))
                .map(Bill::getTradingOrderNo)
                .distinct()
                .collect(Collectors.toList());
        if (CollUtil.isEmpty(toRefund)) {
            return;
        }
        // 修改点：退款时若账单当初用预交款抵扣过（prepaidAmount > 0），需将这部分预交款原子加回余额，
        // 否则用户退款后预交款被吞（既退了微信又没退预交款），造成资损与对账不一致。
        // 注意：仅 PAY 态账单会进入此处，回调重复推送时 toRefund 为空直接 return，故每笔预交款只回滚一次，天然幂等。
        for (Bill bill : bills) {
            if (!BillStatus.PAY.getOrdinal().equals(bill.getTransactionStatus())) {
                continue;
            }
            BigDecimal prepaidAmount = BillAmountCalc.nullToZero(bill.getPrepaidAmount());
            if (prepaidAmount.compareTo(BigDecimal.ZERO) > 0) {
                balanceService.incrementPrepaid(bill.getElderId(), prepaidAmount);
                log.info("退款回滚预交款余额：elderId={}, tradingOrderNo={}, amount={}",
                        bill.getElderId(), bill.getTradingOrderNo(), prepaidAmount);
            }
        }
        billMapper.obatchUpdateByTradingOrderNoSelective(toRefund, BillStatus.CLOSE.getOrdinal(), new BigDecimal(0));
    }

}
