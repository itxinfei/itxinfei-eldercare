package com.itxinfei.eldercare.service.impl;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.NumberUtil;
import cn.hutool.core.util.ObjectUtil;
import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.entity.RefundRecord;
import com.itxinfei.eldercare.enums.RefundStatusEnum;
import com.itxinfei.eldercare.mapper.RefundRecordMapper;
import com.itxinfei.eldercare.service.RefundRecordService;
import com.itxinfei.eldercare.vo.RefundRecordVo;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import jakarta.annotation.Resource;
import java.util.List;

/**
 *  退款记录服务实现类
 */
@Slf4j
@Service
public class RefundRecordServiceImpl implements RefundRecordService {

    @Resource
    private RefundRecordMapper refundRecordMapper;

    /**
     * 根据退款编号查询退款记录
     * @param refundNo 退款编号
     * @return 退款记录
     */
    @Override
    public RefundRecordVo findByRefundNo(Long refundNo) {
        return refundRecordMapper.selectByRefundNo(refundNo);
    }

    /**
     * 根据交易订单编号查询退款记录列表
     * @param tradingOrderNo 交易订单编号
     * @return 退款记录列表
     */
    @Override
    public List<RefundRecord> findListByTradingOrderNo(Long tradingOrderNo) {
        return refundRecordMapper.selectListByTradingOrderNo(tradingOrderNo);
    }

    /**
     * 根据商品订单编号查询退款记录列表
     * @param productOrderNo 商品订单编号
     * @return 退款记录列表
     */
    @Override
    public List<RefundRecord> findListByProductOrderNo(Long productOrderNo) {
        return refundRecordMapper.selectListByProductOrderNo(productOrderNo);
    }

    /**
     * 根据退款状态查询退款记录列表
     * @param refundStatus 退款状态
     * @param count 查询数量
     * @return 退款记录列表
     */
    @Override
    public List<RefundRecord> findListByRefundStatus(RefundStatusEnum refundStatus, Integer count) {
        count = NumberUtil.max(count, 10);
        return refundRecordMapper.selectListByRefundStatus(refundStatus.getCode(), count);
    }

    /**
     * 保存或更新退款记录
     * @param refundRecord 退款记录
     */
    @Override
    public void saveOrUpdate(RefundRecord refundRecord) {
        if (refundRecord.getId() == null) {
            refundRecordMapper.insert(refundRecord);
        } else {
            refundRecordMapper.updateByPrimaryKey(refundRecord);
        }
    }

    /**
     * 根据商品订单编号查询"退款中"状态的退款记录
     * <p>
     * 修改点：修复退款幂等校验失效问题。原实现恒返回 null，
     * 导致 {@code BasicBeforePayHandler#idempotentRefundTrading} 中
     * "存在退款中记录则拒绝再次退款" 的防重复退款校验形同虚设，
     * 同一订单可被并发/重复发起退款。
     * 现改为：复用已有 Mapper 方法查询该订单全部退款记录，
     * 过滤出状态为 SENDING（退款中）的第一条返回；无则返回 null。
     *
     * @param productOrderNo 商品订单编号
     * @return 退款中的退款记录，不存在则返回 null
     */
    @Override
    public RefundRecord findRefundRecordByProductOrderNoAndSending(Long productOrderNo) {
        if (productOrderNo == null) {
            return null;
        }
        List<RefundRecord> refundRecords = refundRecordMapper.selectListByProductOrderNo(productOrderNo);
        if (CollUtil.isEmpty(refundRecords)) {
            return null;
        }
        return refundRecords.stream()
                .filter(record -> RefundStatusEnum.SENDING.getCode().equals(record.getRefundStatus()))
                .findFirst()
                .orElse(null);
    }

    @Override
    public PageResponse<RefundRecordVo> queryRefundRecord(RefundRecordVo refundRecordVo) {
        try {
            if (ObjectUtil.isNotEmpty(refundRecordVo.getRefundNoStr())) {
                Long aLong = Long.valueOf(refundRecordVo.getRefundNoStr());
                refundRecordVo.setRefundNo(aLong);
            }
        } catch (NumberFormatException e) {
            // 修改点：退款单号格式非法时记录日志并返回空结果，避免裸捕获 Exception 吞掉异常且无上下文
            log.warn("查询退款记录时退款单号格式非法，refundNoStr={}", refundRecordVo.getRefundNoStr(), e);
            return PageResponse.of(new Page<>(), RefundRecordVo.class);
        }
        PageHelper.startPage(refundRecordVo.getPageNum(), refundRecordVo.getPageSize());
        // 修改点：mapper 接口签名返回 Page<RefundRecordVo>（XML 单对象 resultMap），局部变量泛型保持一致
        Page<RefundRecordVo> lists = refundRecordMapper.queryRefundRecord(refundRecordVo);
        return PageResponse.of(lists, RefundRecordVo.class);
    }
}


