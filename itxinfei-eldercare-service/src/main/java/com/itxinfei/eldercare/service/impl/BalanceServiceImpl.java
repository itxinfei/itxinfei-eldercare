package com.itxinfei.eldercare.service.impl;

import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.entity.Balance;
import com.itxinfei.eldercare.entity.Bill;
import com.itxinfei.eldercare.enums.BillStatus;
import com.itxinfei.eldercare.exception.BaseException;
import com.itxinfei.eldercare.mapper.BalanceMapper;
import com.itxinfei.eldercare.mapper.BillMapper;
import com.itxinfei.eldercare.mapper.CheckInConfigMapper;
import com.itxinfei.eldercare.service.BalanceService;
import com.itxinfei.eldercare.utils.ObjectUtil;
import com.itxinfei.eldercare.vo.BalanceVo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jakarta.annotation.Resource;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 余额服务
 */
@Service
public class BalanceServiceImpl implements BalanceService {

    private static final Logger log = LoggerFactory.getLogger(BalanceServiceImpl.class);

    @Resource
    BalanceMapper balanceMapper;

    @Override
    public Balance selectByElderId(Long elderId) {
        return balanceMapper.selectByElderId(elderId);
    }

    /**
     * 保存余额（有主键则更新，无主键则新增）。
     * 修改点：原实现只做 updateByPrimaryKey，当老人首次产生余额（尚无 balance 记录）时，
     * id 为 null 导致 update 影响 0 行，充值/清算金额被静默丢弃（资损）。
     * 现改为：id 为空时先按 elderId 复查一次，仍不存在则 insertSelective 落库。
     *
     * @param balance 余额实体
     */
    // 修改点：配合 balance.elder_id 唯一索引（uk_elder_id，见 docs/sql/balance_elder_id_unique_index.sql），
    // 解决"查-插"非原子竞态导致的并发双记录与余额放大问题：
    // 1) insertSelective 用 INSERT IGNORE 语义的 try-catch 兜底——并发首次充值时后者撞唯一索引被 Spring
    //    转为 DuplicateKeyException，捕获后回退到按 elderId 重新 select 拿回已有记录 id，再更新，避免抛错中断业务。
    // 2) 更新改用 updateByPrimaryKeySelective（仅更新非空字段），避免更新时把未传字段（如 deposit_amount）
    //    覆盖成 null 而清掉押金，造成资损。
    @Override
    public void save(Balance balance) {
        if (balance == null) {
            return;
        }
        if (balance.getId() == null) {
            Balance exists = balanceMapper.selectByElderId(balance.getElderId());
            if (ObjectUtil.isEmpty(exists)) {
                try {
                    balanceMapper.insertSelective(balance);
                    return;
                } catch (DuplicateKeyException e) {
                    // 并发场景下其他线程已先插入该 elder_id 的记录，回退到查询已有记录再更新
                    exists = balanceMapper.selectByElderId(balance.getElderId());
                    if (ObjectUtil.isEmpty(exists)) {
                        // 极端情况下仍查不到（如唯一索引尚未创建），直接抛出让上层感知，避免静默丢数据
                        throw e;
                    }
                }
            }
            balance.setId(exists.getId());
        }
        balanceMapper.updateByPrimaryKeySelective(balance);
    }

    @Resource
    private BillMapper billMapper;

    @Override
    public PageResponse<BalanceVo> page(String bedNo, String elderName, Integer pageNum, Integer pageSize) {
        PageHelper.startPage(pageNum, pageSize);
        Page<Balance> page =  balanceMapper.page(bedNo, elderName);
        // 押金是否已经交过
        List<Long> list = page.getResult().stream().map(Balance::getElderId).distinct().collect(Collectors.toList());
        if(!list.isEmpty()){
            List<Bill> bills = billMapper.selectDepositByEldersAndStatus(list, BillStatus.PAY.getOrdinal());
            Map<Long, BigDecimal> map = bills.stream().collect(Collectors.toMap(Bill::getElderId, Bill::getDepositAmount));
            page.getResult().forEach(v -> {
                BigDecimal bigDecimal = map.get(v.getElderId());
                if (ObjectUtil.isEmpty(bigDecimal)) {
                    v.setDepositAmount(new BigDecimal(0));
                }
            });
        }
        return PageResponse.of(page, BalanceVo.class);
    }
    /**
     * 关闭余额账户
     * @param elderId 老人id
     * @param deductions 扣除金额
     * @throws BaseException 关闭余额账户失败
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void close(Long elderId, BigDecimal deductions) throws BaseException {
        Balance balance = balanceMapper.selectByElderId(elderId);
        if (ObjectUtil.isEmpty(deductions)) {
            deductions = new BigDecimal(0);
        }
        // 修改点：余额账户不存在时直接关账单，避免 NPE 导致退住清算中断
        if (ObjectUtil.isEmpty(balance)) {
            billMapper.close(elderId);
            return;
        }
        BigDecimal prepaid = ObjectUtil.isEmpty(balance.getPrepaidBalance())
                ? BigDecimal.ZERO : balance.getPrepaidBalance();
        if (deductions.compareTo(prepaid) <= 0) {
            BigDecimal difference = prepaid.subtract(deductions);
            // 修改点：原实现直接 deleteByPrimaryKey 物理删除余额记录，
            // 导致 prepaid-deductions 差额被静默吞掉（资损：多收的预交款不退不记）。
            // 改为保留记录、清零预交款，差额写入 remark 供人工核对与追溯。
            if (difference.compareTo(BigDecimal.ZERO) > 0) {
                log.warn("关闭余额账户存在差额，请人工核对是否需退款：elderId={}, prepaid={}, deductions={}, 差额={}",
                        elderId, prepaid, deductions, difference);
            }
            balance.setPrepaidBalance(BigDecimal.ZERO);
            balance.setRemark("退住关账：预交款=" + prepaid + "，扣除=" + deductions + "，差额=" + difference);
            balanceMapper.updateByPrimaryKeySelective(balance);
            // 其他账单全部关闭
            billMapper.close(elderId);
            return;
        }
        throw new BaseException("关闭余额账户失败");
    }

    /**
     * 修改点：原子增减预交款余额，避免并发充值/扣减时的丢失更新。
     * 直接走 SQL 级别 prepaid_balance = prepaid_balance + amount，无需先读出再写回。
     * @param elderId 老人id
     * @param amount  增减金额（可正可负）
     */
    @Override
    public void incrementPrepaid(Long elderId, BigDecimal amount) {
        if (elderId == null || amount == null) {
            throw new BaseException("预交款操作参数不能为空");
        }
        // 修改点：扣减场景（amount<0）前置校验余额充足，避免余额变负。
        // 注意：此处校验非原子（check-then-act），SQL 层 IF 条件作为并发下的最后防线。
        if (amount.compareTo(BigDecimal.ZERO) < 0) {
            Balance balance = balanceMapper.selectByElderId(elderId);
            BigDecimal prepaid = (balance == null || balance.getPrepaidBalance() == null)
                    ? BigDecimal.ZERO : balance.getPrepaidBalance();
            if (prepaid.add(amount).compareTo(BigDecimal.ZERO) < 0) {
                throw new BaseException("预交款余额不足，当前余额：" + prepaid);
            }
        }
        balanceMapper.incrementPrepaid(elderId, amount);
    }
}
