package com.itxinfei.eldercare.service.impl;

import cn.hutool.core.bean.BeanUtil;
import com.itxinfei.eldercare.dto.NursingProjectPlanDto;
import com.itxinfei.eldercare.entity.NursingProjectPlan;
import com.itxinfei.eldercare.mapper.NursingProjectPlanMapper;
import com.itxinfei.eldercare.service.NursingProjectPlanService;
import com.itxinfei.eldercare.vo.NursingProjectPlanVo;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

@Service
public class NursingProjectPlanServiceImpl implements NursingProjectPlanService {

    @Autowired
    private NursingProjectPlanMapper nursingProjectPlanMapper;

    @Autowired
    public NursingProjectPlanServiceImpl(NursingProjectPlanMapper nursingProjectPlanMapper) {
        this.nursingProjectPlanMapper = nursingProjectPlanMapper;
    }


    @Override
    public int add(NursingProjectPlanDto nursingProjectPlan) {
        NursingProjectPlan projectPlan = BeanUtil.toBean(nursingProjectPlan, NursingProjectPlan.class);
        return nursingProjectPlanMapper.insert(projectPlan);
    }

    @Override
    public int update(NursingProjectPlanDto nursingProjectPlan) {
        NursingProjectPlan projectPlan = BeanUtil.toBean(nursingProjectPlan, NursingProjectPlan.class);
        return nursingProjectPlanMapper.update(projectPlan);
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        // 修改点：空列表跳过——空列表传入 MyBatis foreach 生成 in () 语法错误，编辑计划必崩
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        return nursingProjectPlanMapper.deleteByIds(ids);
    }

    @Override
    public NursingProjectPlanVo getById(Long id) {
        NursingProjectPlan byId = nursingProjectPlanMapper.getById(id);
        // 修改点：护理计划不存在时返回 null，避免 NPE
        if (byId == null) {
            return null;
        }
        return BeanUtil.toBean(byId, NursingProjectPlanVo.class);
    }

    @Override
    public int addList(List<NursingProjectPlanDto> projectPlans) {
        List<NursingProjectPlan> projectPlanList = projectPlans.stream().map(v -> BeanUtil.toBean(v, NursingProjectPlan.class)).collect(Collectors.toList());
        return nursingProjectPlanMapper.insertList(projectPlanList);
    }
}


