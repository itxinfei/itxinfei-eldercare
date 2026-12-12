package com.itxinfei.eldercare.service.impl;

import cn.hutool.core.bean.BeanUtil;
import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.dto.DishDto;
import com.itxinfei.eldercare.entity.Dish;
import com.itxinfei.eldercare.mapper.DishMapper;
import com.itxinfei.eldercare.service.DishService;
import com.itxinfei.eldercare.vo.DishVo;
import org.springframework.stereotype.Service;

import jakarta.annotation.Resource;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 菜品服务实现。
 */
@Service
public class DishServiceImpl implements DishService {

    @Resource
    private DishMapper dishMapper;

    @Override
    public PageResponse<DishVo> page(Integer pageNum, Integer pageSize, String dishName, String category) {
        PageHelper.startPage(pageNum, pageSize);
        Page<Dish> page = dishMapper.page(dishName, category);
        return PageResponse.of(page, DishVo.class);
    }

    @Override
    public void insert(DishDto dishDto) {
        Dish dish = BeanUtil.toBean(dishDto, Dish.class);
        dish.setStatus(dish.getStatus() == null ? 1 : dish.getStatus());
        dishMapper.insert(dish);
    }

    @Override
    public void update(Long id, DishDto dishDto) {
        // 修改点：以路径参数 id 为准覆盖请求体 id，防止越权修改他人菜品
        Dish dish = BeanUtil.toBean(dishDto, Dish.class);
        dish.setId(id);
        dishMapper.updateById(dish);
    }

    @Override
    public void delete(Long id) {
        dishMapper.deleteById(id);
    }

    @Override
    public DishVo detail(Long id) {
        Dish dish = dishMapper.selectById(id);
        // 修改点：菜品不存在时返回 null，避免 NPE
        if (dish == null) {
            return null;
        }
        return BeanUtil.toBean(dish, DishVo.class);
    }

    @Override
    public List<DishVo> listAllEnabled() {
        List<Dish> dishes = dishMapper.selectAllEnabled();
        return dishes.stream().map(d -> BeanUtil.toBean(d, DishVo.class)).collect(Collectors.toList());
    }
}
