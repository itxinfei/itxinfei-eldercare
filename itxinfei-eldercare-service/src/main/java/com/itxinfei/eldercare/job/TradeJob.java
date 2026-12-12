package com.itxinfei.eldercare.job;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.NumberUtil;
import com.xxl.job.core.context.XxlJobHelper;
import com.xxl.job.core.handler.annotation.XxlJob;
import com.itxinfei.eldercare.entity.RefundRecord;
import com.itxinfei.eldercare.entity.Trading;
import com.itxinfei.eldercare.enums.RefundStatusEnum;
import com.itxinfei.eldercare.enums.TradingStateEnum;
import com.itxinfei.eldercare.handler.wechat.WechatCommonPayHandler;
import com.itxinfei.eldercare.service.BillService;
import com.itxinfei.eldercare.service.OrderService;
import com.itxinfei.eldercare.service.RefundRecordService;
import com.itxinfei.eldercare.service.TradingService;
import com.itxinfei.eldercare.vo.RefundRecordVo;
import com.itxinfei.eldercare.vo.TradingVo;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import jakarta.annotation.Resource;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 交易任务，主要是查询订单的支付状态 和 退款的成功状态
 *
 * @author itxinfei-eldercare
 */
@Slf4j
@Component
public class TradeJob {

    @Value("${sl.job.trading.count:100}")
    private Integer tradingCount;
    @Value("${sl.job.refund.count:100}")
    private Integer refundCount;
    @Resource
    private TradingService tradingService;
    @Resource
    private RefundRecordService refundRecordService;
    @Resource
    private WechatCommonPayHandler wechatCommonPayHandler;

    @Resource
    private OrderService orderService;

    @Resource
    private BillService billService;


    /**
     * 分片广播方式查询支付状态
     * 逻辑：每次最多查询{tradingCount}个未完成的交易单，交易单id与shardTotal取模，值等于shardIndex进行处理
     */
    @XxlJob("tradingJob")
    public void tradingJob() {
        // 分片参数
        int shardIndex = NumberUtil.max(XxlJobHelper.getShardIndex(), 0);
        int shardTotal = NumberUtil.max(XxlJobHelper.getShardTotal(), 1);

        List<Trading> list = this.tradingService.findListByTradingState(TradingStateEnum.DFK, tradingCount);
        if (CollUtil.isEmpty(list)) {
            XxlJobHelper.log("查询到交易单列表为空！shardIndex = {}, shardTotal = {}", shardIndex, shardTotal);
            return;
        }

        //定义消息通知列表，只要是状态不为【付款中】就需要通知其他系统
        List<Trading> tradeMsgList = new ArrayList<>();
        for (Trading trading : list) {
            if (trading.getTradingOrderNo() % shardTotal != shardIndex) {
                continue;
            }
            try {
                //查询交易单
                TradingVo tradingVo = this.wechatCommonPayHandler.queryTrading(BeanUtil.toBean(trading, TradingVo.class));
                if (TradingStateEnum.YJS.getCode().equals(tradingVo.getTradingState())) {
                    tradeMsgList.add(trading);
                }
            } catch (Exception e) {
                XxlJobHelper.log("查询交易单出错！shardIndex = {}, shardTotal = {}, trading = {}", shardIndex, shardTotal, trading, e);
            }
        }

        if (CollUtil.isEmpty(tradeMsgList)) {
            return;
        }

        //发送消息通知其他系统
        // 订单 账单
        List<Long> tradingOrderNos = tradeMsgList.stream().map(Trading::getTradingOrderNo).distinct().collect(Collectors.toList());
        // 修改点：订单与账单落账独立事务无隔离——原实现 orderService.payOrder 异常时
        // billService.payOrder 不执行，导致订单已付账单未付。改为 try 隔离（同 payCompensationJob），
        // 两侧均幂等，失败下轮补偿任务继续处理。
        try {
            orderService.payOrder(tradingOrderNos);
        } catch (Exception e) {
            XxlJobHelper.log("交易落账-订单侧异常, tradingOrderNos={}", tradingOrderNos, e);
        }
        try {
            billService.payOrder(tradingOrderNos);
        } catch (Exception e) {
            XxlJobHelper.log("交易落账-账单侧异常, tradingOrderNos={}", tradingOrderNos, e);
        }
    }

    /**
     * 支付落账补偿
     * queryTrading 在查到微信成功后即把 trading 置为已结算，tradingJob 随后才落 order/bill；
     * 若落账阶段异常或重启，已结算的 trading 不再被 tradingJob 的 DFK 扫描覆盖，账单会永久未付。
     * 本任务反向捞取「trading 已结算但账单仍未付」的单号，复用幂等的 payOrder 补落，也能修复历史漏账。
     */
    @XxlJob("payCompensationJob")
    public void payCompensationJob() {
        List<Long> tradingOrderNos = billService.findSettledButUnpaidOrderNos(tradingCount);
        if (CollUtil.isEmpty(tradingOrderNos)) {
            return;
        }
        // 订单侧与账单侧隔离异常：订单落账失败不阻断账单（账单资损优先）；两侧均幂等，失败下轮继续补偿
        try {
            orderService.payOrder(tradingOrderNos);
        } catch (Exception e) {
            XxlJobHelper.log("支付补偿-订单落账异常, tradingOrderNos={}", tradingOrderNos, e);
        }
        try {
            billService.payOrder(tradingOrderNos);
        } catch (Exception e) {
            XxlJobHelper.log("支付补偿-账单落账异常, tradingOrderNos={}", tradingOrderNos, e);
            return;
        }
        log.info("支付落账补偿完成, 共{}单, tradingOrderNos={}", tradingOrderNos.size(), tradingOrderNos);
    }

    /**
     * 分片广播方式查询退款状态
     * 修改点：原使用 @Scheduled 每分钟触发，但方法体内依赖 XxlJobHelper 分片参数。
     * 在 @Scheduled 模式下 XxlJobHelper 无执行上下文，shardIndex/shardTotal 恒为 0/1，
     * 导致多执行器实例均处理全量退款单（重复查询 + 重复通知）。改为 @XxlJob 接入 xxl-job 分片广播，
     * 与 tradingJob 调度体系一致，真正按 refundNo % shardTotal 分发。
     */
    @XxlJob("refundJob")
    public void refundJob() {
        // 分片参数
        int shardIndex = NumberUtil.max(XxlJobHelper.getShardIndex(), 0);
        int shardTotal = NumberUtil.max(XxlJobHelper.getShardTotal(), 1);

        List<RefundRecord> list = this.refundRecordService.findListByRefundStatus(RefundStatusEnum.SENDING, refundCount);
        if (CollUtil.isEmpty(list)) {
            XxlJobHelper.log("查询到退款单列表为空！shardIndex = {}, shardTotal = {}", shardIndex, shardTotal);
            return;
        }

        //定义消息通知列表，只要是状态不为【退款中】就需要通知其他系统
        List<RefundRecord> tradeMsgList = new ArrayList<>();

        for (RefundRecord refundRecord : list) {
            if (refundRecord.getRefundNo() % shardTotal != shardIndex) {
                continue;
            }
            try {
                //查询退款单
                RefundRecordVo refundRecordVo = BeanUtil.toBean(refundRecord, RefundRecordVo.class);
                RefundRecordVo refundRecordVo1 = this.wechatCommonPayHandler.queryRefundTrading(refundRecordVo);
                if (refundRecordVo1 == null) {
                    XxlJobHelper.log("退款单查询返回空！refundRecord = {}", refundRecord);
                    continue;
                }
                if (RefundStatusEnum.SUCCESS.getCode().equals(refundRecordVo1.getRefundStatus())) {

                    tradeMsgList.add(refundRecord);
                }
            } catch (Exception e) {
                XxlJobHelper.log("查询退款单出错！shardIndex = {}, shardTotal = {}, refundRecord = {}", shardIndex, shardTotal, refundRecord, e);
            }
        }

        if (CollUtil.isEmpty(tradeMsgList)) {
            return;
        }

        //发送消息通知其他系统
        // 订单 账单
        List<Long> tradingOrderNos = tradeMsgList.stream().map(RefundRecord::getTradingOrderNo).collect(Collectors.toList());
        orderService.refundOrder(tradingOrderNos);
        billService.refundOrder(tradingOrderNos);
    }
}