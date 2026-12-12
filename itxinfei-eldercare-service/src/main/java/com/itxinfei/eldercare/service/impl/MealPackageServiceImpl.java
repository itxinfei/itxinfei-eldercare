package com.itxinfei.eldercare.service.impl;

import cn.hutool.core.bean.BeanUtil;
import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.dto.MealPackageDto;
import com.itxinfei.eldercare.entity.MealPackage;
import com.itxinfei.eldercare.mapper.MealPackageMapper;
import com.itxinfei.eldercare.service.MealPackageService;
import com.itxinfei.eldercare.vo.MealPackageVo;
import org.springframework.stereotype.Service;

import jakarta.annotation.Resource;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 餐饮套餐服务实现。
 */
@Service
public class MealPackageServiceImpl implements MealPackageService {

    @Resource
    private MealPackageMapper mealPackageMapper;

    @Override
    public PageResponse<MealPackageVo> page(Integer pageNum, Integer pageSize, String packageName) {
        PageHelper.startPage(pageNum, pageSize);
        Page<MealPackage> page = mealPackageMapper.page(packageName);
        return PageResponse.of(page, MealPackageVo.class);
    }

    @Override
    public void insert(MealPackageDto mealPackageDto) {
        MealPackage mealPackage = BeanUtil.toBean(mealPackageDto, MealPackage.class);
        mealPackage.setStatus(mealPackage.getStatus() == null ? 1 : mealPackage.getStatus());
        mealPackageMapper.insert(mealPackage);
    }

    @Override
    public void update(Long id, MealPackageDto mealPackageDto) {
        // 修改点：以路径参数 id 为准覆盖请求体 id，防止越权修改他人套餐
        MealPackage mealPackage = BeanUtil.toBean(mealPackageDto, MealPackage.class);
        mealPackage.setId(id);
        mealPackageMapper.updateById(mealPackage);
    }

    @Override
    public void delete(Long id) {
        mealPackageMapper.deleteById(id);
    }

    @Override
    public MealPackageVo detail(Long id) {
        MealPackage mealPackage = mealPackageMapper.selectById(id);
        // 修改点：套餐不存在时返回 null，避免 NPE
        if (mealPackage == null) {
            return null;
        }
        return BeanUtil.toBean(mealPackage, MealPackageVo.class);
    }

    @Override
    public List<MealPackageVo> listAllEnabled() {
        List<MealPackage> packages = mealPackageMapper.selectAllEnabled();
        return packages.stream().map(p -> BeanUtil.toBean(p, MealPackageVo.class)).collect(Collectors.toList());
    }
}
