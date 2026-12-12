
package com.itxinfei.eldercare.controller;

import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.base.ResponseResult;
import com.itxinfei.eldercare.constant.TradingCacheConstant;
import com.itxinfei.eldercare.enums.TradingEnum;
import com.itxinfei.eldercare.exception.BaseException;
import com.itxinfei.eldercare.exception.ProjectException;
import com.itxinfei.eldercare.handler.CommonPayHandler;
import com.itxinfei.eldercare.service.RefundRecordService;
import com.itxinfei.eldercare.utils.ExceptionsUtil;
import com.itxinfei.eldercare.utils.UserThreadLocal;
import com.itxinfei.eldercare.vo.RefundRecordVo;
import com.itxinfei.eldercare.vo.TradingVo;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiImplicitParam;
import io.swagger.annotations.ApiOperation;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import jakarta.annotation.Resource;
import java.util.concurrent.TimeUnit;

/**
 * @ClassName CommonPayController.java
 *  基础支付控制器
 */
@RequestMapping("trade-common-feign")
@RestController
@Api(tags = "支付基础服务")
@Slf4j
public class CommonPayFeignController {

    @Autowired
    CommonPayHandler wechatCommonPayHandler;

    @Autowired
    RedissonClient redissonClient;

    @Resource
    private RefundRecordService refundRecordService;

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
    // Knife4j @ApiOperationSupport(includeParameters) 已随依赖移除失效，springdoc 下文档会展示全部字段，不影响功能
    public ResponseResult refundTrading(@RequestBody TradingVo tradingVo){
        //修改点：退款接口此前无任何鉴权（userToken 拦截器恒 return true 且本接口不在 /customer 范围），
        // 任何匿名请求均可发起退款造成资损。此处显式校验管理端登录态。
        if (UserThreadLocal.getMgtUserId() == null) {
            throw new BaseException("用户未登录，无权限发起退款");
        }
        //1、对交易订单加锁
        // 修改点：锁粒度由"订单号"细化为"订单号 + 支付渠道"，避免同一订单不同渠道（如微信/支付宝）退款互相阻塞，
        // 同时防止跨渠道误串行。tradingChannel 为空时回退为订单号维度，保持旧行为兼容。
        Long productOrderNo = tradingVo.getProductOrderNo();
        String channel = tradingVo.getTradingChannel();
        String key = TradingCacheConstant.REFUND_PAY + productOrderNo
                + (channel == null ? "" : ":" + channel);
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

    /***
     *  申请退款查询接口
     * 当交易发生之后一段时间内，由于买家或者卖家的原因需要退款时，卖家可以通过退款接口将支付款退还给买家，
     * 将在收到退款请求并且验证成功之后，按照退款规则将支付款按原路退到买家帐号上。
     * @param refundRecordNo 退款交易单
     * @return
     */
    @GetMapping("query-refund")
    @ApiOperation(value = "根据退款单号进行退款结果查询",notes = "根据退款单号进行退款结果查询")
    public ResponseResult queryRefundDownLineTrading(@RequestParam Long refundRecordNo){
        return ResponseResult.success(refundRecordService.findByRefundNo(refundRecordNo));
    }


    /***
     *  根据退款编号，订单编号 申请人 申请时间 状态 分页查询退款记录
     * @param refundRecordVo 退款交易单
     * @return
     */
    @PostMapping("query-refund-record")
    @ApiOperation(value = "分页查询退款记录",notes = "分页查询退款记录")
    @ApiImplicitParam(name = "refundRecordVo",value = "退款交易单",required = true,dataType = "RefundRecordVo")
    public ResponseResult<PageResponse<RefundRecordVo>> queryRefundRecord(@RequestBody RefundRecordVo refundRecordVo){
        return ResponseResult.success(refundRecordService.queryRefundRecord(refundRecordVo));
    }

}

