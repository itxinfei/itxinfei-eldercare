package com.zzyl.controller;

import cn.hutool.core.date.LocalDateTimeUtil;
import com.github.xiaoymin.knife4j.annotations.ApiOperationSupport;
import com.zzyl.base.PageResponse;
import com.zzyl.base.ResponseResult;
import com.zzyl.constant.TradingCacheConstant;
import com.zzyl.enums.TradingEnum;
import com.zzyl.exception.BaseException;
import com.zzyl.exception.ProjectException;
import com.zzyl.handler.CommonPayHandler;
import com.zzyl.mapper.OrderMapper;
import com.zzyl.service.OrderService;
import com.zzyl.utils.DataScopeAuthHelper;
import com.zzyl.utils.ExceptionsUtil;
import com.zzyl.utils.ObjectUtil;
import com.zzyl.utils.UserThreadLocal;
import com.zzyl.vo.OrderVo;
import com.zzyl.vo.TradingVo;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiImplicitParam;
import io.swagger.annotations.ApiOperation;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.validation.annotation.Validated;

import javax.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.concurrent.TimeUnit;

@Slf4j
@Api(tags = "订单管理")
@RestController
@RequestMapping("/orders")
@Validated
public class OrderController {

    private final OrderService orderService;

    private final OrderMapper orderMapper;

    private final DataScopeAuthHelper dataScopeAuthHelper;

    @Autowired
    CommonPayHandler wechatCommonPayHandler;

    @Autowired
    RedissonClient redissonClient;

    @Autowired
    public OrderController(OrderService orderService, OrderMapper orderMapper, DataScopeAuthHelper dataScopeAuthHelper) {
        this.orderService = orderService;
        this.orderMapper = orderMapper;
        this.dataScopeAuthHelper = dataScopeAuthHelper;
    }

    @ApiOperation("取消")
    @PostMapping("/{orderId}/cancel")
    public ResponseResult<OrderVo> cancelOrder(@PathVariable("orderId") Long orderId, @RequestParam("reason") String reason) {
        OrderVo orderVo = orderService.cancelOrder(orderId, reason, 2);
        return ResponseResult.success(orderVo);
    }

    @ApiOperation("根据id查询")
    @GetMapping
    public ResponseResult<OrderVo> getOrderById(@RequestParam("orderId") Long orderId) {
        OrderVo orderList = orderService.getOrderById(orderId);
        return ResponseResult.success(orderList);
    }

    @ApiOperation("分页")
    @GetMapping("/search")
    public ResponseResult<OrderVo> searchOrders(
            @RequestParam(value = "status", required = false) Integer status,
            @RequestParam(value = "orderNo", required = false) String orderNo,
            @RequestParam(value = "elderlyName", required = false) String elderlyName,
            @RequestParam(value = "creator", required = false) String creator,
            @RequestParam(required = false) Long startTime,
            @RequestParam(required = false) Long endTime,
            @RequestParam("pageNum") Integer pageNum,
            @RequestParam("pageSize") Integer pageSize) {
        PageResponse<OrderVo> listPageResponse = orderService.searchOrders(status, orderNo, elderlyName, creator, ObjectUtil.isEmpty(startTime)? null : LocalDateTimeUtil.of(startTime), ObjectUtil.isEmpty(endTime)? null : LocalDateTimeUtil.of(endTime), pageNum, pageSize);
        return ResponseResult.success(listPageResponse);
    }

    @ApiOperation("执行")
    @PostMapping("/{orderId}/do")
    public ResponseResult<OrderVo> doOrder(@PathVariable("orderId") Long orderId) {
        OrderVo orderVo = orderService.doOrder(orderId);
        return ResponseResult.success(orderVo);
    }

    /***
     *  申请退款接口
     * 当交易发生之后一段时间内，由于买家或者卖家的原因需要退款时，卖家可以通过退款接口将支付款退还给买家，
     * 将在收到退款请求并且验证成功之后，按照退款规则将支付款按原路退到买家帐号上。
     * @param tradingVo 交易单
     * @return
     */
    @PostMapping("refund")
    @ApiOperation(value = "申请退款",notes = "申请退款")
    @ApiImplicitParam(name = "tradingVo",value = "交易单",required = true,dataType = "TradingVo")
    @ApiOperationSupport(includeParameters ={"tradingVo.tradingOrderNo",
            "tradingVo.operTionRefund","tradingVo.tradingChannel"})
    public ResponseResult refundTrading(@RequestBody TradingVo tradingVo){
        // 修改点：管理端退款接口此前无任何登录与归属校验，
        // 任意已登录（甚至未登录，此前连登录都不校验）用户可对任意交易单发起退款造成资损。
        // ① 登录态校验 ② 订单存在性校验 ③ 部门数据范围归属校验。
        if (UserThreadLocal.getMgtUserId() == null) {
            throw new BaseException("用户未登录，无权限发起退款");
        }
        Long productOrderNo = tradingVo.getProductOrderNo();
        // 订单存在性校验：防止对不存在订单退款
        com.zzyl.entity.Order order = orderMapper.selectByPrimaryKey(productOrderNo);
        if (order == null) {
            throw new BaseException("订单不存在，无法退款");
        }
        // 归属校验：订单实体无 deptNo 字段，无法做部门级数据范围比对。
        // 采取明确的安全基线：超管(isAdmin)可退任意订单；非超管仅能退自己创建的订单，阻断水平越权。
        // 后续如需部门级放宽，需给 Order 表补充 dept_no 字段并在 canManage 中比对。
        Long orderCreateBy = order.getCreateBy();
        Long mgtUserId = UserThreadLocal.getMgtUserId();
        if (!dataScopeAuthHelper.isAdmin()
                && (orderCreateBy == null || !mgtUserId.equals(orderCreateBy))) {
            throw new BaseException("无权限操作该订单退款");
        }
        //1、对交易订单加锁
        String key = TradingCacheConstant.REFUND_PAY + productOrderNo;
        RLock lock = redissonClient.getFairLock(key);
        // 修改点：记录加锁结果，未持锁时不得在 finally 中 unlock，否则抛 IllegalMonitorStateException 掩盖真实异常
        boolean locked = false;
        try {
            locked = lock.tryLock(TradingCacheConstant.REDIS_WAIT_TIME, TimeUnit.SECONDS);
            if (!locked) {
                log.warn("退款获取分布式锁失败, productOrderNo={}", productOrderNo);
                throw new ProjectException(TradingEnum.REFUND_FAIL);
            }
            tradingVo.setCreateType(2);
            return ResponseResult.success(wechatCommonPayHandler.refundTrading(tradingVo));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.error("退款加锁被中断, productOrderNo={}, 异常:{}", productOrderNo, ExceptionsUtil.getStackTraceAsString(e));
            throw new ProjectException(TradingEnum.REFUND_FAIL);
        } catch (ProjectException e) {
            throw e;
        } catch (RuntimeException e) {
            log.error("统一收单交易退款接口异常, productOrderNo={}, 异常:{}", productOrderNo, ExceptionsUtil.getStackTraceAsString(e));
            throw new ProjectException(TradingEnum.REFUND_FAIL);
        } finally {
            if (locked && lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        }
    }
}

