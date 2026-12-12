package com.itxinfei.eldercare.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.collection.CollUtil;
import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.dto.NursingPlanDto;
import com.itxinfei.eldercare.entity.NursingLevel;
import com.itxinfei.eldercare.entity.NursingPlan;
import com.itxinfei.eldercare.exception.BaseException;
import com.itxinfei.eldercare.mapper.NursingPlanMapper;
import com.itxinfei.eldercare.service.NursingLevelService;
import com.itxinfei.eldercare.service.NursingPlanService;
import com.itxinfei.eldercare.service.NursingProjectPlanService;
import com.itxinfei.eldercare.vo.NursingPlanVo;
import com.itxinfei.eldercare.vo.NursingProjectPlanVo;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jakarta.annotation.Resource;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
public class NursingPlanServiceImpl implements NursingPlanService {
    private final NursingPlanMapper nursingPlanMapper;

    @Resource
    private NursingLevelService nursingLevelService;

    @Autowired
    public NursingPlanServiceImpl(NursingPlanMapper nursingPlanMapper) {
        this.nursingPlanMapper = nursingPlanMapper;
    }

    @Autowired
    private NursingProjectPlanService nursingProjectPlanService;

    /**
     * 添加护理计划
     * @param nursingPlan 护理计划对象
     */
    @Transactional
    @Override
    public void add(NursingPlanDto nursingPlan) {
        NursingPlan plan = BeanUtil.toBean(nursingPlan, NursingPlan.class);
        plan.setStatus(1);
        nursingPlanMapper.insert(plan);
        nursingPlan.getProjectPlans().forEach(v -> v.setPlanId(plan.getId()));
        nursingProjectPlanService.addList(nursingPlan.getProjectPlans());
    }

    /**
     * 更新护理计划
     * @param nursingPlan 护理计划对象
     */
    @Transactional
    @Override
    public void update(NursingPlanDto nursingPlan) {
        // 修改点：查询已存在的护理计划，用于补全字段与防御空指针
        NursingPlan existing = nursingPlanMapper.getById(nursingPlan.getId());
        if (existing == null) {
            throw new BaseException("护理计划不存在");
        }

        // 修改点：以数据库现有对象为基础，仅覆盖 DTO 中非空字段，避免全字段 UPDATE 把未传字段置为 NULL
        NursingPlan plan = BeanUtil.toBean(existing, NursingPlan.class);
        BeanUtil.copyProperties(nursingPlan, plan, cn.hutool.core.bean.copier.CopyOptions.create().ignoreNullValue());

        // 删除原来的所有护理计划和项目关联表中的Ids
        List<NursingProjectPlanVo> existingProjects = existing.getProjectPlans();
        List<Long> ids = (existingProjects == null ? java.util.Collections.<NursingProjectPlanVo>emptyList() : existingProjects)
                .stream().map(NursingProjectPlanVo::getId).collect(Collectors.toList());
        nursingProjectPlanService.deleteByIds(ids);
        if (CollUtil.isNotEmpty(nursingPlan.getProjectPlans())) {
            nursingPlan.getProjectPlans().forEach(v -> v.setPlanId(nursingPlan.getId()));
            nursingProjectPlanService.addList(nursingPlan.getProjectPlans());
        }
        nursingPlanMapper.update(plan);
    }

    /**
     * 根据ID删除护理计划
     * @param id 护理计划ID
     */
    @Override
    public void deleteById(Long id) {
        nursingPlanMapper.deleteById(id);
    }

    /**
     * 根据ID查询护理计划
     * @param id 护理计划ID
     * @return 护理计划对象
     */
    @Override
    public NursingPlanVo getById(Long id) {
        NursingPlan nursingPlan = nursingPlanMapper.getById(id);
        if (nursingPlan == null) {
            return null;
        }
        return BeanUtil.toBean(nursingPlan, NursingPlanVo.class);
    }

    /**
     * 查询所有护理计划
     * @return 护理计划Dto列表
     */
    @Override
    public List<NursingPlanVo> listAll() {
        List<NursingPlan> nursingPlans = nursingPlanMapper.listAll();
        return nursingPlans.stream().map(v -> BeanUtil.toBean(v, NursingPlanVo.class)).collect(Collectors.toList());
    }

    /**
     * 分页查询护理计划
     * @param name 护理计划名称
     * @param status 护理计划状态
     * @param pageNum 当前页码
     * @param pageSize 每页显示的记录数
     * @return 分页查询结果
     */
    @Override
    public PageResponse<NursingPlanVo> listByPage(String name, Integer status, Integer pageNum, Integer pageSize) {
        // 使用 PageHelper 分页插件
        PageHelper.startPage(pageNum, pageSize);
        Page<NursingPlan> lists = nursingPlanMapper.listByPage(pageNum, pageSize, name, status);// 获取所有护理计划
        // 增加护理项目和计划的绑定关系
        PageResponse<NursingPlanVo> nursingPlanVoPageResponse = PageResponse.of(lists, NursingPlanVo.class);
        List<Long> ids = nursingPlanVoPageResponse.getRecords().stream().map(NursingPlanVo::getId).distinct().collect(Collectors.toList());

        if (CollUtil.isEmpty(ids)) {
            return nursingPlanVoPageResponse;
        }
        // 查询db
        List<NursingLevel> levels = nursingLevelService.listAllByPlanIds(ids);
        // 转为map
        Map<Long, List<NursingLevel>> groupBy  = levels.stream().collect(Collectors.groupingBy(NursingLevel::getPlanId));
        // 设置绑定数量
        nursingPlanVoPageResponse.getRecords().forEach(v -> v.setCount(Optional.ofNullable(groupBy.get(v.getId())).orElse(new ArrayList<>()).size()));
        return nursingPlanVoPageResponse;
    }

    @Override
    public void enableOrDisable(Long id, Integer status) {
        nursingPlanMapper.updateStatus(id, status);
    }

}
