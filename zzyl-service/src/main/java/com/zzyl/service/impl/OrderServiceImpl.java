
package com.zzyl.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.collection.CollUtil;
import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import com.zzyl.base.PageResponse;
import com.zzyl.dto.BillDto;
import com.zzyl.dto.OrderDto;
import com.zzyl.entity.Bill;
import com.zzyl.entity.Member;
import com.zzyl.entity.NursingTask;
import com.zzyl.entity.Order;
import com.zzyl.enums.BillStatus;
import com.zzyl.enums.OrderStatus;
import com.zzyl.exception.BaseException;
import com.zzyl.handler.wechat.WechatWapPayHandler;
import com.zzyl.mapper.BillMapper;
import com.zzyl.mapper.NursingTaskMapper;
import com.zzyl.mapper.OrderMapper;
import com.zzyl.properties.TradeConfigProperties;
import com.zzyl.security.ElderOwnershipGuard;
import com.zzyl.service.*;
import com.zzyl.utils.CodeUtil;
import com.zzyl.utils.UserThreadLocal;
import com.zzyl.vo.NursingProjectVo;
import com.zzyl.vo.OrderVo;
import com.zzyl.vo.TradingVo;
import com.zzyl.vo.retreat.ElderVo;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.Resource;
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

        Order order = BeanUtil.toBean(orderDto, Order.class);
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
        NursingProjectVo byId = nursingProjectService.getById(order.getProjectId());
        if (byId == null) {
            throw new BaseException("护理项目不存在");
        }
        billDto.setRemark(byId.getName());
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
        if (order1.getStatus().equals(OrderStatus.CLOSE.getCode())) {
            throw new BaseException("订单已关闭");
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

        TradingVo tradingVo = new TradingVo();
        tradingVo.setProductOrderNo(order1.getId());
        tradingVo.setTradingOrderNo(order1.getTradingOrderNo());
        tradingVo.setEnterpriseId(tradeConfigProperties.getEnterpriseId());
        wechatWapPayHandler.closeTrading(tradingVo);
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
        if (!currentUserId.equals(order.getMemberId())) {
            throw new BaseException("无权操作该订单");
        }
    }

    @Override
    public OrderVo createOrderCheck(OrderDto orderDto) {
        ElderVo elderVo = elderService.selectByPrimaryKey(orderDto.getElderId());
        if (elderVo.getStatus() == 3) {
            throw new BaseException("退住中，不可下单");
        }
        if (elderVo.getStatus() == 5) {
            throw new BaseException("已退住，不可下单");
        }
        return null;
    }
}

