package com.itxinfei.eldercare.controller;

import cn.hutool.core.date.LocalDateTimeUtil;
import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.base.ResponseResult;
import com.itxinfei.eldercare.constant.TradingCacheConstant;
import com.itxinfei.eldercare.enums.TradingEnum;
import com.itxinfei.eldercare.exception.BaseException;
import com.itxinfei.eldercare.exception.ProjectException;
import com.itxinfei.eldercare.handler.CommonPayHandler;
import com.itxinfei.eldercare.service.OrderService;
import com.itxinfei.eldercare.utils.DataScopeAuthHelper;
import com.itxinfei.eldercare.utils.ExceptionsUtil;
import com.itxinfei.eldercare.utils.ObjectUtil;
import com.itxinfei.eldercare.utils.UserThreadLocal;
import com.itxinfei.eldercare.vo.OrderVo;
import com.itxinfei.eldercare.vo.TradingVo;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiImplicitParam;
import io.swagger.annotations.ApiOperation;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.Valid;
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

    private final DataScopeAuthHelper dataScopeAuthHelper;

    @Autowired
    CommonPayHandler wechatCommonPayHandler;

    @Autowired
    RedissonClient redissonClient;

    @Autowired
    public OrderController(OrderService orderService, DataScopeAuthHelper dataScopeAuthHelper) {
        this.orderService = orderService;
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
    public ResponseResult refundTrading(@RequestBody TradingVo tradingVo){
        // 本接口为小程序家属端使用（/orders/refund 仅被 UniApp 调用；管理端退款走
        // /trade-common-feign/refund），故登录身份取家属端 getUserId()。原误植管理端
        // getMgtUserId()，家属调用时其值恒为 null，请求在第一步即被拦截（端到端失败根因①）。
        Long currentUserId = UserThreadLocal.getUserId();
        if (currentUserId == null) {
            throw new BaseException("用户未登录，无权限发起退款");
        }
        Long productOrderNo = tradingVo.getProductOrderNo();
        // productOrderNo 用于归属校验与加锁，tradingOrderNo 用于查交易单，handler 还会校验二者绑定一致
        if (productOrderNo == null || tradingVo.getTradingOrderNo() == null) {
            throw new BaseException("缺少订单或交易单标识，无法退款");
        }
        // 订单存在性校验（经 Service 层查询，避免 Controller 直连 Mapper）
        com.itxinfei.eldercare.entity.Order order = orderService.getById(productOrderNo);
        if (order == null) {
            throw new BaseException("订单不存在，无法退款");
        }
        // 家属端归属校验：仅能退本人下单（order.create_by = 当前家属 member id）的订单，
        // 阻断用他人订单号发起退款的水平越权（此护栏须保留，不因家属端身份切换而去掉）。
        Long orderCreateBy = order.getCreateBy();
        if (orderCreateBy == null || !currentUserId.equals(orderCreateBy)) {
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
            // 家属端小程序发起，createType=1（原 setCreateType(2) 为管理端口径）
            tradingVo.setCreateType(1);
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

