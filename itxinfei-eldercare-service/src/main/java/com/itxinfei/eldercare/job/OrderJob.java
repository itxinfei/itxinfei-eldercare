package com.itxinfei.eldercare.job;

import cn.hutool.core.collection.CollUtil;
import com.xxl.job.core.handler.annotation.XxlJob;
import com.itxinfei.eldercare.entity.Order;
import com.itxinfei.eldercare.enums.OrderStatus;
import com.itxinfei.eldercare.handler.CommonPayHandler;
import com.itxinfei.eldercare.properties.TradeConfigProperties;
import com.itxinfei.eldercare.service.BillService;
import com.itxinfei.eldercare.service.OrderService;
import com.itxinfei.eldercare.vo.TradingVo;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import jakarta.annotation.Resource;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 账单
 * @author itxinfei-eldercare
 */
@Slf4j
@Component
public class OrderJob {

    @Resource
    OrderService orderService;

    @Autowired
    CommonPayHandler wechatCommonPayHandler;

    @Resource
    BillService billService;

    @Resource
    private TradeConfigProperties tradeConfigProperties;

    /**
     * 定时任务查询所有订单 判断下单时间过了15分钟还未付款 改为已关闭
     * 过了3个月 改成已完成
     * 修改点：由 @Scheduled(cron="0 * * * * ?") 迁移到 @XxlJob——与其他 Job（BillJob/TradeJob 等）
     * 统一使用 xxl-job 调度体系，cron 由 xxl-job-admin 配置，失败可由调度中心告警，避免框架混用。
     */
    @XxlJob("orderJob")
    public void orderJob() {
        List<Order> orders = orderService.selectByStatus(OrderStatus.PENDING_PAY.getCode());
        List<Long> tradingOrderNos = new ArrayList<>();
        for(Order order : orders){
            if(order.getCreateTime().plusMinutes(15).isBefore(LocalDateTime.now())){
                // 修改点：调整关单顺序为「先关支付渠道、再关本地订单」。
                // 原顺序先把本地订单置为已关闭，再去关微信侧渠道单，两步之间存在时间窗：
                // 用户此刻完成支付时，钱已收但本地订单已关闭且不会再被支付回调激活，直接造成资损。
                // 同时给渠道关单加异常隔离：某一单关单失败不影响其余订单，且失败时不关本地订单，
                // 留待下一轮定时任务重试。
                TradingVo tradingVo = new TradingVo();
                tradingVo.setTradingOrderNo(order.getTradingOrderNo());
                tradingVo.setEnterpriseId(tradeConfigProperties.getEnterpriseId());
                try {
                    wechatCommonPayHandler.closeTrading(tradingVo);
                } catch (Exception e) {
                    log.error("关闭支付渠道单失败，本轮跳过该订单，等待下次重试。orderNo={}, tradingOrderNo={}",
                            order.getOrderNo(), order.getTradingOrderNo(), e);
                    continue;
                }
                order.setStatus(OrderStatus.CLOSE.getCode());
                order.setPaymentStatus(3);
                order.setReason("超时未支付");
                orderService.save(order);
                tradingOrderNos.add(order.getTradingOrderNo());
            }
        }
        // 关闭账单
        if (CollUtil.isNotEmpty(tradingOrderNos)) {
            billService.close(tradingOrderNos);
        }

        List<Order> executedOrders = orderService.selectByStatus(OrderStatus.DONE.getCode());
        for(Order order : executedOrders){
            if(order.getUpdateTime().plusMinutes(30).isBefore(LocalDateTime.now())){
                order.setStatus(OrderStatus.FINISHED.getCode());
                // 修改点：移除调试用 System.out，统一走 SLF4J
                log.info("######更新为已完成######" + order.getUpdateTime() + "--" + LocalDateTime.now());
                orderService.save(order);
            }
        }
    }
}
