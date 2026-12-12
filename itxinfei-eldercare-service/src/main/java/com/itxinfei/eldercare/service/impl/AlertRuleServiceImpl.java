package com.itxinfei.eldercare.service.impl;

import cn.hutool.core.bean.BeanUtil;
import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.dto.AlertRuleDto;
import com.itxinfei.eldercare.entity.AlertRule;
import com.itxinfei.eldercare.mapper.AlertRuleMapper;
import com.itxinfei.eldercare.service.AlertRuleService;
import com.itxinfei.eldercare.vo.AlertRuleVo;
import org.springframework.stereotype.Service;

import jakarta.annotation.Resource;

@Service
public class AlertRuleServiceImpl implements AlertRuleService {

    @Resource
    private AlertRuleMapper alertRuleMapper;

    @Override
    public PageResponse<AlertRuleVo> getAlertRulePage(Integer pageNum, Integer pageSize, String alertRuleName, String productId, String functionName) {
        PageHelper.startPage(pageNum, pageSize);
        Page<AlertRuleVo> page = alertRuleMapper.page(alertRuleName, productId, functionName);
        page.getResult().forEach(v -> {
            v.setProductKey(v.getProductId());
            v.setDeviceId(v.getRelatedDevice());
            v.setRules(new StringBuilder("ThingModelPropertyDeviceValue ").append(v.getOperator()).append(v.getValue()).append("持续触发").append(v.getDuration()).append("个周期时发生报警").toString());
        });
        return PageResponse.of(page, AlertRuleVo.class);
    }

    @Override
    public void deleteAlertRule(Long id) {
        alertRuleMapper.deleteByPrimaryKey(id);
    }

    @Override
    public void updateAlertRule(Long id, AlertRuleDto alertRuleDto) {
        // 修改点：原实现完全未使用路径参数 id，实际写入的 id 来自请求体 AlertRuleDto.id（继承自 BaseDto），
        // 导致攻击者可借 PUT /alert-rule/update/1 + body {"id":999} 越权改他人规则；body 不带 id 时则 where id=null 静默失败。
        // 现以路径参数为准覆盖 body 的 id，保证"URL 即权限边界"。
        AlertRule alertRule = BeanUtil.toBean(alertRuleDto, AlertRule.class);
        alertRule.setId(id);
        alertRule.setProductId(alertRuleDto.getProductKey());
        alertRule.setRelatedDevice(alertRuleDto.getDeviceId());
        alertRuleMapper.updateByPrimaryKeySelective(alertRule);
    }

    @Override
    public AlertRuleVo readAlertRule(Long id) {
        AlertRule alertRule = alertRuleMapper.selectByPrimaryKey(id);
        // 修改点：规则不存在时直接拦截，避免 NPE
        if (alertRule == null) {
            return null;
        }
        AlertRuleVo alertRuleVo = BeanUtil.toBean(alertRule, AlertRuleVo.class);

        alertRuleVo.setProductKey(alertRule.getProductId());
        alertRuleVo.setDeviceId(alertRule.getRelatedDevice());
        return alertRuleVo;
    }

    @Override
    public void createAlertRule(AlertRuleDto alertRuleDto) {
        AlertRule alertRule = BeanUtil.toBean(alertRuleDto, AlertRule.class);
        alertRule.setProductId(alertRuleDto.getProductKey());
        alertRule.setRelatedDevice(alertRuleDto.getDeviceId());
        alertRuleMapper.insert(alertRule);
    }

    @Override
    public void enableOrDisable(Long id, Integer status) {
        alertRuleMapper.updateStatus(id, status);
    }
}
