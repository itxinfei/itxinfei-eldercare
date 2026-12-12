package com.itxinfei.eldercare.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.util.StrUtil;
import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.dto.DiningOrderDto;
import com.itxinfei.eldercare.entity.DiningOrder;
import com.itxinfei.eldercare.entity.Dish;
import com.itxinfei.eldercare.entity.MealPackage;
import com.itxinfei.eldercare.exception.BaseException;
import com.itxinfei.eldercare.mapper.DiningOrderMapper;
import com.itxinfei.eldercare.mapper.DishMapper;
import com.itxinfei.eldercare.mapper.MealPackageMapper;
import com.itxinfei.eldercare.service.DiningOrderService;
import com.itxinfei.eldercare.vo.DiningOrderVo;
import org.springframework.stereotype.Service;

import jakarta.annotation.Resource;
import java.math.BigDecimal;

/**
 * 点餐记录服务实现。
 * <p>
 * 新增点餐时按类型（菜品/套餐）自动回填单价并计算金额合计，避免前端篡改金额。
 */
@Service
public class DiningOrderServiceImpl implements DiningOrderService {

    /**
     * 点餐类型：菜品
     */
    private static final Integer ORDER_TYPE_DISH = 1;

    /**
     * 点餐类型：套餐
     */
    private static final Integer ORDER_TYPE_PACKAGE = 2;

    /**
     * 点餐单号前缀
     */
    private static final String ORDER_NO_PREFIX = "DO";

    @Resource
    private DiningOrderMapper diningOrderMapper;

    @Resource
    private DishMapper dishMapper;

    @Resource
    private MealPackageMapper mealPackageMapper;

    @Override
    public PageResponse<DiningOrderVo> page(Integer pageNum, Integer pageSize, String elderName, String mealTime, Integer status) {
        PageHelper.startPage(pageNum, pageSize);
        Page<DiningOrder> page = diningOrderMapper.page(elderName, mealTime, status);
        return PageResponse.of(page, DiningOrderVo.class);
    }

    @Override
    public void insert(DiningOrderDto diningOrderDto) {
        DiningOrder diningOrder = BeanUtil.toBean(diningOrderDto, DiningOrder.class);
        // 单价由后端按菜品/套餐价格回填，禁止信任前端传入金额
        BigDecimal unitPrice = resolveUnitPrice(diningOrderDto);
        diningOrder.setUnitPrice(unitPrice);
        diningOrder.setTotalAmount(unitPrice.multiply(BigDecimal.valueOf(diningOrderDto.getQuantity())));
        diningOrder.setOrderNo(generateOrderNo());
        diningOrder.setStatus(0);
        diningOrderMapper.insert(diningOrder);
    }

    @Override
    public void updateStatus(Long id, Integer status) {
        DiningOrder diningOrder = new DiningOrder();
        diningOrder.setId(id);
        diningOrder.setStatus(status);
        diningOrderMapper.updateById(diningOrder);
    }

    @Override
    public void delete(Long id) {
        diningOrderMapper.deleteById(id);
    }

    @Override
    public DiningOrderVo detail(Long id) {
        DiningOrder diningOrder = diningOrderMapper.selectById(id);
        // 修改点：点餐记录不存在时返回 null，避免 NPE
        if (diningOrder == null) {
            return null;
        }
        return BeanUtil.toBean(diningOrder, DiningOrderVo.class);
    }

    /**
     * 按点餐类型解析单价。
     *
     * @param diningOrderDto 点餐记录
     * @return 单价
     */
    private BigDecimal resolveUnitPrice(DiningOrderDto diningOrderDto) {
        if (ORDER_TYPE_DISH.equals(diningOrderDto.getOrderType())) {
            if (diningOrderDto.getDishId() == null) {
                throw new BaseException("点餐类型为菜品时必须指定菜品");
            }
            Dish dish = dishMapper.selectById(diningOrderDto.getDishId());
            if (dish == null) {
                throw new BaseException("菜品不存在");
            }
            return dish.getPrice();
        }
        if (ORDER_TYPE_PACKAGE.equals(diningOrderDto.getOrderType())) {
            if (diningOrderDto.getPackageId() == null) {
                throw new BaseException("点餐类型为套餐时必须指定套餐");
            }
            MealPackage mealPackage = mealPackageMapper.selectById(diningOrderDto.getPackageId());
            if (mealPackage == null) {
                throw new BaseException("套餐不存在");
            }
            return mealPackage.getPrice();
        }
        throw new BaseException("点餐类型不合法");
    }

    /**
     * 生成点餐单号：前缀 + 时间戳 + 随机数。
     *
     * @return 单号
     */
    private String generateOrderNo() {
        return ORDER_NO_PREFIX + System.currentTimeMillis() + StrUtil.sub(Math.random() + "", 2, 6);
    }
}
