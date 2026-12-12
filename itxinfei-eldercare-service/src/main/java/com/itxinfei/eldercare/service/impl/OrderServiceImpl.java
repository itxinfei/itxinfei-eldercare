
package com.itxinfei.eldercare.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.collection.CollUtil;
import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.dto.BillDto;
import com.itxinfei.eldercare.dto.OrderDto;
import com.itxinfei.eldercare.entity.Bill;
import com.itxinfei.eldercare.entity.Member;
import com.itxinfei.eldercare.entity.NursingTask;
import com.itxinfei.eldercare.entity.Order;
import com.itxinfei.eldercare.enums.BillStatus;
import com.itxinfei.eldercare.enums.OrderStatus;
import com.itxinfei.eldercare.exception.BaseException;
import com.itxinfei.eldercare.handler.wechat.WechatWapPayHandler;
import com.itxinfei.eldercare.mapper.BillMapper;
import com.itxinfei.eldercare.mapper.NursingTaskMapper;
import com.itxinfei.eldercare.mapper.OrderMapper;
import com.itxinfei.eldercare.properties.TradeConfigProperties;
import com.itxinfei.eldercare.security.ElderOwnershipGuard;
import com.itxinfei.eldercare.service.*;
import com.itxinfei.eldercare.utils.CodeUtil;
import com.itxinfei.eldercare.utils.UserThreadLocal;
import com.itxinfei.eldercare.vo.NursingProjectVo;

import java.math.BigDecimal;
import com.itxinfei.eldercare.vo.OrderVo;
import com.itxinfei.eldercare.vo.TradingVo;
import com.itxinfei.eldercare.vo.retreat.ElderVo;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jakarta.annotation.Resource;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 订单服务实现类
 */
@Slf4j
@Service
public class OrderServiceImpl implements OrderService {

    private final OrderMapper orderMapper;

    @Autowired
    public OrderServiceImpl(OrderMapper orderMapper) {
        this.orderMapper = orderMapper;
    }

    @Resource
    private WechatWapPayHandler wechatWapPayHandler;

    @Resource
    private TradeConfigProperties tradeConfigProperties;

    @Resource
    private MemberService memberService;

    @Resource
    private BillService billService;

    @Resource
    private BillMapper billMapper;

    @Resource
    private StringRedisTemplate stringRedisTemplate;

    @Resource
    private NursingTaskService nursingTaskService;

    @Resource
    private NursingProjectService nursingProjectService;

    @Resource
    private ElderService elderService;

    @Resource
    private ElderOwnershipGuard elderOwnershipGuard;

    /**
     * 创建订单
     * @param orderDto 订单dto
     * @return 订单vo
     */
    @Transactional(rollbackFor = Exception.class)
    @Override
    public OrderVo createOrder(OrderDto orderDto) {
        // 修改点：下单前校验「当前登录会员是否是该老人的家属」，防止 IDOR 越权给任意老人下单
        elderOwnershipGuard.assertOwns(orderDto.getElderId());

        ElderVo elderVo = elderService.selectByPrimaryKey(orderDto.getElderId());
        if (elderVo == null) {
            throw new BaseException("老人信息不存在");
        }
        if (elderVo.getStatus() == 3) {
            throw new BaseException("退住中，不可下单");
        }
        if (elderVo.getStatus() == 5) {
            throw new BaseException("已退住，不可下单");
        }

        // 修改点：金额以服务端护理项目目录价为准，强制覆盖前端传入金额，防止价格篡改（0.01元购买高价项目）
        NursingProjectVo nursingProject = nursingProjectService.getById(orderDto.getProjectId());
        if (nursingProject == null) {
            throw new BaseException("护理项目不存在");
        }
        if (nursingProject.getStatus() == null || nursingProject.getStatus() != 1) {
            throw new BaseException("护理项目已停用，不可下单");
        }
        if (nursingProject.getPrice() == null || nursingProject.getPrice().compareTo(BigDecimal.ZERO) <= 0) {
            throw new BaseException("护理项目价格异常，不可下单");
        }

        Order order = BeanUtil.toBean(orderDto, Order.class);
        // 服务端定价：忽略客户端上送的 amount
        order.setAmount(nursingProject.getPrice());
        order.setStatus(OrderStatus.PENDING_PAY.getCode());
        String dd = CodeUtil.generateCode("DD", stringRedisTemplate, 5);
        order.setOrderNo(dd);
        Long userId = UserThreadLocal.getUserId();
        order.setPaymentStatus(1);
        order.setMemberId(userId);
        orderMapper.insert(order);

        TradingVo tradingVo = new TradingVo();
        Member member = memberService.getById(userId);
        if (member == null) {
            throw new BaseException("会员信息不存在");
        }
        tradingVo.setOpenId(member.getOpenId());
        tradingVo.setMemo("服务下单");
        tradingVo.setTradingAmount(order.getAmount());
        tradingVo.setProductOrderNo(order.getId());
        tradingVo.setTradingType("2");
        TradingVo tradingVo1 = wechatWapPayHandler.wapTrading(tradingVo);

        order.setTradingOrderNo(tradingVo1.getTradingOrderNo());
        orderMapper.updateByPrimaryKey(order);

        BillDto billDto = new BillDto();
        billDto.setBillAmount(order.getAmount());
        billDto.setPayableAmount(order.getAmount());
        billDto.setTradingOrderNo(tradingVo1.getTradingOrderNo());
        billDto.setElderId(order.getElderId());
        billDto.setRemark(nursingProject.getName());
        billService.createProjectBill(billDto);

        OrderVo orderVo = BeanUtil.toBean(order, OrderVo.class);
        orderVo.setTradingVo(tradingVo1);
        return orderVo;
    }

    /**
     * 取消订单
     * @param orderId 订单id
     * @param reason 取消原因
     * @param createType
     * @return 订单vo
     */
    /**
     * 修改点：取消订单前校验归属，防止越权操作他人订单（IDOR）。
     */
    @Transactional(rollbackFor = Exception.class)
    @Override
    public OrderVo cancelOrder(Long orderId, String reason, Integer createType) {

        Order order1 = orderMapper.selectByPrimaryKey(orderId);
        if (order1 == null) {
            throw new BaseException("订单不存在");
        }
        assertOwnedByCurrentMember(order1);
        // 修改点：加状态白名单——仅「待支付(PENDING_PAY)」和「待服务(PENDING_DO)」可取消。
        // DONE/CLOSE 均为终态禁止取消；原实现仅拦 CLOSE，已支付订单可被取消但不退款（资损）。
        if (!OrderStatus.PENDING_PAY.getCode().equals(order1.getStatus())
                && !OrderStatus.PENDING_DO.getCode().equals(order1.getStatus())) {
            throw new BaseException("当前订单状态不可取消");
        }

        Order order = new Order();
        order.setId(orderId);
        order.setStatus(OrderStatus.CLOSE.getCode());
        order.setReason(reason);
        order.setPaymentStatus(3);
        order.setCreateType(createType);
        orderMapper.updateByPrimaryKeySelective(order);

        BillDto billDto = new BillDto();
        billDto.setTradingOrderNo(order1.getTradingOrderNo());
        billDto.setTransactionStatus(BillStatus.CLOSE.getOrdinal());
        billService.updateBytradingOrderNoSelective(billDto);

        // 修改点：区分待支付/待服务两种取消路径——
        // PENDING_PAY：未支付，微信关单防继续支付即可；
        // PENDING_DO：已支付，微信关单对已支付单无效，须发起真实退款，并作废已生成的护理任务。
        if (OrderStatus.PENDING_DO.getCode().equals(order1.getStatus())) {
            TradingVo refundVo = new TradingVo();
            refundVo.setProductOrderNo(order1.getId());
            refundVo.setTradingOrderNo(order1.getTradingOrderNo());
            refundVo.setEnterpriseId(tradeConfigProperties.getEnterpriseId());
            wechatWapPayHandler.refundTrading(refundVo);
            // 作废已生成的订单驱动护理任务（taskType=1，relNo=账单号）
            List<Bill> bills = billMapper.selectBytradingOrderNo(
                    Collections.singletonList(order1.getTradingOrderNo()));
            for (Bill bill : bills) {
                NursingTask taskExample = new NursingTask();
                taskExample.setRelNo(bill.getBillNo());
                taskExample.setTaskType((byte) 1);
                nursingTaskMapper.deleteByExample(taskExample);
            }
        } else {
            TradingVo tradingVo = new TradingVo();
            tradingVo.setProductOrderNo(order1.getId());
            tradingVo.setTradingOrderNo(order1.getTradingOrderNo());
            tradingVo.setEnterpriseId(tradeConfigProperties.getEnterpriseId());
            wechatWapPayHandler.closeTrading(tradingVo);
        }
        return BeanUtil.toBean(order1, OrderVo.class);
    }

    @Override
    public void doOrder(String orderNo) {
        orderMapper.updateStatusBycode(OrderStatus.DONE.getCode(), orderNo);
    }

    /**
     * 修改点：完成订单前校验归属，防止越权操作他人订单（IDOR）。
     */
    @Override
    public OrderVo doOrder(Long orderId) {
        Order order = orderMapper.selectByPrimaryKey(orderId);
        if (order == null) {
            throw new BaseException("订单不存在");
        }
        assertOwnedByCurrentMember(order);
        // 修改点：仅「待服务(PENDING_DO)」可完成，防止未支付订单被直接置为完成绕过服务流程
        if (!OrderStatus.PENDING_DO.getCode().equals(order.getStatus())) {
            throw new BaseException("当前订单状态不可执行");
        }
        order.setStatus(OrderStatus.DONE.getCode());
        orderMapper.updateByPrimaryKeySelective(order);
        return BeanUtil.toBean(order, OrderVo.class);
    }
    /**
     * 根据订单id获取订单详情
     * @param orderId 订单id
     * @return 订单vo
     */
    /**
     * 修改点：获取订单详情前校验归属，防止越权查看他人订单（IDOR）。
     */
    @Override
    public OrderVo getOrderById(Long orderId) {
        Order order = orderMapper.selectByPrimaryKey(orderId);
        if (order == null) {
            throw new BaseException("订单不存在");
        }
        assertOwnedByCurrentMember(order);
        return toOrderVo(order);
    }

    /** 把 id 为空的关联对象清成 null，避免 LEFT JOIN 未命中时被误判为存在 */
    private void clearEmptyAssociations(Order order) {
        if (order.getElderVo() != null && order.getElderVo().getId() == null) order.setElderVo(null);
        if (order.getBedVo() != null && order.getBedVo().getId() == null) order.setBedVo(null);
        if (order.getMemberVo() != null && order.getMemberVo().getId() == null) order.setMemberVo(null);
        if (order.getNursingProjectVo() != null && order.getNursingProjectVo().getId() == null) order.setNursingProjectVo(null);
        if (order.getTradingVo() != null && order.getTradingVo().getId() == null) order.setTradingVo(null);
        if (order.getRefundRecordVo() != null && order.getRefundRecordVo().getId() == null) order.setRefundRecordVo(null);
        // 实体字段是单个对象（非 List），按单对象清洗
        if (order.getNursingTaskVo() != null && order.getNursingTaskVo().getId() == null) order.setNursingTaskVo(null);
    }

    private OrderVo toOrderVo(Order order) {
        // 必须先清洗再拷贝：BeanUtil 是引用拷贝，先拷后清会把 vo 里的嵌套一并清空
        clearEmptyAssociations(order);
        return BeanUtil.toBean(order, OrderVo.class);
    }

    @Override
    public Order getById(Long id) {
        return orderMapper.selectByPrimaryKey(id);
    }

    /**
     * 搜索订单
     * @param status 订单状态
     * @param orderNo 订单编号
     * @param elderlyName 老人姓名
     * @param creator 创建人
     * @param startTime 开始时间
     * @param endTime 结束时间
     * @param page 页码
     * @param pageSize 每页数量
     * @return 订单分页vo
     */
    @Override
    public PageResponse<OrderVo> searchOrders(Integer status, String orderNo, String elderlyName, String creator, LocalDateTime startTime, LocalDateTime endTime, Integer page, Integer pageSize) {
        PageHelper.startPage(page, pageSize);
        Long userId = UserThreadLocal.getUserId();
        Page<Order> lists =
                orderMapper.searchOrders(status, orderNo, elderlyName, creator, startTime, endTime, userId);
        // LEFT JOIN 无关联数据时，resultMap 仍会构造出 id 为空的嵌套对象（collection 特性），
        // 这里统一清洗成 null，否则前端「退款」等按 !row.xxxVo 判定的按钮会恒禁用。
        lists.forEach(this::clearEmptyAssociations);
        return PageResponse.of(lists, OrderVo.class);
    }

    @Override
    public List<OrderVo> listByMemberId(Long id) {
        return orderMapper.listByMemberId(id);
    }

    @Override
    public void save(Order order) {
        orderMapper.updateByPrimaryKey(order);
    }

    @Override
    public List<Order> selectByStatus(Integer status) {
        return orderMapper.selectByStatus(status);
    }


    /**
     * 线上支付
     * @param tradingOrderNos 交易号
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void payOrder(List<Long> tradingOrderNos) {
        // 修改点1：只允许「待支付」订单迁移到「待服务」，避免支付轮询把已关闭/已取消订单复活。
        // 修改点2：受影响行数为 0 说明这批交易单已被处理过（回调重复推送），直接返回，
        //         防止重复生成护理任务（重复派单）。
        int updated = orderMapper.batchUpdateByTradingOrderNoSelective(
                tradingOrderNos,
                OrderStatus.PENDING_DO.getCode(),
                Collections.singletonList(OrderStatus.PENDING_PAY.getCode()));
        if (updated == 0) {
            log.info("支付回调无可迁移订单（可能已处理过），跳过护理任务生成。tradingOrderNos={}", tradingOrderNos);
            return;
        }
        //  生成护理任务 创建时间是支付完成时间
        List<Order> orders = orderMapper.selectByTradingOrderNo(tradingOrderNos);
        List<Bill> bills = billMapper.selectBytradingOrderNo(tradingOrderNos);
        Map<Long, String> billMap = bills.stream().collect(Collectors.toMap(Bill::getTradingOrderNo, Bill::getBillNo));
        List<NursingTask> nursingTasks = new ArrayList<>();
        orders.forEach(v -> {
            NursingTask nursingTask = BeanUtil.toBean(v, NursingTask.class);
            nursingTask.setStatus(1);
            nursingTask.setTaskType((byte) 1);
            nursingTask.setRelNo(billMap.get(v.getTradingOrderNo()));
            nursingTask.setEstimatedServerTime(v.getEstimatedArrivalTime());
            nursingTask.setCreateTime(v.getUpdateTime());
            nursingTask.setCreateBy(v.getCreateBy());
            nursingTask.setRemark(v.getRemark());
            nursingTasks.add(nursingTask);
        });
        if (CollUtil.isEmpty(nursingTasks)) {
            return;
        }
        nursingTaskService.batchInsert(nursingTasks);
    }

    @Resource
    private NursingTaskMapper nursingTaskMapper;

    /**
     * 线上退款
     * @param tradingOrderNos 交易号
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void refundOrder(List<Long> tradingOrderNos) {
        // 修改点：只允许「待服务/服务中/已完成」等已支付态订单迁移到「已退款」，
        // 并在受影响行数为 0（退款回调重复推送）时直接返回，保证退款处理幂等。
        int updated = orderMapper.batchUpdateByTradingOrderNoSelective(
                tradingOrderNos,
                OrderStatus.REFUND.getCode(),
                Arrays.asList(OrderStatus.PENDING_DO.getCode(),
                        OrderStatus.DONE.getCode(),
                        OrderStatus.FINISHED.getCode()));
        if (updated == 0) {
            log.info("退款回调无可迁移订单（可能已处理过），跳过护理任务作废。tradingOrderNos={}", tradingOrderNos);
            return;
        }
        List<Bill> bills = billMapper.selectBytradingOrderNo(tradingOrderNos);
        List<String> collect = bills.stream().map(Bill::getBillNo).collect(Collectors.toList());
        if (CollUtil.isNotEmpty(collect)) {
            nursingTaskMapper.updateByBillNoSelective(collect);
        }
    }

    /**
     * 修改点：删除订单前校验归属，防止越权删除他人订单（IDOR）。
     */
    @Override
    public void delete(Long orderId) {
        Order order = orderMapper.selectByPrimaryKey(orderId);
        if (order == null) {
            throw new BaseException("订单不存在");
        }
        assertOwnedByCurrentMember(order);
        orderMapper.deleteByPrimaryKey(orderId);
    }

    /**
     * 校验指定订单是否属于当前登录会员，不属于则抛出越权异常。
     * @param order 订单实体
     */
    private void assertOwnedByCurrentMember(Order order) {
        Long currentUserId = UserThreadLocal.getUserId();
        if (currentUserId != null) {
            // 家属端：必须是订单所属会员
            if (!currentUserId.equals(order.getMemberId())) {
                throw new BaseException("无权操作该订单");
            }
            return;
        }
        // 管理端经 UserTokenIntercept 仅设置 mgtUserId、不设置 C 端 userId；
        // 此处不对管理端调用执行会员归属断言（数据范围由 RBAC/数据权限控制），避免 null.equals 触发 NPE
        if (UserThreadLocal.getMgtUserId() == null) {
            throw new BaseException("无权操作该订单");
        }
    }

    @Override
    public OrderVo createOrderCheck(OrderDto orderDto) {
        // 修改点：下单参数检查同样校验家属归属，防止遍历 elderId 探测老人信息（IDOR）
        elderOwnershipGuard.assertOwns(orderDto.getElderId());
        ElderVo elderVo = elderService.selectByPrimaryKey(orderDto.getElderId());
        if (elderVo == null) {
            throw new BaseException("老人信息不存在");
        }
        if (elderVo.getStatus() == 3) {
            throw new BaseException("退住中，不可下单");
        }
        if (elderVo.getStatus() == 5) {
            throw new BaseException("已退住，不可下单");
        }
        return null;
    }
}

